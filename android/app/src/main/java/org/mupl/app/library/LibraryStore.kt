package org.mupl.app.library

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.mupl.app.model.LibraryState
import org.mupl.app.model.Playlist
import org.mupl.app.model.Track
import java.io.File
import java.util.UUID

/**
 * 라이브러리(트랙 메타데이터 + 플레이리스트)를 JSON 파일 하나로 보관.
 * 수천 곡 규모에서는 Room 없이도 충분하고, 백업 포맷과 동일하게 유지된다.
 * library.tracks에는 저장된 곡과 플레이리스트가 참조하는 스트리밍 곡이 모두 들어간다.
 */
class LibraryStore(private val file: File, private val audioDir: File) {

    private val mutex = Mutex()
    private val _state = MutableStateFlow(load())
    val state: StateFlow<LibraryState> = _state.asStateFlow()

    private fun load(): LibraryState = runCatching {
        if (file.exists()) json.decodeFromString<LibraryState>(file.readText()) else LibraryState()
    }.getOrElse { LibraryState() }

    private suspend fun update(transform: (LibraryState) -> LibraryState) = mutex.withLock {
        val next = transform(_state.value)
        _state.value = next
        withContext(Dispatchers.IO) {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(json.encodeToString(LibraryState.serializer(), next))
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        }
    }

    fun track(id: String): Track? = _state.value.tracks.firstOrNull { it.id == id }

    suspend fun upsertTracks(tracks: List<Track>) = update { s ->
        val byId = s.tracks.associateBy { it.id }.toMutableMap()
        for (t in tracks) {
            val old = byId[t.id]
            // 이미 저장된 파일 정보는 스트리밍 메타데이터로 덮어쓰지 않는다
            byId[t.id] = if (old != null && old.isSaved && !t.isSaved)
                t.copy(localFile = old.localFile, localUri = old.localUri, addedAt = old.addedAt)
            else t
        }
        s.copy(tracks = byId.values.sortedByDescending { it.addedAt })
    }

    suspend fun upsertTrack(track: Track) = upsertTracks(listOf(track))

    /** 트랙 삭제: 저장 파일도 지우고 모든 플레이리스트에서 제거 */
    suspend fun removeTrack(id: String) = update { s ->
        s.tracks.firstOrNull { it.id == id }?.localFile?.let { File(audioDir, it).delete() }
        s.copy(
            tracks = s.tracks.filterNot { it.id == id },
            playlists = s.playlists.map { p -> p.copy(trackIds = p.trackIds - id) },
        )
    }

    suspend fun createPlaylist(name: String): String {
        val id = UUID.randomUUID().toString()
        update { s -> s.copy(playlists = s.playlists + Playlist(id, name.ifBlank { "Playlist" })) }
        return id
    }

    suspend fun renamePlaylist(id: String, name: String) = update { s ->
        s.copy(playlists = s.playlists.map { if (it.id == id) it.copy(name = name) else it })
    }

    suspend fun deletePlaylist(id: String) = update { s ->
        s.copy(playlists = s.playlists.filterNot { it.id == id })
    }

    suspend fun addToPlaylist(playlistId: String, tracks: List<Track>) {
        upsertTracks(tracks)
        update { s ->
            s.copy(playlists = s.playlists.map { p ->
                if (p.id == playlistId) p.copy(trackIds = (p.trackIds + tracks.map { it.id }).distinct()) else p
            })
        }
    }

    suspend fun removeFromPlaylist(playlistId: String, trackId: String) = update { s ->
        s.copy(playlists = s.playlists.map { p ->
            if (p.id == playlistId) p.copy(trackIds = p.trackIds - trackId) else p
        })
    }

    suspend fun moveInPlaylist(playlistId: String, from: Int, to: Int) = update { s ->
        s.copy(playlists = s.playlists.map { p ->
            if (p.id != playlistId || from !in p.trackIds.indices || to !in p.trackIds.indices) p
            else p.copy(trackIds = p.trackIds.toMutableList().apply { add(to, removeAt(from)) })
        })
    }

    /** 백업 가져오기: 기존 항목은 유지하고, 새 항목만 추가. 같은 id의 플레이리스트는 곡 목록을 합친다. */
    suspend fun merge(incoming: LibraryState) = update { s ->
        val tracks = s.tracks.associateBy { it.id }.toMutableMap()
        for (t in incoming.tracks) {
            val old = tracks[t.id]
            if (old == null || (!old.isSaved && t.isSaved)) tracks[t.id] = t
        }
        val playlists = s.playlists.associateBy { it.id }.toMutableMap()
        for (p in incoming.playlists) {
            val old = playlists[p.id]
            playlists[p.id] = if (old == null) p else old.copy(trackIds = (old.trackIds + p.trackIds).distinct())
        }
        s.copy(tracks = tracks.values.sortedByDescending { it.addedAt }, playlists = playlists.values.toList())
    }

    companion object {
        val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }
    }
}
