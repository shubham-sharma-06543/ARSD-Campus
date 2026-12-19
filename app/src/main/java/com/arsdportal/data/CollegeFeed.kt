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
     * The app's own "ARSD Campus Updates" channel, when the feed carries it. It is a separate
     * channel with its own name and its own posts, never mixed into the college's.
     */
    val own: CollegeFeed? = null
)

/**
 * The result of reading a feed. A feed the app cannot read is a plain fact with a reason, never an
 * empty channel: an empty channel would read as "the college posted nothing".
 */
sealed class FeedRead {
    data class Read(val feed: CollegeFeed) : FeedRead()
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
        val channelJson = root.optJSONObject("channel")
            ?: return FeedRead.Unreadable("The channel feed has no channel details in it.")
        val title = channelJson.optString("title").trim()
        if (title.isEmpty()) {
            return FeedRead.Unreadable("The channel feed does not say which channel it is.")
        }
        val channel = FeedChannel(
            id = channelJson.opt("id")?.toString().orEmpty(),
            title = title,
            photoUrl = channelJson.optString("photo_url").takeIf { it.isNotBlank() && it != "null" },
            postCount = channelJson.optInt("post_count", 0)
        )
        val postsJson = root.optJSONArray("posts") ?: JSONArray()
        val posts = ArrayList<FeedPost>(postsJson.length())
        for (i in 0 until postsJson.length()) {
            val post = postsJson.optJSONObject(i) ?: continue
            posts.add(readPost(post) ?: continue)
        }
        return FeedRead.Read(
            CollegeFeed(
                channel = channel,
                posts = posts,
                generatedAtText = root.optString("generated_at"),
                own = readOwnChannel(root.optJSONObject("announcements"))
            )
        )
    }

    /**
     * The app's own channel arrives in the same document, under its own key, in the same shape as
     * the college's. It is read the same way and kept apart, so a post from one channel can never
     * be shown as the other's. A document without it, or with one this build cannot read, simply
     * has no second channel: that is not an error in the college's feed.
     */
    private fun readOwnChannel(json: JSONObject?): CollegeFeed? {
        if (json == null) return null
        val channelJson = json.optJSONObject("channel") ?: return null
        val title = channelJson.optString("title").trim()
        if (title.isEmpty()) return null
        val channel = FeedChannel(
            id = channelJson.opt("id")?.toString().orEmpty(),
            title = title,
            photoUrl = channelJson.optString("photo_url").takeIf { it.isNotBlank() && it != "null" },
            postCount = channelJson.optInt("post_count", 0)
        )
        val postsJson = json.optJSONArray("posts") ?: JSONArray()
        val posts = ArrayList<FeedPost>(postsJson.length())
        for (i in 0 until postsJson.length()) {
            val post = postsJson.optJSONObject(i) ?: continue
            posts.add(readPost(post) ?: continue)
        }
        return CollegeFeed(
            channel = channel,
            posts = posts.sortedByDescending { it.postedAtMillis },
            generatedAtText = json.optString("generated_at")
        )
    }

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

/**
 * Who sees the channel at all. It is the college's first-year batch channel, so the gate is the
 * student, not the post: an enrollment beginning 26 is the 2026 admission batch, and when the
 * portal has not given an enrollment yet the first semester stands in for it. Every other batch
 * sees no channel, and no per-post filtering happens anywhere.
 */
object FeedGate {
    fun visible(enrolment: String, semester: String): Boolean {
        val e = enrolment.trim()
        val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Kolkata"))
        val academicStartYear = cal.get(java.util.Calendar.YEAR) -
            if (cal.get(java.util.Calendar.MONTH) < java.util.Calendar.JULY) 1 else 0
        val currentBatchPrefix = (academicStartYear % 100).toString().padStart(2, '0')
        if (e.startsWith(currentBatchPrefix)) return true
        if (e.isNotEmpty()) return false
        val s = semester.trim().trimStart('0')
        return s == "1" || s == "2" || s.equals("I", ignoreCase = true) || s.equals("II", ignoreCase = true)
    }
}

/**
 * Where the channel feed comes from and where its last good copy lives. A copy the host serves
 * from its own cache is still a real copy, so an unchanged feed is not treated as no answer: the
 * post list is the channel's, and the line under the section says when it was fetched.
 */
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

    fun clearCache(ctx: android.content.Context) {
        runCatching { cacheFile(ctx).delete() }
        runCatching { stampFile(ctx).delete() }
    }

    /**
     * Reads the feed from the host and keeps a copy. A host that cannot be reached is not an empty
     * channel: the last good copy is returned, and with no copy at all the reason is a plain one.
     */
    private val http = com.arsdportal.core.NetworkClient()

    suspend fun refresh(ctx: android.content.Context): FeedRead =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val fresh = try {
            http.get(FEED_URL).body
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: com.arsdportal.core.RequestCancelledException) {
            throw e
        } catch (_: Throwable) {
            null
        }
        if (fresh.isNullOrBlank()) {
            val cached = readCached(ctx)
            return@withContext if (cached != null) {
                FeedRead.Read(cached)
            } else {
                FeedRead.Unreadable("The channel could not be read. Check your internet connection.")
            }
        }
        val read = CollegeFeedParser.parse(fresh)
        if (read is FeedRead.Read) {
            runCatching {
                cacheFile(ctx).parentFile?.mkdirs()
                cacheFile(ctx).writeText(fresh)
                stampFile(ctx).writeText(System.currentTimeMillis().toString())
            }
        }
        read
    }
}
