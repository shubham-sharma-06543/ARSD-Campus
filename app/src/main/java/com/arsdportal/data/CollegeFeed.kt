package com.arsdportal.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * The college's own channel, as the fetcher publishes it. Nothing here is written by the app: the
 * channel's name, its picture and every post come from the feed, and a post is shown as the
 * channel published it, with the exact date and time it was posted.
 *
 * See docs/feed-contract.md for the shape this reads.
 */
data class FeedChannel(
    val id: String,
    val title: String,
    val photoUrl: String?,
    val postCount: Int
)

enum class FeedMediaKind { PHOTO, DOCUMENT, VIDEO, AUDIO, OTHER }

data class FeedMedia(
    val kind: FeedMediaKind,
    val url: String?,
    val fileName: String?,
    val sizeBytes: Long,
    val mimeType: String,
    val width: Int,
    val height: Int,
    /** False when the file is bigger than the host accepts, so the post says so instead of opening. */
    val hosted: Boolean = true,
    /** How long a voice note or a video runs, when the feed states it. */
    val durationSeconds: Int? = null,
    /** A still for a video, when the feed has one. */
    val thumbnailUrl: String? = null
)

/** One formatted run of a post's caption, with the offsets the feed gives (UTF-16, as Kotlin counts). */
data class FeedEntity(
    val type: String,
    val offset: Int,
    val length: Int,
    val text: String,
    val url: String? = null
)

data class FeedPost(
    val id: String,
    val postedAtMillis: Long,
    /** The time exactly as the feed stated it, for the line under the post. */
    val postedAtText: String,
    val text: String,
    val media: List<FeedMedia>,
    val editedAtText: String? = null,
    val entities: List<FeedEntity> = emptyList(),
    /** The tappable links the feed states, in the order they appear in the caption. */
    val statedLinks: List<String> = emptyList()
) {
    /** The links a student can open from this post, in the order they appear in the caption. */
    val links: List<String>
        get() = (statedLinks + LINK_RE.findAll(text).map { it.value }).distinct()

    companion object {
        private val LINK_RE = Regex("https?://[^\\s]+")
    }
}

data class CollegeFeed(
    val channel: FeedChannel,
    val posts: List<FeedPost>,
    val generatedAtText: String,
    /**
     * Never filled any more: the app carries one channel, its own, and that is what [channel] and
     * [posts] hold. The field stays so a caller that still asks for a second channel gets nothing
     * instead of the college's restricted one. See the guard test in CorrectnessFixesTest.
     */
    val own: CollegeFeed? = null
)

/**
 * The result of reading a feed. A feed the app cannot read is a plain fact with a reason, never an
 * empty channel: an empty channel would read as "the college posted nothing".
 */
sealed class FeedRead {
    /**
     * [fromCache] is true when the host could not be read and this is the copy already on the
     * phone. The screen needs it: without it a failed refresh drew the saved posts under
     * "Checked just now", which is the one thing a saved copy must never say.
     */
    data class Read(val feed: CollegeFeed, val fromCache: Boolean = false) : FeedRead()
    data class Unreadable(val reason: String) : FeedRead()
}

object CollegeFeedParser {

    /** The schema this build understands. A newer feed is not guessed at. */
    const val SCHEMA = 1

    // The phone this runs on can be as old as Android 6, where neither the "XXX" offset pattern
    // nor java.time exists, so the timestamp is read by hand: the parts come out of a fixed
    // pattern and the offset is subtracted as minutes.
    private val isoRe = Regex(
        "^(\\d{4})-(\\d{2})-(\\d{2})T(\\d{2}):(\\d{2}):(\\d{2})(?:\\.\\d+)?(Z|[+-]\\d{2}:?\\d{2})$"
    )

    internal fun parseTimestamp(raw: String): Long {
        val m = isoRe.find(raw.trim()) ?: return 0L
        val g = m.groupValues
        // Groups: year, month, day, hour, minute, second, then the zone (the fraction group is
        // non-capturing, so it does not count).
        val zone = g[7]
        val offsetMinutes = if (zone == "Z") {
            0
        } else {
            val digits = zone.replace(":", "")
            val sign = if (digits.startsWith("-")) -1 else 1
            val hh = digits.substring(1, 3).toIntOrNull() ?: return 0L
            val mm = digits.substring(3, 5).toIntOrNull() ?: return 0L
            sign * (hh * 60 + mm)
        }
        val calendar = java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(
                g[1].toInt(), g[2].toInt() - 1, g[3].toInt(),
                g[4].toInt(), g[5].toInt(), g[6].toInt()
            )
        }
        return calendar.timeInMillis - offsetMinutes * 60_000L
    }

    fun parse(raw: String): FeedRead {
        val root = runCatching { JSONObject(raw) }.getOrNull()
            ?: return FeedRead.Unreadable("The channel feed is not in a form the app can read.")
        val schema = root.optInt("schema", -1)
        if (schema != SCHEMA) {
            return FeedRead.Unreadable(
                "The channel feed is a newer version than this app reads. Updating the app will show it."
            )
        }
        // Only the app's own channel is read. The college's first-year channel used to travel in
        // the same document under the root keys; it is a restricted channel, the app has no
        // business carrying it, and nothing at the root is read any more: a document that carries
        // it is read for the app's own channel alone.
        val ownJson = root.optJSONObject("announcements")
            ?: return FeedRead.Unreadable("The feed does not carry the app's own channel.")
        val channelJson = ownJson.optJSONObject("channel")
            ?: return FeedRead.Unreadable("The feed has no channel details in it.")
        val title = channelJson.optString("title").trim()
        if (title.isEmpty()) {
            return FeedRead.Unreadable("The feed does not say which channel it is.")
        }
        val channel = FeedChannel(
            id = channelJson.opt("id")?.toString().orEmpty(),
            title = title,
            photoUrl = channelJson.optString("photo_url").takeIf { it.isNotBlank() && it != "null" },
            postCount = channelJson.optInt("post_count", 0)
        )
        val postsJson = ownJson.optJSONArray("posts") ?: JSONArray()
        val posts = ArrayList<FeedPost>(postsJson.length())
        for (i in 0 until postsJson.length()) {
            val post = postsJson.optJSONObject(i) ?: continue
            posts.add(readPost(post) ?: continue)
        }
        return FeedRead.Read(
            CollegeFeed(
                channel = channel,
                posts = posts.sortedByDescending { it.postedAtMillis },
                generatedAtText = ownJson.optString("generated_at")
            )
        )
    }

    /**
     * The app's own channel arrives in the same document, under its own key, in the same shape as
     * the college's. It is read the same way and kept apart, so a post from one channel can never
     * be shown as the other's. A document without it, or with one this build cannot read, simply
     * has no second channel: that is not an error in the college's feed.
     */
    private fun readPost(json: JSONObject): FeedPost? {
        val id = json.opt("id")?.toString()?.trim().orEmpty()
        val dateText = json.optString("date").trim()
        if (id.isEmpty() || dateText.isEmpty()) return null
        val millis = parseTimestamp(dateText)
        // A post with no readable date is not shown: a post without its time is not the post the
        // channel published.
        if (millis <= 0L) return null
        val mediaJson = json.optJSONArray("media") ?: JSONArray()
        val media = ArrayList<FeedMedia>(mediaJson.length())
        for (i in 0 until mediaJson.length()) {
            val m = mediaJson.optJSONObject(i) ?: continue
            media.add(
                FeedMedia(
                    kind = kindOf(m.optString("kind")),
                    url = m.optString("url").takeIf { it.isNotBlank() && it != "null" },
                    fileName = m.optString("file_name").takeIf { it.isNotBlank() && it != "null" },
                    sizeBytes = m.optLong("size_bytes", 0L),
                    mimeType = m.optString("mime_type"),
                    width = m.optInt("width", 0),
                    height = m.optInt("height", 0),
                    hosted = !m.has("hosted") || m.optBoolean("hosted", true),
                    durationSeconds = if (m.isNull("duration_seconds")) null else m.optInt("duration_seconds"),
                    thumbnailUrl = m.optString("thumbnail_url").takeIf { it.isNotBlank() && it != "null" }
                )
            )
        }
        return FeedPost(
            id = id,
            postedAtMillis = millis,
            postedAtText = dateText,
            text = json.optString("text"),
            media = media,
            editedAtText = json.optString("edited_at").takeIf { it.isNotBlank() && it != "null" },
            entities = readEntities(json),
            statedLinks = readLinks(json)
        )
    }

    private fun readEntities(json: JSONObject): List<FeedEntity> {
        val arr = json.optJSONArray("entities") ?: return emptyList()
        val out = ArrayList<FeedEntity>(arr.length())
        for (i in 0 until arr.length()) {
            val e = arr.optJSONObject(i) ?: continue
            val type = e.optString("type").trim()
            if (type.isEmpty()) continue
            out.add(
                FeedEntity(
                    type = type,
                    offset = e.optInt("offset", -1),
                    length = e.optInt("length", 0),
                    text = e.optString("text"),
                    url = e.optString("url").takeIf { it.isNotBlank() && it != "null" }
                )
            )
        }
        return out
    }

    private fun readLinks(json: JSONObject): List<String> {
        val arr = json.optJSONArray("links") ?: return emptyList()
        val out = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            val l = arr.optJSONObject(i) ?: continue
            val url = l.optString("url").trim()
            if (url.isNotEmpty()) out.add(url)
        }
        return out
    }

    private fun kindOf(raw: String): FeedMediaKind = when (raw.trim().lowercase(Locale.US)) {
        "photo" -> FeedMediaKind.PHOTO
        "document" -> FeedMediaKind.DOCUMENT
        "video" -> FeedMediaKind.VIDEO
        "audio" -> FeedMediaKind.AUDIO
        else -> FeedMediaKind.OTHER
    }
}

object CollegeFeedRepository {

    const val FEED_URL =
        "https://raw.githubusercontent.com/shubham-sharma-06543/ARSD-Campus/feed-data/feed/feed.json"

    fun cacheFile(ctx: android.content.Context): java.io.File =
        java.io.File(java.io.File(ctx.filesDir, "feed"), "feed.json")

    fun stampFile(ctx: android.content.Context): java.io.File =
        java.io.File(java.io.File(ctx.filesDir, "feed"), "fetched_at")

    /** The last copy read from the host, or null when this phone has never read one. */
    fun readCached(ctx: android.content.Context): CollegeFeed? {
        val f = cacheFile(ctx)
        if (!f.exists() || f.length() == 0L) return null
        val raw = runCatching { f.readText() }.getOrNull() ?: return null
        return (CollegeFeedParser.parse(raw) as? FeedRead.Read)?.feed
    }

    fun cachedAtMillis(ctx: android.content.Context): Long =
        runCatching { stampFile(ctx).readText().trim().toLong() }.getOrDefault(0L)

    /**
     * Reads the feed from the host and keeps a copy. A host that cannot be reached is not an empty
     * channel: the last good copy is returned, and with no copy at all the reason is a plain one.
     */
    private val http = com.arsdportal.core.NetworkClient()

    suspend fun refresh(ctx: android.content.Context): FeedRead =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val fresh = runCatching { http.get(FEED_URL).body }.getOrNull()
        if (fresh.isNullOrBlank()) {
            val cached = readCached(ctx)
            return@withContext if (cached != null) {
                FeedRead.Read(cached, fromCache = true)
            } else {
                // The phone may well be online: this also covers a host that answered with
                // something other than the feed. Saying "check your internet connection" here
                // sent a student to their settings for a fault that was not theirs.
                FeedRead.Unreadable("The channel could not be read from the internet just now.")
            }
        }
        val read = CollegeFeedParser.parse(fresh)
        if (read is FeedRead.Read) {
            runCatching {
                cacheFile(ctx).parentFile?.mkdirs()
                // Written to a temporary file and moved into place: a phone that lost power
                // halfway through a write used to keep half a feed, and half a feed is not a
                // document this app can read - so the last good copy was gone with it. The move
                // happens first, and the old file is only removed when the move could not replace
                // it, so the last good copy is never deleted for a write that then fails.
                val target = cacheFile(ctx)
                val staged = java.io.File(target.parentFile, target.name + ".new")
                staged.writeText(fresh)
                if (!staged.renameTo(target)) {
                    if (target.exists()) target.delete()
                    staged.renameTo(target)
                }
                stampFile(ctx).writeText(System.currentTimeMillis().toString())
            }
        }
        read
    }
}
