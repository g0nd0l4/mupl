package org.mupl.app.ui

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import coil3.SingletonImageLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.mupl.app.MuplApp
import org.mupl.app.catalog.CatalogThread
import org.mupl.app.R
import org.mupl.app.i18n.UiText
import org.mupl.app.i18n.toUiText
import org.mupl.app.model.ResolvedList
import org.mupl.app.model.Track
import org.mupl.app.playback.PlaybackService
import org.mupl.app.settings.SettingsStore
import java.io.File
import org.mupl.app.playback.toMediaItem

data class BrowseState(
    val input: String = "",
    val loading: Boolean = false,
    val error: UiText? = null,
    val result: ResolvedList? = null,
)

data class CatalogState(
    val board: String = "wsg",
    val loading: Boolean = false,
    val error: UiText? = null,
    val threads: List<CatalogThread> = emptyList(),
    val fetchedAt: Long = 0L,
    /** null = 음악 추천, ALL = 전체, 그 외 = Keyword.id */
    val selected: String? = null,
    val query: String = "",
) {
    companion object { const val ALL = "*" }
}

/** Bytes used by saved audio and by caches; -1 = not measured yet. */
data class StorageInfo(val savedBytes: Long = -1, val cacheBytes: Long = -1)

data class NowPlaying(
    val connected: Boolean = false,
    val mediaId: String? = null,
    val title: String = "",
    val subtitle: String = "",
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MuplApp
    val library = app.library.state
    val saveStatus = app.saver.status
    val saveStats = app.saver.stats

    // 프로세스 수준 보관: 뒤로가기로 Activity가 닫혀도 마지막 탐색 결과가 남는다
    private val _browse = sharedBrowse
    val browse: StateFlow<BrowseState> = _browse.asStateFlow()

    private val _catalog = sharedCatalog.also { s ->
        if (s.value.threads.isEmpty()) s.update { it.copy(board = app.keywords.board) }
    }
    val catalog: StateFlow<CatalogState> = _catalog.asStateFlow()
    val customKeywords = app.keywords.custom

    private val _now = MutableStateFlow(NowPlaying())
    val now: StateFlow<NowPlaying> = _now.asStateFlow()

    private val _toast = sharedToast
    val toast: StateFlow<UiText?> = _toast.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    init {
        val token = SessionToken(app, ComponentName(app, PlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching { future.get() }.onSuccess { c ->
                controller = c
                c.addListener(object : Player.Listener {
                    override fun onEvents(player: Player, events: Player.Events) = refreshNow()
                })
                refreshNow()
            }
        }, MoreExecutors.directExecutor())

        // 재생 위치 갱신
        viewModelScope.launch {
            while (isActive) {
                delay(500)
                controller?.let { c ->
                    if (c.isPlaying) _now.update { it.copy(positionMs = c.currentPosition, durationMs = c.duration.coerceAtLeast(0)) }
                }
            }
        }
    }

    private fun refreshNow() {
        val c = controller ?: return
        val md = c.mediaMetadata
        _now.value = NowPlaying(
            connected = true,
            mediaId = c.currentMediaItem?.mediaId,
            title = md.title?.toString().orEmpty(),
            subtitle = md.artist?.toString().orEmpty(),
            isPlaying = c.isPlaying,
            positionMs = c.currentPosition,
            durationMs = c.duration.coerceAtLeast(0),
            shuffle = c.shuffleModeEnabled,
            repeatMode = c.repeatMode,
        )
    }

    // ---- Browse ----

    fun setInput(s: String) = _browse.update { it.copy(input = s) }

    fun resolve(input: String = _browse.value.input) {
        if (input.isBlank()) return
        _browse.update { it.copy(input = input, loading = true, error = null) }
        app.appScope.launch {
            catching { app.sources.resolve(input) }
                .onSuccess { r -> _browse.update { it.copy(loading = false, result = r) } }
                .onFailure { e -> _browse.update { it.copy(loading = false, error = e.toUiText()) } }
        }
    }

    fun clearResult() = _browse.update { it.copy(result = null, error = null) }

    // ---- Catalog ----

    /** 카탈로그가 비어 있거나 오래됐으면 불러온다 (탐색 탭 진입 시) */
    fun ensureCatalog() {
        val s = _catalog.value
        if (!s.loading && (s.threads.isEmpty() || System.currentTimeMillis() - s.fetchedAt > 5 * 60_000)) loadCatalog()
    }

    fun loadCatalog(force: Boolean = false) {
        if (_catalog.value.loading) return
        val board = _catalog.value.board
        _catalog.update { it.copy(loading = true, error = null) }
        app.appScope.launch {
            catching { app.sources.fourChan.catalog(board, force) }
                .onSuccess { list ->
                    _catalog.update { it.copy(loading = false, threads = list, fetchedAt = System.currentTimeMillis()) }
                }
                .onFailure { e -> _catalog.update { it.copy(loading = false, error = e.toUiText()) } }
        }
    }

    fun setBoard(board: String) {
        val b = board.trim().trim('/').lowercase()
        if (b.isEmpty() || b == _catalog.value.board) return
        app.keywords.board = b
        _catalog.update { CatalogState(board = b) }
        loadCatalog()
    }

    fun selectKeyword(id: String?) = _catalog.update { it.copy(selected = id) }
    fun setCatalogQuery(q: String) = _catalog.update { it.copy(query = q) }
    fun addKeyword(text: String) {
        app.keywords.add(text)
        _catalog.update { it.copy(selected = "custom:${text.trim().lowercase()}") }
    }
    fun removeKeyword(text: String) {
        app.keywords.remove(text)
        _catalog.update { if (it.selected == "custom:${text.trim().lowercase()}") it.copy(selected = null) else it }
    }

    fun openThread(t: CatalogThread) = resolve("/${t.board}/${t.no}")

    /** 공유 인텐트로 받은 텍스트에서 URL 추출 후 바로 불러오기 */
    fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        val url = Regex("""https?://\S+""").find(text)?.value ?: text
        resolve(url)
    }

    // ---- Playback ----

    fun play(tracks: List<Track>, startIndex: Int) {
        val c = controller ?: run { toast(UiText.of(R.string.toast_player_connecting)); return }
        // 저장된 버전이 있으면 로컬 파일 우선
        val lib = library.value.tracks.associateBy { it.id }
        val pairs = tracks.mapNotNull { t -> (lib[t.id]?.takeIf { it.isSaved } ?: t).toMediaItem(app.libraryDir) }
        if (pairs.isEmpty()) return
        c.setMediaItems(pairs, startIndex.coerceIn(0, pairs.lastIndex), 0L)
        c.prepare()
        c.play()
    }

    fun togglePlay() = controller?.let { if (it.isPlaying) it.pause() else it.play() }
    fun next() = controller?.seekToNextMediaItem()
    fun prev() = controller?.seekToPreviousMediaItem()
    fun seekTo(ms: Long) = controller?.seekTo(ms)
    fun toggleShuffle() = controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
    fun cycleRepeat() = controller?.let {
        it.repeatMode = when (it.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    // ---- Save / library ----

    fun save(tracks: List<Track>) {
        val todo = tracks.filter { !it.isSaved }
        app.saver.markQueued(todo)
        // 화면이 닫혀도 저장 대기열은 계속 진행
        app.appScope.launch { todo.forEach { app.saver.save(it) } }
    }

    fun deleteTrack(id: String) = viewModelScope.launch { app.library.removeTrack(id) }

    fun createPlaylist(name: String, initial: List<Track> = emptyList()) = viewModelScope.launch {
        val finalName = name.ifBlank { app.getString(R.string.playlist_new) }
        val id = app.library.createPlaylist(finalName)
        if (initial.isNotEmpty()) app.library.addToPlaylist(id, initial)
        toast(UiText.of(R.string.toast_playlist_created, finalName, UiText.plural(R.plurals.track_count, initial.size)))
    }

    fun addToPlaylist(playlistId: String, tracks: List<Track>) = viewModelScope.launch {
        app.library.addToPlaylist(playlistId, tracks)
        toast(UiText.plural(R.plurals.toast_tracks_added, tracks.size))
    }

    fun removeFromPlaylist(playlistId: String, trackId: String) =
        viewModelScope.launch { app.library.removeFromPlaylist(playlistId, trackId) }

    fun moveInPlaylist(playlistId: String, from: Int, to: Int) =
        viewModelScope.launch { app.library.moveInPlaylist(playlistId, from, to) }

    fun renamePlaylist(id: String, name: String) = viewModelScope.launch { app.library.renamePlaylist(id, name) }
    fun deletePlaylist(id: String) = viewModelScope.launch { app.library.deletePlaylist(id) }

    /** 기기의 로컬 오디오 파일 추가 (SAF). 권한을 영구 보존한다. */
    fun addLocalFiles(uris: List<Uri>) = viewModelScope.launch {
        val cr = app.contentResolver
        val now = System.currentTimeMillis()
        val tracks = uris.mapNotNull { uri ->
            runCatching { cr.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val name = cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            } ?: uri.lastPathSegment ?: return@mapNotNull null
            Track(id = "local:$uri", title = name.substringBeforeLast('.'), subtitle = "",
                source = "local", localUri = uri.toString(), addedAt = now)
        }
        app.library.upsertTracks(tracks)
        toast(UiText.plural(R.plurals.toast_files_added, tracks.size))
    }

    // ---- Settings / storage ----

    val settings: SettingsStore get() = app.settings

    private val _storage = MutableStateFlow(StorageInfo())
    val storage: StateFlow<StorageInfo> = _storage.asStateFlow()

    fun refreshStorage() = viewModelScope.launch {
        _storage.value = withContext(Dispatchers.IO) { StorageInfo(dirSize(app.libraryDir), dirSize(app.cacheDir)) }
    }

    /** Clears image and temporary caches. Downloads in progress (cache/dl) are left alone. */
    fun clearCache() = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            SingletonImageLoader.get(app).let { loader ->
                loader.memoryCache?.clear()
                loader.diskCache?.clear()
            }
            app.cacheDir.listFiles()?.filter { it.name !in KEEP_IN_CACHE }?.forEach { it.deleteRecursively() }
        }
        toast(UiText.of(R.string.toast_cache_cleared))
        refreshStorage()
    }

    private fun dirSize(dir: File): Long = dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }

    // ---- Backup ----

    fun exportBackup(uri: Uri, includeAudio: Boolean) = app.appScope.launch {
        catching { app.backup.export(uri, includeAudio) }
            .onSuccess { toast(UiText.of(R.string.toast_export_done, it.tracks, it.playlists, it.audioFiles)) }
            .onFailure { toast(UiText.of(R.string.toast_export_failed, it.toUiText())) }
    }

    fun importBackup(uri: Uri) = app.appScope.launch {
        catching { app.backup.import(uri) }
            .onSuccess { toast(UiText.of(R.string.toast_import_done, it.tracks, it.playlists, it.audioFiles)) }
            .onFailure { toast(UiText.of(R.string.toast_import_failed, it.toUiText())) }
    }

    fun toast(msg: UiText) { _toast.value = msg }
    fun toastShown() { _toast.value = null }

    override fun onCleared() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }

    private companion object {
        val sharedBrowse = MutableStateFlow(BrowseState())
        val sharedCatalog = MutableStateFlow(CatalogState())
        val sharedToast = MutableStateFlow<UiText?>(null)

        /** cache/dl: TrackSaver's in-progress downloads. image_cache: Coil, cleared through its own API. */
        val KEEP_IN_CACHE = setOf("dl", "image_cache")

        /** runCatching과 달리 코루틴 취소는 오류로 삼키지 않고 다시 던진다 */
        inline fun <T> catching(block: () -> T): Result<T> = try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e)
        }
    }
}
