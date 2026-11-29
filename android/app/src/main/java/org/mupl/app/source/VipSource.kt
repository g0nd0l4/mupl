package org.mupl.app.source

import android.net.Uri
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.mupl.app.R
import org.mupl.app.i18n.UiText
import org.mupl.app.model.ResolvedList
import org.mupl.app.model.Track

/**
 * Vidya Intarweb Playlist (vipvgm.net) roster.
 * fpgaminer/vip-html5-player가 쓰던 aersia XSPF roster는 2020-12에 갱신이 멈췄고,
 * 현재는 vipvgm.net의 JSON roster가 쓰인다: {url, ext, tracks:[{id, game, title, comp, file}]}
 * 입력 형식: "vip:VIP", "vip:Mellow" 등
 */
class VipSource(private val http: OkHttpClient) : Source {

    override fun canHandle(input: String): Boolean = input.startsWith("vip:", ignoreCase = true)

    override suspend fun resolve(input: String): ResolvedList {
        val name = input.substringAfter(':').trim()
        val key = ROSTERS.keys.firstOrNull { it.equals(name, ignoreCase = true) }
            ?: throw SourceException(UiText.of(R.string.src_vip_unknown, name, ROSTERS.keys.joinToString()))
        val roster = json.decodeFromString<Roster>(http.getText(ROSTERS.getValue(key)))
        val now = System.currentTimeMillis()
        val tracks = roster.tracks.map { t ->
            Track(
                id = "vip:${roster.url}${t.file}",
                title = if (t.title.isNotBlank()) "${t.game} — ${t.title}" else t.game,
                subtitle = t.comp,
                source = "vip",
                remoteUrl = roster.url + Uri.encode(t.file, "()!*'-_.~") + "." + roster.ext,
                addedAt = now,
            )
        }
        return ResolvedList("VIP · $key", tracks)
    }

    @Serializable
    private data class Roster(
        val url: String,
        val ext: String = "m4a",
        val tracks: List<RosterTrack> = emptyList(),
    )

    @Serializable
    private data class RosterTrack(
        val id: Int = 0,
        val game: String = "",
        val title: String = "",
        val comp: String = "",
        val file: String,
    )

    companion object {
        val ROSTERS: Map<String, String> = linkedMapOf(
            "VIP" to "https://www.vipvgm.net/roster.min.json",
            "Mellow" to "https://www.vipvgm.net/roster-mellow.min.json",
            "Source" to "https://www.vipvgm.net/roster-source.min.json",
            "Exiled" to "https://www.vipvgm.net/roster-exiled.min.json",
        )
        private val json = Json { ignoreUnknownKeys = true }
    }
}
