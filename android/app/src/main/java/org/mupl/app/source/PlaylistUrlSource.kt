package org.mupl.app.source

import android.util.Xml
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import org.mupl.app.R
import org.mupl.app.i18n.UiText
import org.mupl.app.model.ResolvedList
import org.mupl.app.model.Track
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

/**
 * 일반 http(s) URL.
 * - M3U/M3U8 (#EXTM3U) 또는 XSPF(<playlist>) 플레이리스트면 파싱
 * - 오디오/비디오 파일 확장자면 단일 트랙
 */
class PlaylistUrlSource(private val http: OkHttpClient) : Source {

    override fun canHandle(input: String): Boolean = input.toHttpUrlOrNull() != null

    override suspend fun resolve(input: String): ResolvedList {
        val url = input.toHttpUrlOrNull() ?: throw SourceException(UiText.of(R.string.src_bad_url))
        val lastSegment = url.pathSegments.lastOrNull().orEmpty()
        val ext = lastSegment.substringAfterLast('.', "").lowercase()
        if (ext in MEDIA_EXTS) {
            return ResolvedList(lastSegment, listOf(singleTrack(input, lastSegment)))
        }

        val text = http.getText(input)
        val head = text.trimStart().take(512)
        val tracks = when {
            head.startsWith("#EXTM3U") || ext == "m3u" || ext == "m3u8" -> parseM3u(text, input)
            head.contains("<playlist") -> parseXspf(text)
            else -> throw SourceException(UiText.of(R.string.src_not_playlist))
        }
        if (tracks.isEmpty()) throw SourceException(UiText.of(R.string.src_playlist_empty))
        return ResolvedList(lastSegment.ifBlank { url.host }, tracks)
    }

    private fun singleTrack(url: String, title: String) = Track(
        id = "url:$url", title = title, source = "url", remoteUrl = url,
        addedAt = System.currentTimeMillis(),
    )

    private fun parseM3u(text: String, base: String): List<Track> {
        val baseUrl = base.toHttpUrlOrNull()
        val out = mutableListOf<Track>()
        var pendingTitle: String? = null
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            when {
                line.isEmpty() -> Unit
                line.startsWith("#EXTINF", ignoreCase = true) ->
                    pendingTitle = line.substringAfter(',', "").trim().ifBlank { null }
                line.startsWith("#") -> Unit
                else -> {
                    val abs = baseUrl?.resolve(line)?.toString() ?: line
                    val title = pendingTitle ?: abs.substringAfterLast('/')
                    out += singleTrack(abs, title)
                    pendingTitle = null
                }
            }
        }
        return out
    }

    private fun parseXspf(text: String): List<Track> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(text))
        val out = mutableListOf<Track>()
        var inTrack = false
        var location: String? = null
        var title: String? = null
        var creator: String? = null
        var tag: String? = null
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> {
                    tag = parser.name
                    if (tag == "track") { inTrack = true; location = null; title = null; creator = null }
                }
                XmlPullParser.TEXT -> if (inTrack) {
                    val t = parser.text.trim()
                    if (t.isNotEmpty()) when (tag) {
                        "location" -> location = t
                        "title" -> title = t
                        "creator" -> creator = t
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "track") {
                        inTrack = false
                        location?.let { loc ->
                            out += singleTrack(loc, title ?: loc.substringAfterLast('/'))
                                .copy(subtitle = creator.orEmpty())
                        }
                    }
                    tag = null
                }
            }
        }
        return out
    }

    companion object {
        private val MEDIA_EXTS = setOf("mp3", "m4a", "aac", "ogg", "opus", "oga", "flac", "wav", "webm", "mp4", "mka")
    }
}
