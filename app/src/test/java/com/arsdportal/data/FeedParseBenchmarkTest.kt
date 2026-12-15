package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * What reading the feed costs, measured rather than guessed.
 *
 * It builds a feed the size of the real one (210 posts, with entities and media), reads it twenty
 * times, and prints the time and the heap it holds. The numbers are printed, not asserted, because
 * a phone is not a build machine: this is the number to compare against after a change, and the
 * place a regression shows up first.
 */
class FeedParseBenchmarkTest {

    private fun bigFeed(posts: Int): String {
        val items = (1..posts).joinToString(",") { i ->
            "{\"id\": $i, \"date\": \"2026-12-15T09:12:00+05:30\", " +
                "\"text\": \"Title: Notice number $i\\nPreview: A line of preview text for post $i.\\n" +
                "Description: The body of post $i, which runs on for a while so the parse has real text to read and keep.\", " +
                "\"entities\": [{\"type\": \"bold\", \"offset\": 0, \"length\": 5, \"text\": \"Title\"}], " +
                "\"links\": [{\"url\": \"https://example.org/$i\"}], " +
                "\"media\": [{\"kind\": \"photo\", \"url\": \"https://example.org/$i.jpg\", \"file_name\": \"$i.jpg\", " +
                "\"size_bytes\": 812345, \"mime_type\": \"image/jpeg\", \"width\": 1080, \"height\": 1350}]}"
        }
        return "{\"schema\": 1, \"generated_at\": \"2026-12-15T14:03:11+05:30\", " +
            "\"channel\": {\"id\": 1, \"title\": \"ARSD College 1st Year (2026-2030 Batch)\", \"post_count\": $posts}, " +
            "\"posts\": [$items], " +
            "\"announcements\": {\"generated_at\": \"2026-12-15T14:00:00+05:30\", " +
            "\"channel\": {\"id\": 2, \"title\": \"ARSD Campus Updates\", \"post_count\": 1}, " +
            "\"posts\": [{\"id\": 900, \"date\": \"2026-12-15T12:00:00+05:30\", \"text\": \"Our own post\", \"media\": []}]}}"
    }

    @Test
    fun readingAFeedTheSizeOfTheRealOne() {
        val raw = bigFeed(210)
        CollegeFeedParser.parse(raw)
        val runtime = Runtime.getRuntime()
        System.gc()
        val before = runtime.totalMemory() - runtime.freeMemory()
        val start = System.nanoTime()
        var last: FeedRead.Read? = null
        repeat(20) { last = CollegeFeedParser.parse(raw) as FeedRead.Read }
        val perParseMs = (System.nanoTime() - start) / 20 / 1_000_000.0
        val feed = last!!.feed
        val after = runtime.totalMemory() - runtime.freeMemory()
        println(
            "BENCH-FEED|posts=" + feed.posts.size + "|own=" + (feed.own?.posts?.size ?: 0) +
                "|ms_per_parse=" + String.format(java.util.Locale.US, "%.2f", perParseMs) +
                "|held_kb=" + ((after - before) / 1024)
        )
        assertEquals(210, feed.posts.size)
        assertEquals(1, feed.own?.posts?.size)
    }
}
