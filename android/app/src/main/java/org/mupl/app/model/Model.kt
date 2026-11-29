package org.mupl.app.model

import android.net.Uri
import kotlinx.serialization.Serializable
import org.mupl.app.i18n.UiText
import java.io.File

/**
 * 재생 단위.
 * - remoteUrl: 원격 스트림 (4chan 스레드가 지워지면 죽는다)
 * - localFile: 앱 저장소(audio/) 안의 파일명. 저장(save)된 곡
 * - localUri: 사용자가 고른 기기 파일 (content://)
 */
@Serializable
data class Track(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val source: String,
    val remoteUrl: String? = null,
    val thumbnailUrl: String? = null,
    val localFile: String? = null,
    val localUri: String? = null,
    val addedAt: Long = 0L,
) {
    val isSaved: Boolean get() = localFile != null || localUri != null

    fun playUri(libraryDir: File): Uri? = when {
        localFile != null -> Uri.fromFile(File(libraryDir, localFile))
        localUri != null -> Uri.parse(localUri)
        remoteUrl != null -> Uri.parse(remoteUrl)
        else -> null
    }
}

@Serializable
data class Playlist(
    val id: String,
    val name: String,
    val trackIds: List<String> = emptyList(),
)

@Serializable
data class LibraryState(
    val version: Int = 1,
    val tracks: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
)

/** Source가 돌려주는 결과: 제목 + 트랙 목록 */
data class ResolvedList(
    val title: String,
    val tracks: List<Track>,
    val note: UiText? = null,
)
