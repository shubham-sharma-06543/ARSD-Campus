package com.arsdportal

import com.arsdportal.data.ClassSlot
import com.arsdportal.data.PaperAttendance
import com.arsdportal.data.Snapshot
import com.arsdportal.widget.AttendanceWidget
import com.arsdportal.widget.NextClassWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Calendar

/**
 * The home-screen widgets' models, which are the one part of the release fixes that needs an
 * Android world: the attendance count reads its word from the app's plural resources, so the
 * model cannot be built without a real Resources.
 *
 * These are here rather than in ReleaseFixesVerificationTest so that the fifteen tests there stay
 * plain JVM tests. Robolectric is slower and proves more; only what needs it should pay for it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WidgetUiModelTest {

    private val resources = RuntimeEnvironment.getApplication().resources

    @Test
    fun placeholdersAndStateModelsAreBuiltFromARealResources() {
        val attPlaceholder = AttendanceWidget.loadingPlaceholder()
        assertEquals("...", attPlaceholder.percent)
        val nextPlaceholder = NextClassWidget.loadingPlaceholder()
        assertTrue(nextPlaceholder.subject.contains("Loading", ignoreCase = true))

        val attLocked = AttendanceWidget.buildUiModel(
            signedIn = true,
            locked = true,
            snapshot = null,
            targetPercent = 67,
            resources = resources
        )
        assertEquals("Locked", attLocked.percent)

        val snap = Snapshot(
            attendance = listOf(
                PaperAttendance("2322101101", "Political Theory", "TE", 20, 12, 20, 12, "Dr. Rao", emptyList())
            ),
            fetchedAt = 1_700_000_000_000L
        )
        val attReady = AttendanceWidget.buildUiModel(
            signedIn = true,
            locked = false,
            snapshot = snap,
            targetPercent = 67,
            resources = resources
        )
        assertEquals("60.0%", attReady.percent)
        assertTrue(attReady.detailIsWarning)

        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 15)
        }
        val nextActive = NextClassWidget.buildUiModel(
            signedIn = true,
            locked = false,
            slots = listOf(ClassSlot("1", 1, "10:00", "11:00", "Economics", "Dr. Sen", "12", "Theory")),
            now = cal
        )
        assertEquals("NOW IN CLASS", nextActive.tag)
        assertEquals("Economics", nextActive.subject)
    }
}
