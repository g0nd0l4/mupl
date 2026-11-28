package org.mupl.app.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeywordRankerTest {

    private fun thread(no: Long, subject: String, teaser: String = "", images: Int = 10, lastModified: Long = no) =
        CatalogThread("wsg", no, subject, teaser, images, replies = images, thumbnailUrl = null, lastModified = lastModified)

    private fun kw(id: String) = MusicKeywords.defaults.first { it.id == id }

    // 2026-11-28 /wsg/ 카탈로그에서 실제로 보인 제목 형태를 본뜬 표본
    private val threads = listOf(
        thread(1, "Anime Soundtrack Thread", "Previous: >>123", images = 150),
        thread(2, "Gondola Thread", "one sad dola for anon", images = 125),
        thread(3, "/feels/ Thread", "old thread hit the reply limit", images = 116),
        thread(4, "", "Punk, Rock, Metal, No AI slop. Previous Thread", images = 23),
        thread(5, "80s & Synth Music", "post cool synth music", images = 103),
        thread(6, "/ftl/ - Fishtank Live #65", "", images = 80),
        thread(7, "Home - House", "", images = 40),
        thread(8, "Cats", "", images = 125),
        thread(9, "/vgm/ – Video Game Music", "", images = 60),
        thread(10, "/ygyl/", "you groove you lose", images = 90),
    )

    @Test
    fun `user-named keywords match the right threads`() {
        assertEquals(listOf(1L), threads.filter { KeywordRanker.matches(kw("soundtrack"), it) }.map { it.no })
        assertEquals(listOf(2L), threads.filter { KeywordRanker.matches(kw("gondola"), it) }.map { it.no })
        assertEquals(listOf(3L), threads.filter { KeywordRanker.matches(kw("feels"), it) }.map { it.no })
    }

    @Test
    fun `genre written only in the first post is found`() {
        assertTrue(KeywordRanker.matches(kw("rock"), threads.first { it.no == 4L }))
    }

    @Test
    fun `known false positives are not matched`() {
        val fishtank = threads.first { it.no == 6L }
        val house = threads.first { it.no == 7L }
        MusicKeywords.defaults.forEach { k ->
            assertFalse("${k.id} matched Fishtank Live", KeywordRanker.matches(k, fishtank))
            assertFalse("${k.id} matched Home - House", KeywordRanker.matches(k, house))
        }
    }

    @Test
    fun `recommended excludes non-music threads and sorts by file count`() {
        val rec = KeywordRanker.recommended(MusicKeywords.defaults, threads).map { it.no }
        assertFalse(8L in rec)
        assertFalse(6L in rec)
        assertEquals(listOf(1L, 2L, 3L, 5L, 10L, 9L, 4L), rec)
    }

    @Test
    fun `rank hides empty default keywords, keeps empty custom ones first`() {
        val custom = MusicKeywords.custom("touhou")
        val hits = KeywordRanker.rank(listOf(custom) + MusicKeywords.defaults, threads)
        assertEquals("custom:touhou", hits.first().keyword.id)
        assertEquals(0, hits.first().threads.size)
        assertTrue(hits.drop(1).all { it.threads.isNotEmpty() })
        val counts = hits.drop(1).map { it.threads.size }
        assertEquals(counts.sortedDescending(), counts)
        assertFalse(hits.any { it.keyword.id == "jazz" })
    }

    @Test
    fun `custom keyword is literal and case-insensitive`() {
        val k = MusicKeywords.custom("Synth Music")
        assertTrue(KeywordRanker.matches(k, threads.first { it.no == 5L }))
        val regexy = MusicKeywords.custom("a.b")
        assertFalse(KeywordRanker.matches(regexy, thread(99, "axb")))
        assertTrue(KeywordRanker.matches(regexy, thread(98, "A.B mix")))
    }

    @Test
    fun `filter matches text and thread number`() {
        assertEquals(listOf(2L), KeywordRanker.filter(threads, "dola").map { it.no })
        assertEquals(listOf(9L), KeywordRanker.filter(threads, "9").map { it.no }.filter { it == 9L })
        assertEquals(threads, KeywordRanker.filter(threads, "  "))
    }
}
