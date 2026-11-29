package org.mupl.app.save

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.mupl.app.R
import org.mupl.app.i18n.LocalizedException
import org.mupl.app.i18n.UiText
import org.mupl.app.i18n.toUiText
import org.mupl.app.library.LibraryStore
import org.mupl.app.model.Track
import java.io.File
import java.security.MessageDigest

sealed interface SaveStatus {
    data object Queued : SaveStatus
    data class Downloading(val fraction: Float?) : SaveStatus
    data object Processing : SaveStatus
    data class Done(val remuxed: Boolean, val detail: UiText) : SaveStatus
    data class Failed(val message: UiText) : SaveStatus
}

/**
 * 원격 트랙을 내려받아 오디오만 남겨 라이브러리에 저장. 한 번에 하나씩 순차 처리한다.
 * remux 성공/실패 통계는 [stats]로 노출 (내장 extractor 실패율 확인용).
 */
class TrackSaver(
    private val http: OkHttpClient,
    private val library: LibraryStore,
    private val audioDir: File,
    cacheDir: File,
    /** Settings: true = save the downloaded file as is, false = remux to audio only. */
    private val keepOriginal: () -> Boolean = { false },
) {
    data class Stats(val remuxed: Int = 0, val original: Int = 0, val noAudio: Int = 0, val failed: Int = 0)

    private val tmpDir = File(cacheDir, "dl").apply { mkdirs() }
    private val mutex = Mutex()

    private val _status = MutableStateFlow<Map<String, SaveStatus>>(emptyMap())
    val status: StateFlow<Map<String, SaveStatus>> = _status.asStateFlow()

    private val _stats = MutableStateFlow(Stats())
    val stats: StateFlow<Stats> = _stats.asStateFlow()

    fun markQueued(tracks: List<Track>) = _status.update { m ->
        m + tracks.filter { !it.isSaved && m[it.id] !is SaveStatus.Downloading }.associate { it.id to SaveStatus.Queued }
    }

    private fun set(id: String, s: SaveStatus) = _status.update { it + (id to s) }

    suspend fun save(track: Track) {
        if (track.isSaved || library.track(track.id)?.isSaved == true) {
            set(track.id, SaveStatus.Done(remuxed = false, detail = UiText.of(R.string.save_already_saved)))
            return
        }
        val url = track.remoteUrl ?: run { set(track.id, SaveStatus.Failed(UiText.of(R.string.save_no_url))); return }
        mutex.withLock {
            try {
                set(track.id, SaveStatus.Downloading(null))
                val ext = url.substringAfterLast('/').substringAfterLast('.', "bin")
                    .substringBefore('?').lowercase().take(5)
                val tmp = File(tmpDir, "${safeName(track.id)}.$ext")
                download(url, tmp) { f -> set(track.id, SaveStatus.Downloading(f)) }

                set(track.id, SaveStatus.Processing)
                val result = withContext(Dispatchers.IO) {
                    AudioRemuxer.extractAudio(tmp, audioDir, safeName(track.id), ext, remux = !keepOriginal())
                }
                when (result) {
                    is AudioRemuxer.Result.Remuxed -> {
                        library.upsertTrack(track.copy(localFile = result.file.name))
                        _stats.update { it.copy(remuxed = it.remuxed + 1) }
                        set(track.id, SaveStatus.Done(true, UiText.of(R.string.save_done_remuxed, result.mime, kb(result.file))))
                    }
                    is AudioRemuxer.Result.Original -> {
                        library.upsertTrack(track.copy(localFile = result.file.name))
                        _stats.update { it.copy(original = it.original + 1) }
                        Log.i("TrackSaver", "fallback for ${track.id}: ${result.reason}")
                        set(track.id, SaveStatus.Done(false, UiText.of(R.string.save_done_original, result.reason, kb(result.file))))
                    }
                    AudioRemuxer.Result.NoAudio -> {
                        tmp.delete()
                        _stats.update { it.copy(noAudio = it.noAudio + 1) }
                        set(track.id, SaveStatus.Failed(UiText.of(R.string.save_no_audio)))
                    }
                }
            } catch (e: Exception) {
                _stats.update { it.copy(failed = it.failed + 1) }
                set(track.id, SaveStatus.Failed(e.toUiText()))
            }
        }
    }

    private suspend fun download(url: String, dest: File, progress: (Float?) -> Unit) =
        withContext(Dispatchers.IO) {
            http.newCall(Request.Builder().url(url).build()).execute().use { res ->
                if (!res.isSuccessful) throw LocalizedException(UiText.of(R.string.save_http_failed, res.code))
                val body = res.body
                val total = body.contentLength().takeIf { it > 0 }
                // Content-Length는 서버가 거짓으로 줄 수 있으므로 아래 루프에서 실제 바이트 수도 센다.
                if (total != null && total > MAX_DOWNLOAD_BYTES) throw tooLarge()
                try {
                    body.byteStream().use { input ->
                        dest.outputStream().use { out ->
                            val buf = ByteArray(64 * 1024)
                            var read = 0L
                            var lastReport = 0L
                            while (true) {
                                val n = input.read(buf)
                                if (n < 0) break
                                read += n
                                if (read > MAX_DOWNLOAD_BYTES) throw tooLarge()
                                out.write(buf, 0, n)
                                if (read - lastReport > 256 * 1024) {
                                    lastReport = read
                                    progress(total?.let { read.toFloat() / it })
                                }
                            }
                        }
                    }
                } catch (e: Throwable) {
                    dest.delete() // 중단된 부분 파일을 캐시에 남기지 않는다
                    throw e
                }
            }
        }

    private fun tooLarge() =
        LocalizedException(UiText.of(R.string.save_too_large, (MAX_DOWNLOAD_BYTES / (1024 * 1024)).toInt()))

    private fun kb(f: File) = f.length() / 1024

    companion object {
        /**
         * 트랙 하나당 다운로드 상한. 악의적인 M3U·서버가 끝없이 데이터를 보내 저장 공간을 채우는 것을 막는다.
         * 4chan 첨부 파일과 VIP 곡은 이보다 훨씬 작다.
         */
        const val MAX_DOWNLOAD_BYTES: Long = 200L * 1024 * 1024

        /** 트랙 id → 파일명 (sha1 앞 16자). id에 /, : 등이 들어있어 그대로 쓸 수 없다. */
        fun safeName(id: String): String =
            MessageDigest.getInstance("SHA-1").digest(id.toByteArray())
                .joinToString("") { "%02x".format(it) }.take(16)
    }
}
