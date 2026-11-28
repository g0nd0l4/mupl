package org.mupl.app.catalog

/**
 * 4chan 카탈로그의 스레드 한 개. subject/teaser는 HTML을 벗긴 평문이다.
 * images = 스레드 안의 파일 수(OP 제외), /wsg/에서는 대부분 webm/mp4.
 */
data class CatalogThread(
    val board: String,
    val no: Long,
    val subject: String,
    val teaser: String,
    val images: Int,
    val replies: Int,
    val thumbnailUrl: String?,
    val lastModified: Long,
) {
    val searchText: String = "$subject $teaser".lowercase()
    val title: String get() = subject.ifBlank { teaser.take(60).ifBlank { "#$no" } }
}

data class Keyword(
    val id: String,
    val label: String,
    val pattern: Regex,
    val custom: Boolean = false,
)

data class KeywordHit(val keyword: Keyword, val threads: List<CatalogThread>)

/**
 * 음악 관련 키워드. 스레드 제목만이 아니라 본문 첫 글(teaser)에도 매칭한다.
 * /wsg/ 음악 스레드는 "Anime Soundtrack Thread", "Gondola Thread", "80s & Synth Music"처럼
 * 이름이 제각각이고, 제목 없이 본문에만 장르를 적는 경우도 있다 (2026-11-28 카탈로그 151개 확인).
 * 오탐이 확인된 패턴(\blive\b → "Fishtank Live", \bhouse\b → "Home - House")은 넣지 않았다.
 */
object MusicKeywords {
    private fun kw(id: String, label: String, pattern: String) =
        Keyword(id, label, Regex(pattern, RegexOption.IGNORE_CASE))

    val defaults: List<Keyword> = listOf(
        kw("soundtrack", "soundtrack", """soundtrack|\bost\b|\bbgm\b|\bscore\b"""),
        kw("feels", "feels", """feels"""),
        kw("gondola", "gondola", """gondola|\bdola\b"""),
        kw("ygyl", "YGYL", """\bygyl\b|you groove"""),
        kw("vgm", "VGM", """\bvgm\b|video ?game music|game music|chiptune"""),
        kw("music", "music", """music|\bsongs?\b|\btunes\b|playlist|\balbums?\b"""),
        kw("synth", "synth/80s", """synth|\b80s\b|retrowave|outrun|vaporwave|city ?pop"""),
        kw("rock", "rock/metal", """\brock\b|metal|\bpunk\b|grunge"""),
        kw("electronic", "electronic", """industrial|techno|\bedm\b|hyperpop|digicore|breakcore|\bdnb\b|drum ?(and|&|n) ?bass|phonk|trance|dubstep"""),
        kw("hiphop", "hip-hop", """hip ?hop|\brap\b"""),
        kw("anime", "anime OP/ED", """anime (soundtrack|op|ed|opening|ending|music|songs?)|\bamv\b|nightcore"""),
        kw("comfy", "comfy/lofi", """comfy|\bchill|lo-?fi|ambient"""),
        kw("sad", "sad/lonely", """lonel|\bsad\b|melanchol"""),
        kw("dance", "dance", """\bdance\b|dancing"""),
        kw("jazz", "jazz/classical", """jazz|classical|orchestra|\bpiano|\bopera\b"""),
        kw("nostalgia", "nostalgia", """nostalg|\b(90s|2000s|00s)\b"""),
        kw("cover", "cover/karaoke", """\bcovers?\b|concert|karaoke"""),
    )

    /** 사용자가 추가한 키워드: 대소문자 무시 부분 문자열 일치 */
    fun custom(text: String): Keyword {
        val t = text.trim()
        return Keyword("custom:${t.lowercase()}", t, Regex(Regex.escape(t), RegexOption.IGNORE_CASE), custom = true)
    }
}

object KeywordRanker {

    fun matches(k: Keyword, t: CatalogThread): Boolean = k.pattern.containsMatchIn(t.searchText)

    /**
     * 키워드별 매칭 스레드. 매칭이 없는 기본 키워드는 빼고(사용자 키워드는 0개여도 남김),
     * 사용자 키워드를 앞에, 나머지는 매칭 수 내림차순. 같은 수면 원래(정의) 순서를 유지한다.
     */
    fun rank(keywords: List<Keyword>, threads: List<CatalogThread>): List<KeywordHit> =
        keywords
            .map { k -> KeywordHit(k, sortThreads(threads.filter { matches(k, it) })) }
            .filter { it.threads.isNotEmpty() || it.keyword.custom }
            .sortedWith(compareByDescending<KeywordHit> { it.keyword.custom }.thenByDescending { it.threads.size })

    /** 어느 키워드에든 걸리는 스레드 = "음악 추천" */
    fun recommended(keywords: List<Keyword>, threads: List<CatalogThread>): List<CatalogThread> =
        sortThreads(threads.filter { t -> keywords.any { matches(it, t) } })

    /** 스레드에 걸린 키워드 라벨 (목록에 태그로 표시) */
    fun labelsFor(keywords: List<Keyword>, t: CatalogThread): List<String> =
        keywords.filter { matches(it, t) }.map { it.label }

    fun filter(threads: List<CatalogThread>, query: String): List<CatalogThread> {
        val q = query.trim().lowercase()
        return if (q.isEmpty()) threads else threads.filter { q in it.searchText || q == it.no.toString() }
    }

    /** 파일이 많은 스레드 우선, 같으면 최근 활동 순 */
    fun sortThreads(threads: List<CatalogThread>): List<CatalogThread> =
        threads.sortedWith(compareByDescending<CatalogThread> { it.images }.thenByDescending { it.lastModified })
}
