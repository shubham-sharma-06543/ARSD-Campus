package com.arsdportal.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The channel's own post, exactly as he published it, used as the test case. If the app ever drops
 * a field, mangles a bullet or leaks "Pinned: Yes" into the words of the post, this fails.
 */
class ChannelPostParserTest {

    private val published = """
Normal: Welcome to ARSD Campus!
Preview: Your college life, now just a tap away. Stay informed, stay connected, and never miss an important update!
Description: Welcome to ARSD Campus - built for students, by a student.

College life should be about learning, exploring, and creating memories, not searching through countless groups and websites for important information.

ARSD Campus is designed to bring your college experience closer to you. From important announcements and examination updates to college events, holidays, deadlines, and academic information, everything is just a tap away.

Our vision is simple:

- Keep every student informed and connected.
- Make college information easier to access.
- Ensure an inclusive and accessible experience for everyone.
- Make everyday campus life a little easier.

This is just the beginning. More exciting features, improvements, and useful services are planned for the future.

Your voice matters!

Have a suggestion, an exciting feature idea, or found something that isn't working properly? I would genuinely love to hear from you.

Feel free to share your feedback, suggestions, and bug reports at student@example.com.

Your feedback will help shape the future of ARSD Campus. Together, we can build something truly useful for our entire college community.

Thank you for being part of this journey.

Warm regards,
Shubham Sharma
Developer and Creator, ARSD Campus
Student, Atma Ram Sanatan Dharma College

Pinned: Yes
""".trimStart('\n')

    @Test
    fun theTypeAndTitleComeFromTheFirstLine() {
        val post = ChannelPostParser.parse(published)
        assertNotNull(post)
        assertEquals(ChannelPostType.NORMAL, post!!.type)
        assertEquals("Welcome to ARSD Campus!", post.title)
    }

    @Test
    fun thePreviewIsKeptAsWritten() {
        val post = ChannelPostParser.parse(published)!!
        assertEquals(
            "Your college life, now just a tap away. Stay informed, stay connected, and never miss an important update!",
            post.preview
        )
    }

    @Test
    fun theWholeDescriptionIsKept() {
        val post = ChannelPostParser.parse(published)!!
        assertTrue(post.description.startsWith("Welcome to ARSD Campus - built for students, by a student."))
        assertTrue(post.description.contains("Our vision is simple:"))
        assertTrue(post.description.contains("Warm regards,\nShubham Sharma"))
        assertTrue(post.description.endsWith("Student, Atma Ram Sanatan Dharma College"))
    }

    @Test
    fun noFieldNameLeaksIntoTheBody() {
        val post = ChannelPostParser.parse(published)!!
        for (leak in listOf("Normal:", "Preview:", "Description:", "Pinned:")) {
            assertFalse("the body must not carry $leak", post.description.contains(leak))
            assertFalse("the title must not carry $leak", post.title.contains(leak))
            assertFalse("the preview must not carry $leak", post.preview.contains(leak))
        }
        assertFalse(post.description.contains("Yes"))
    }

    @Test
    fun theBulletsSurviveAsListLines() {
        val post = ChannelPostParser.parse(published)!!
        val lines = post.descriptionLines
        assertTrue(lines.contains("- Keep every student informed and connected."))
        assertTrue(lines.contains("- Make college information easier to access."))
        assertTrue(lines.contains("- Ensure an inclusive and accessible experience for everyone."))
        assertTrue(lines.contains("- Make everyday campus life a little easier."))
        // The blank line before the list survives, so the list reads as its own block.
        val firstBullet = lines.indexOf("- Keep every student informed and connected.")
        assertTrue(firstBullet > 0)
        assertEquals("", lines[firstBullet - 1].trim())
    }

    @Test
    fun theEmailStaysWordsAndIsNotALink() {
        val post = ChannelPostParser.parse(published)!!
        assertTrue(
            "the address must survive as words",
            Regex("[\\w.+-]+@[\\w.-]+\\.[\\w]+").containsMatchIn(post.description)
        )
        assertTrue("an email address must not become a link", post.links.isEmpty())
    }

    @Test
    fun pinnedIsRead() {
        assertTrue(ChannelPostParser.parse(published)!!.pinned)
    }

    @Test
    fun aLinkInTheDescriptionIsTheOnlyLink() {
        val raw = """
Notice: Date sheet published
Preview: The December date sheet is out.
Description: Read the sheet at https://example.org/sheet.pdf and check your paper code.

Pinned: No
""".trimStart('\n')
        val post = ChannelPostParser.parse(raw)!!
        assertEquals(ChannelPostType.NOTICE, post.type)
        assertEquals(listOf("https://example.org/sheet.pdf"), post.links)
        assertFalse(post.pinned)
    }

    @Test
    fun anUrgentWordWithoutAColonStillTypesThePost() {
        val post = ChannelPostParser.parse("URGENT College closed today\nPreview: Closed.\nDescription: The college is closed today.")!!
        assertEquals(ChannelPostType.URGENT, post.type)
        assertEquals("College closed today", post.title)
    }

    @Test
    fun aPostThatIsNotWrittenInTheShapeIsNotGuessedAt() {
        assertNull(ChannelPostParser.parse("The library will stay open till 6 pm during the examination weeks."))
        assertNull(ChannelPostParser.parse(""))
    }
}
