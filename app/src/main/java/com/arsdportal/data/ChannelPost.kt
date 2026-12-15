package com.arsdportal.data

/**
 * A post in the college's channel, read from the way the college writes it.
 *
 * A post is typed in as plain text with fields at the start of a line: a type, a title on the same
 * line, a preview, the description, and a pinned marker at the end. Everything the app shows comes
 * from those fields, and nothing from them may leak into the body: a student reading a post must
 * never see "Preview:" or "Pinned: Yes" in the words of the post itself.
 *
 * A post that does not follow the shape is not an error. [ChannelPostParser.parse] returns null and
 * the app shows the text as it was published, because a channel that changes how it writes must not
 * make its posts disappear.
 */
enum class ChannelPostType {
    NORMAL,
    URGENT,
    EXAM,
    HOLIDAY,
    NOTICE;

    companion object {
        fun ofWord(word: String): ChannelPostType? = when (word.trim().lowercase()) {
            "normal" -> NORMAL
            "urgent" -> URGENT
            "exam", "exams" -> EXAM
            "holiday", "holidays" -> HOLIDAY
            "notice", "notices" -> NOTICE
            else -> null
        }
    }
}

data class ChannelPostFields(
    val type: ChannelPostType,
    val title: String,
    val preview: String,
    /** The whole description, with its paragraphs and its bullets exactly as written. */
    val description: String,
    val pinned: Boolean
) {
    /**
     * The links a student can open from this post. Only http and https addresses are links: an
     * email address written in the description stays words in the description, because tapping it
     * must not start a mail app from a college notice.
     */
    val links: List<String>
        get() = LINK.findAll(description).map { it.value }.distinct().toList()

    /** The description in the lines it was written in, so a bulleted list stays a list. */
    val descriptionLines: List<String>
        get() = description.split("\n").map { it.trimEnd() }

    private companion object {
        val LINK = Regex("https?://[^\\s)]+")
    }
}

object ChannelPostParser {

    private val typed = Regex("^\\s*(normal|urgent|exam|exams|holiday|holidays|notice|notices)\\s*:\\s*(.*)$", RegexOption.IGNORE_CASE)
    private val urgentBare = Regex("^\\s*urgent\\s+(.*)$", RegexOption.IGNORE_CASE)
    private val previewField = Regex("^\\s*preview\\s*:\\s*(.*)$", RegexOption.IGNORE_CASE)
    private val descriptionField = Regex("^\\s*description\\s*:\\s*(.*)$", RegexOption.IGNORE_CASE)
    private val pinnedField = Regex("^\\s*pinned\\s*:\\s*(.*)$", RegexOption.IGNORE_CASE)

    /**
     * Reads a post written in the channel's shape, or null when it is not written that way.
     */
    fun parse(raw: String): ChannelPostFields? {
        if (raw.isBlank()) return null
        val lines = raw.replace("\r\n", "\n").split("\n")

        var type: ChannelPostType? = null
        var title = ""
        var preview = ""
        val description = StringBuilder()
        var descriptionStarted = false
        var pinned = false
        var finished = false

        for (line in lines) {
            if (finished) continue
            if (type == null) {
                val typedMatch = typed.find(line)
                val bareUrgent = if (typedMatch == null) urgentBare.find(line) else null
                when {
                    typedMatch != null -> {
                        type = ChannelPostType.ofWord(typedMatch.groupValues[1]) ?: return null
                        title = typedMatch.groupValues[2].trim()
                        continue
                    }
                    bareUrgent != null -> {
                        type = ChannelPostType.URGENT
                        title = bareUrgent.groupValues[1].trim()
                        continue
                    }
                }
            }
            if (!descriptionStarted) {
                val previewMatch = previewField.find(line)
                if (previewMatch != null) {
                    preview = previewMatch.groupValues[1].trim()
                    continue
                }
                val descriptionMatch = descriptionField.find(line)
                if (descriptionMatch != null) {
                    description.append(descriptionMatch.groupValues[1].trimEnd())
                    descriptionStarted = true
                    continue
                }
                continue
            }
            val pinnedMatch = pinnedField.find(line)
            if (pinnedMatch != null) {
                pinned = isYes(pinnedMatch.groupValues[1])
                finished = true
                continue
            }
            description.append('\n').append(line)
        }

        val kind = type ?: return null
        if (title.isBlank()) return null
        val body = description.toString().trim('\n').trimEnd()
        return ChannelPostFields(
            type = kind,
            title = title,
            preview = preview,
            description = body,
            pinned = pinned
        )
    }

    private fun isYes(raw: String): Boolean = when (raw.trim().lowercase()) {
        "yes", "y", "true", "1", "pinned" -> true
        else -> false
    }
}
