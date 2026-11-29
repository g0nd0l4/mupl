package org.mupl.app.backup

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.mupl.app.R
import org.mupl.app.i18n.LocalizedException
import org.mupl.app.i18n.UiText
import org.mupl.app.library.LibraryStore
import org.mupl.app.model.LibraryState
import org.mupl.app.model.Track
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * 백업 zip 구조:
 *   library.json          라이브러리 전체 (트랙 메타데이터 + 플레이리스트)
 *   playlists/<이름>.m3u8  다른 플레이어용. 저장된 곡은 ../audio/<파일>, 아니면 원격 URL
 *   audio/<파일>           includeAudio=true일 때만
 */
class BackupManager(
    private val context: Context,
    private val library: LibraryStore,
    private val audioDir: File,
) {
    data class Summary(val tracks: Int, val playlists: Int, val audioFiles: Int)

    suspend fun export(dest: Uri, includeAudio: Boolean): Summary = withContext(Dispatchers.IO) {
        val state = library.state.value
        var audioCount = 0
        val out = context.contentResolver.openOutputStream(dest) ?: throw LocalizedException(UiText.of(R.string.backup_cannot_open_output))
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("library.json"))
            zip.write(LibraryStore.json.encodeToString(LibraryState.serializer(), state).toByteArray())
            zip.closeEntry()

            val byId = state.tracks.associateBy { it.id }
            val usedNames = mutableSetOf<String>()
            for (p in state.playlists) {
                var name = sanitize(p.name)
                var n = 2
                while (!usedNames.add(name)) name = "${sanitize(p.name)} ($n)".also { n++ }
                zip.putNextEntry(ZipEntry("playlists/$name.m3u8"))
                zip.write(m3u(p.trackIds.mapNotNull { byId[it] }, includeAudio).toByteArray())
                zip.closeEntry()
            }

            if (includeAudio) {
                for (t in state.tracks) {
                    val f = t.localFile?.let { File(audioDir, it) } ?: continue
                    if (!f.exists()) continue
                    zip.putNextEntry(ZipEntry("audio/${f.name}").apply { method = ZipEntry.STORED; size = f.length(); compressedSize = f.length(); crc = crc32(f) })
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                    audioCount++
                }
            }
        }
        Summary(state.tracks.size, state.playlists.size, audioCount)
    }

    suspend fun import(src: Uri): Summary = withContext(Dispatchers.IO) {
        var incoming: LibraryState? = null
        val restoredFiles = mutableSetOf<String>()
        val input = context.contentResolver.openInputStream(src) ?: throw LocalizedException(UiText.of(R.string.backup_cannot_open))
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                when {
                    entry.name == "library.json" ->
                        incoming = LibraryStore.json.decodeFromString<LibraryState>(zip.readBytes().decodeToString())
                    entry.name.startsWith("audio/") && !entry.isDirectory -> {
                        val name = File(entry.name).name  // zip slip 방지: 디렉터리 성분 제거
                        val target = File(audioDir, name)
                        if (!target.exists()) target.outputStream().use { zip.copyTo(it) }
                        restoredFiles += name
                    }
                }
                zip.closeEntry()
            }
        }
        val state = incoming ?: throw LocalizedException(UiText.of(R.string.backup_no_library))
        // 오디오 파일이 백업에 없으면 저장 표시를 지운다 (원격 URL로 스트리밍 시도)
        val fixed = state.copy(tracks = state.tracks.map { t ->
            if (t.localFile != null && t.localFile !in restoredFiles && !File(audioDir, t.localFile).exists())
                t.copy(localFile = null) else t
        })
        library.merge(fixed)
        Summary(fixed.tracks.size, fixed.playlists.size, restoredFiles.size)
    }

    private fun m3u(tracks: List<Track>, withAudio: Boolean): String = buildString {
        appendLine("#EXTM3U")
        for (t in tracks) {
            val loc = when {
                withAudio && t.localFile != null -> "../audio/${t.localFile}"
                t.remoteUrl != null -> t.remoteUrl
                else -> continue
            }
            val label = if (t.subtitle.isNotBlank()) "${t.subtitle} - ${t.title}" else t.title
            appendLine("#EXTINF:-1,$label")
            appendLine(loc)
        }
    }

    private fun sanitize(s: String) = s.replace(Regex("""[\\/:*?"<>|]"""), "_").take(80).ifBlank { "playlist" }

    private fun crc32(f: File): Long {
        val crc = java.util.zip.CRC32()
        f.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) { val n = input.read(buf); if (n < 0) break; crc.update(buf, 0, n) }
        }
        return crc.value
    }
}
