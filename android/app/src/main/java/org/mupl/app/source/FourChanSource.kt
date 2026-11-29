package org.mupl.app.source

import androidx.core.text.HtmlCompat
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import org.mupl.app.R
import org.mupl.app.catalog.CatalogThread
import org.mupl.app.i18n.UiText
import org.mupl.app.model.ResolvedList
import org.mupl.app.model.Track

/**
 * 4chan 스레드 → 동영상(webm/mp4) 트랙 목록.
 * 원본 4webm의 routes/enqueue.js 로직을 옮긴 것. API 규칙(1 req/s)을 지킨다.
 * https://github.com/4chan/4chan-API
 */
class FourChanSource(private val http: OkHttpClient) : Source {

    override fun canHandle(input: String): Boolean = parse(input) != null

    override suspend fun resolve(input: String): ResolvedList {
        val (board, threadNo) = parse(input) ?: throw SourceException(UiText.of(R.string.src_4chan_bad_url))
        val body = try {
            rateLimited { http.getText("https://a.4cdn.org/$board/thread/$threadNo.json") }
        } catch (e: SourceException) {
            throw SourceException(UiText.of(R.string.src_4chan_fetch_failed, e.text), e)
        }
        val posts = json.parseToJsonElement(body).jsonObject["posts"]?.jsonArray
            ?: throw SourceException(UiText.of(R.string.src_unexpected_response))

        val op = posts.firstOrNull()?.jsonObject
        val subject = op?.str("sub")?.let(::unescape)
            ?: op?.str("com")?.let(::unescape)?.take(60)
            ?: "No.$threadNo"
        val now = System.currentTimeMillis()

        val tracks = posts.mapNotNull { el ->
            val p = el.jsonObject
            val ext = p.str("ext") ?: return@mapNotNull null
            if (ext !in MEDIA_EXTS) return@mapNotNull null
            val tim = p["tim"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            val filename = p.str("filename")?.let(::unescape) ?: tim.toString()
            Track(
                id = "4chan:$board:$tim",
                title = filename,
                subtitle = "/$board/ · $subject",
                source = "4chan",
                remoteUrl = "https://i.4cdn.org/$board/$tim$ext",
                thumbnailUrl = "https://i.4cdn.org/$board/${tim}s.jpg",
                addedAt = now,
            )
        }
        val note = UiText.of(if (tracks.isEmpty()) R.string.src_4chan_no_media else R.string.src_4chan_note)
        return ResolvedList("/$board/ - $subject", tracks, note)
    }

    /**
     * 보드 카탈로그(현재 살아있는 스레드 전체, /wsg/ 기준 약 150개).
     * API 규칙상 같은 엔드포인트를 10초 안에 다시 부르지 않도록 30초 캐시한다.
     */
    suspend fun catalog(board: String, force: Boolean = false): List<CatalogThread> {
        val b = board.trim().trim('/').lowercase()
        if (!BOARD_RE.matches(b)) throw SourceException(UiText.of(R.string.src_bad_board, board))
        val cached = catalogCache[b]
        val now = System.currentTimeMillis()
        if (cached != null && (now - cached.first < CATALOG_TTL_MS || (force && now - cached.first < 10_000))) {
            return cached.second
        }
        val body = rateLimited { http.getText("https://a.4cdn.org/$b/catalog.json") }
        val threads = json.parseToJsonElement(body).jsonArray.flatMap { page ->
            page.jsonObject["threads"]?.jsonArray.orEmpty().mapNotNull { el ->
                val t = el.jsonObject
                val no = t["no"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
                if (t["sticky"]?.jsonPrimitive?.content == "1") return@mapNotNull null
                val tim = t["tim"]?.jsonPrimitive?.longOrNull
                CatalogThread(
                    board = b,
                    no = no,
                    subject = t.str("sub")?.let(::unescape).orEmpty(),
                    teaser = t.str("com")?.let(::unescape)?.replace(Regex("\\s+"), " ")?.take(200).orEmpty(),
                    images = t["images"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0,
                    replies = t["replies"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0,
                    thumbnailUrl = tim?.let { "https://i.4cdn.org/$b/${it}s.jpg" },
                    lastModified = t["last_modified"]?.jsonPrimitive?.longOrNull ?: 0L,
                )
            }
        }
        catalogCache[b] = now to threads
        return threads
    }

    private fun JsonObject.str(key: String): String? = this[key]?.jsonPrimitive?.content

    companion object {
        private val MEDIA_EXTS = setOf(".webm", ".mp4")
        private val BOARD_RE = Regex("""[a-z0-9]{1,6}""")
        private const val CATALOG_TTL_MS = 30_000L
        private val catalogCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, List<CatalogThread>>>()
        private val json = Json { ignoreUnknownKeys = true }

        // boards.4chan.org/wsg/thread/123, 4channel, 4webm 도메인, 단축형 /wsg/123, wsg/thread/123
        private val URL_RE = Regex("""(?:4chan|4channel|4webm)\.org/(\w+)/thread/(\d+)""")
        private val SHORT_RE = Regex("""^/?(\w{1,6})/(?:thread/)?(\d+)/?$""")

        fun parse(input: String): Pair<String, String>? {
            URL_RE.find(input)?.let { return it.groupValues[1] to it.groupValues[2] }
            SHORT_RE.find(input.trim())?.let { return it.groupValues[1] to it.groupValues[2] }
            return null
        }

        private fun unescape(s: String): String =
            HtmlCompat.fromHtml(s, HtmlCompat.FROM_HTML_MODE_LEGACY).toString().trim()

        // 4chan API: 초당 1요청 이하. 앱 전체에서 공유.
        private val lock = Mutex()
        private var lastRequestAt = 0L

        private suspend fun <T> rateLimited(block: suspend () -> T): T = lock.withLock {
            val wait = lastRequestAt + 1000L - System.currentTimeMillis()
            if (wait > 0) delay(wait)
            try {
                block()
            } finally {
                lastRequestAt = System.currentTimeMillis()
            }
        }
    }
}
