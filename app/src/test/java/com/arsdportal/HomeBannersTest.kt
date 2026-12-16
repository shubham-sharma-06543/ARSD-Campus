package com.arsdportal

import com.arsdportal.data.CampusPhotos
import com.arsdportal.data.CollegeFeed
import com.arsdportal.data.FeedChannel
import com.arsdportal.data.FeedMedia
import com.arsdportal.data.FeedMediaKind
import com.arsdportal.data.FeedPost
import com.arsdportal.ui.home.achievementsOf
import com.arsdportal.ui.home.bannersOf
import com.arsdportal.ui.home.labelOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two Home strips read nothing but the app's own channel, so these tests are about what
 * reaches them and what must not: a picture makes a banner, the word achievement makes a card, and
 * with no such post both strips are empty rather than blank boxes.
 */
class HomeBannersTest {

    private fun channel(vararg posts: FeedPost) = CollegeFeed(
        channel = FeedChannel("own", "ARSD Campus Updates", null, posts.size),
        posts = posts.toList(),
        generatedAtText = "16 Dec 2026"
    )

    private fun post(
        id: String,
        at: Long,
        text: String,
        media: List<FeedMedia> = emptyList()
    ) = FeedPost(id, at, "16 Dec, 9:00 am", text, media)

    private fun photo(url: String?) = FeedMedia(
        kind = FeedMediaKind.PHOTO,
        url = url,
        fileName = "photo.jpg",
        sizeBytes = 100_000L,
        mimeType = "image/jpeg",
        width = 1080,
        height = 720
    )

    @Test
    fun `with no channel the bundled pictures are the strip, and there are no achievements`() {
        val banners = bannersOf(null)
        assertEquals(CampusPhotos.all.size, banners.size)
        assertEquals(CampusPhotos.all.map { it.asset }, banners.map { it.asset })
        assertTrue(banners.all { it.caption.isNotBlank() })
        assertTrue(achievementsOf(null).isEmpty())
    }

    @Test
    fun `a feed with no usable picture adds nothing, so the bundled pictures stand alone`() {
        // The app carries one channel now, so a feed with words and no picture is the case that
        // matters: it contributes no banner and no achievement card.
        val wordsOnly = CollegeFeed(
            channel = FeedChannel("own", "ARSD Campus Updates", null, 1),
            posts = listOf(post("c1", 1L, "The reading room stays open till six.")),
            generatedAtText = "16 Dec 2026"
        )
        assertEquals(CampusPhotos.all.size, bannersOf(wordsOnly).size)
        assertTrue(achievementsOf(wordsOnly).isEmpty())
    }

    @Test
    fun `only posts with a usable picture become banners, newest first`() {
        val feed = CollegeFeed(
            channel = FeedChannel("college", "College channel", null, 0),
            posts = emptyList(),
            generatedAtText = "16 Dec 2026",
            own = channel(
                post("old", 10L, "Older banner", listOf(photo("https://example.org/old.jpg"))),
                post("new", 30L, "Newer banner", listOf(photo("https://example.org/new.jpg"))),
                post("words", 20L, "No picture here"),
                post("broken", 40L, "Picture the host refused", listOf(photo(null))),
                post("notHosted", 50L, "Too big to host", listOf(photo("https://x/y.jpg").copy(hosted = false)))
            )
        )
        val banners = bannersOf(feed)
        assertEquals(listOf("new", "old"), banners.mapNotNull { it.post?.id })
        assertEquals("Newer banner", banners.first().caption)
        assertEquals("https://example.org/new.jpg", banners.first().photoUrl)
        assertEquals(CampusPhotos.all.size, banners.count { it.asset != null })
    }

    @Test
    fun `a photo with no caption is refused rather than shown bare`() {
        val feed = CollegeFeed(
            channel = FeedChannel("college", "College channel", null, 0),
            posts = emptyList(),
            generatedAtText = "16 Dec 2026",
            own = channel(
                post("silent", 10L, "   ", listOf(photo("https://example.org/silent.jpg"))),
                post("spoken", 20L, "The college gate on a winter morning.", listOf(photo("https://example.org/gate.jpg")))
            )
        )
        assertEquals(listOf("spoken"), bannersOf(feed).mapNotNull { it.post?.id })
    }

    @Test
    fun `a long caption keeps the whole post and only the label is cut`() {
        val long = "A".repeat(120)
        val feed = CollegeFeed(
            channel = FeedChannel("college", "College channel", null, 0),
            posts = emptyList(),
            generatedAtText = "16 Dec 2026",
            own = channel(post("p", 1L, "$long\nsecond line", listOf(photo("https://example.org/a.jpg"))))
        )
        val fromChannel = bannersOf(feed).first { it.post != null }
        assertEquals("$long\nsecond line", fromChannel.caption)
        val label = labelOf(fromChannel.post!!)
        assertEquals(90, label.length)
        assertTrue(label.endsWith("…"))
    }

    @Test
    fun `any post carrying the word achievement makes a card, newest first`() {
        val feed = CollegeFeed(
            channel = FeedChannel("college", "College channel", null, 0),
            posts = emptyList(),
            generatedAtText = "16 Dec 2026",
            own = channel(
                post("a", 10L, "Achievement: Ankit Sharma, first year, second place in the debate."),
                post("b", 20L, "ACHIEVEMENTS this week: three papers presented."),
                post("c", 30L, "Freshers' welcome on 18 December"),
                post("d", 40L, "An achievement of the sort we do not have"),
                post("e", 50L, "Congratulations to Ankit on his achievement.")
            )
        )
        assertEquals(listOf("e", "d", "b", "a"), achievementsOf(feed).map { it.id })
    }
}
