package com.arsdportal.data

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The feed is read exactly as the contract in docs/feed-contract.md describes it. */
class CollegeFeedParserTest {

    private val sample = """
    {
      "schema": 1,
      "generated_at": "2026-12-15T14:03:11+05:30",
      "channel": {"id": 123, "title": "ARSD 2026 Batch", "photo_url": "https://example.test/c.jpg",
                  "photo_updated_at": "2026-12-01T10:00:00+05:30", "post_count": 57},
      "posts": [
        {"id": 4322, "date": "2026-12-15T14:03:11+05:30",
         "text": "Practical list is out. See https://arsdcollege.in/notice for the room.",
         "edited_at": null,
         "media": [{"kind": "photo", "url": "https://example.test/media/4322_1.jpg",
                    "file_name": "list.jpg", "size_bytes": 185342, "mime_type": "image/jpeg",
                    "width": 1280, "height": 960}]},
        {"id": 4321, "date": "2026-12-14T09:15:00+05:30",
         "text": "",
         "edited_at": "2026-12-14T10:00:00+05:30",
         "media": [{"kind": "document", "url": "https://example.test/media/4321_1.pdf",
                    "file_name": "datesheet.pdf", "size_bytes": 900000, "mime_type": "application/pdf",
                    "width": 0, "height": 0}]},
        {"id": 4320, "date": "2026-12-13T18:00:00+05:30", "text": "A 40 MB video follows.",
         "media": [{"kind": "video", "url": null, "file_name": "tour.mp4", "size_bytes": 41943040,
                    "mime_type": "video/mp4", "width": 0, "height": 0, "hosted": false}]}
      ]
    }
    """.trimIndent()

    private fun feed(): CollegeFeed = (CollegeFeedParser.parse(sample) as FeedRead.Read).feed

    @Test
    fun theChannelIsReadAsTheFeedStatesIt() {
        val f = feed()
        assertEquals("ARSD 2026 Batch", f.channel.title)
        assertEquals("https://example.test/c.jpg", f.channel.photoUrl)
        assertEquals(57, f.channel.postCount)
    }

    @Test
    fun postsKeepTheirOrderAndTheirExactTime() {
        val f = feed()
        assertEquals(3, f.posts.size)
        assertEquals("4322", f.posts[0].id)
        assertEquals("2026-12-15T14:03:11+05:30", f.posts[0].postedAtText)
        assertTrue(f.posts[0].postedAtMillis > f.posts[1].postedAtMillis)
    }

    @Test
    fun aPhotoPostKeepsItsCaptionAndItsLink() {
        val post = feed().posts[0]
        assertEquals(FeedMediaKind.PHOTO, post.media[0].kind)
        assertTrue(post.text.contains("Practical list"))
        assertEquals(listOf("https://arsdcollege.in/notice"), post.links)
    }

    @Test
    fun aDocumentPostWithNoCaptionIsStillAPost() {
        val post = feed().posts[1]
        assertEquals("", post.text)
        assertEquals(FeedMediaKind.DOCUMENT, post.media[0].kind)
        assertEquals("datesheet.pdf", post.media[0].fileName)
        assertEquals("2026-12-14T10:00:00+05:30", post.editedAtText)
    }

    @Test
    fun aFileTooBigToHostSaysSoRatherThanOfferingNothing() {
        val media = feed().posts[2].media[0]
        assertEquals(FeedMediaKind.VIDEO, media.kind)
        assertFalse(media.hosted)
        assertEquals(41943040L, media.sizeBytes)
    }

    @Test
    fun aVoiceNoteKeepsItsLengthAndItsLinkList() {
        val withVoice = """
        {"schema":1,"generated_at":"2026-12-15T14:03:11+05:30",
         "channel":{"id":1,"title":"ARSD College 1st Year (2026-2030 Batch)","photo_url":null,"post_count":2},
         "posts":[{"id":9,"date":"2026-12-15T10:00:00+05:30",
           "text":"Listen and read https://example.test/a",
           "media":[{"kind":"voice","url":"https://example.test/m/9_1.ogg","file_name":"note.ogg",
                     "size_bytes":40211,"mime_type":"audio/ogg","width":0,"height":0,
                     "hosted":true,"duration_seconds":37,"thumbnail_url":null}],
           "links":[{"url":"https://example.test/a","offset":17,"length":22,"text":"https://example.test/a"}],
           "entities":[{"type":"bold","offset":0,"length":6,"text":"Listen"},
                       {"type":"text_url","offset":17,"length":22,"text":"https://example.test/a","url":"https://example.test/a"}]}]}
        """.trimIndent()
        val f = (CollegeFeedParser.parse(withVoice) as FeedRead.Read).feed
        val post = f.posts[0]
        assertEquals(37, post.media[0].durationSeconds)
        assertEquals(listOf("https://example.test/a"), post.links)
        assertEquals(2, post.entities.size)
        assertEquals("text_url", post.entities[1].type)
        assertEquals("https://example.test/a", post.entities[1].url)
    }

    @Test
    fun theTimestampIsReadOnEveryAndroidVersion() {
        // The +05:30 offset is read without the "XXX" pattern, which needs Android 7.
        val a = CollegeFeedParser.parseTimestamp("2026-12-15T14:03:11+05:30")
        val b = CollegeFeedParser.parseTimestamp("2026-12-15T08:33:11Z")
        assertTrue(a > 0L)
        assertEquals(a, b)
        assertEquals(0L, CollegeFeedParser.parseTimestamp("15-12-2026 14:03"))
    }

    @Test
    fun aNewerSchemaIsNotGuessedAt() {
        val newer = sample.replace("\"schema\": 1", "\"schema\": 2")
        val result = CollegeFeedParser.parse(newer)
        assertTrue(result is FeedRead.Unreadable)
        assertTrue((result as FeedRead.Unreadable).reason.contains("newer version"))
    }

    @Test
    fun rubbishIsAnUnreadableFeedNotAnEmptyOne() {
        assertTrue(CollegeFeedParser.parse("<html>not json</html>") is FeedRead.Unreadable)
        assertTrue(CollegeFeedParser.parse("""{"schema":1,"posts":[]}""") is FeedRead.Unreadable)
    }

    @Test
    fun aPostWithNoReadableDateIsDropped() {
        val broken = sample.replace("\"date\": \"2026-12-14T09:15:00+05:30\"", "\"date\": \"\"")
        val f = (CollegeFeedParser.parse(broken) as FeedRead.Read).feed
        assertEquals(2, f.posts.size)
    }

    @Test
    fun theGateIsTheStudentNotThePost() {
        assertTrue(FeedGate.visible("26ARSDBHPS000901", "I"))
        assertFalse(FeedGate.visible("25ARSDBHPS000104", "III"))
        assertFalse(FeedGate.visible("24ARSDBHPS000104", "V"))
        // No enrollment yet: the first semester stands in, and nothing else does.
        assertTrue(FeedGate.visible("", "I"))
        assertTrue(FeedGate.visible("", "1"))
        assertFalse(FeedGate.visible("", "III"))
    }

    @Test
    fun theAppOwnChannelIsReadBesideTheCollegesAndNeverMixedIn() {
        val withOwn = """
        {
          "schema": 1,
          "generated_at": "2026-12-15T14:03:11+05:30",
          "channel": {"id": 1, "title": "ARSD College 1st Year (2026-2030 Batch)", "post_count": 1},
          "posts": [{"id": 11, "date": "2026-12-15T10:00:00+05:30", "text": "College post", "media": []}],
          "announcements": {
            "generated_at": "2026-12-15T14:00:00+05:30",
            "channel": {"id": 2, "title": "ARSD Campus Updates", "post_count": 1},
            "posts": [{"id": 21, "date": "2026-12-15T12:00:00+05:30", "text": "Our own post", "media": []}]
          }
        }
        """.trimIndent()
        val read = CollegeFeedParser.parse(withOwn) as FeedRead.Read
        assertEquals("ARSD College 1st Year (2026-2030 Batch)", read.feed.channel.title)
        assertEquals(listOf("College post"), read.feed.posts.map { it.text })
        val own = read.feed.own
        assertNotNull(own)
        assertEquals("ARSD Campus Updates", own!!.channel.title)
        assertEquals(listOf("Our own post"), own.posts.map { it.text })
        // The two channels are separate lists: a post from one is never in the other.
        assertTrue(read.feed.posts.none { it.text == "Our own post" })
        assertTrue(own.posts.none { it.text == "College post" })
    }

    @Test
    fun aFeedWithoutTheAppOwnChannelSimplyHasNoSecondChannel() {
        assertNull(feed().own)
    }
}
