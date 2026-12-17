package com.arsdportal.ui.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.arsdportal.AppUiState
import com.arsdportal.R
import com.arsdportal.ui.components.CleanSurfaceCard
import com.arsdportal.ui.components.EmptyOrErrorState
import com.arsdportal.ui.components.CompactActionRow
import com.arsdportal.ui.components.SubtleDivider
import com.arsdportal.ui.theme.Spacing

// The two pages on the college's own portal that are a student's to fill in. The app reads them and
// does not write to them: every request it makes is a GET.
private const val IA_CONFIRM_URL =
    "https://arsdcollege.in/Internet/Student/Submit_Confirmation_Of_IA_Marks.aspx"
private const val TENTATIVE_FORM_URL =
    "https://arsdcollege.in/Internet/Student/Std_Tentative_Exam_Form_New.aspx"

/**
 * The two things on the portal that are his to do, on one screen.
 *
 * Both open the college portal inside the app, with his session, and both say so. Neither reads like
 * a submit: he told us not to press the IA confirmation until the marks are uploaded, so the row shows
 * the portal's own status - and says "Nil" when the portal says Nil - and offers only the way to the
 * page. The app does not confirm anything on his behalf.
 */
@Composable
fun YourActionsScreen(state: AppUiState, onOpenWebPortal: (String, String, Boolean) -> Unit) {
    val snapshot = state.snapshot
    LazyColumn(
        contentPadding = PaddingValues(Spacing.screen),
        verticalArrangement = Arrangement.spacedBy(Spacing.betweenCards),
        modifier = Modifier.fillMaxSize()
    ) {
        if (snapshot == null) {
            item {
                // Two sentences, not a row. A row here was a button that did nothing: it carried the
                // tap target and the chevron-free shape of every other row on the screen, and a
                // student could press it all day.
                EmptyOrErrorState(
                    title = stringResource(R.string.you_actions_no_record),
                    body = stringResource(R.string.you_actions_no_record_hint)
                )
            }
        } else {
            item {
                CleanSurfaceCard {
                    val status = snapshot.iaConfirmStatus.trim()
                    CompactActionRow(
                        title = stringResource(R.string.you_ia_title),
                        subtitle = if (status.isBlank()) {
                            stringResource(R.string.you_ia_subtitle_unknown)
                        } else {
                            stringResource(R.string.you_ia_subtitle, status)
                        },
                        showsChevron = false,
                        onClick = {
                            onOpenWebPortal(
                                "Internal assessment confirmation",
                                IA_CONFIRM_URL,
                                true
                            )
                        }
                    )
                    SubtleDivider()
                    CompactActionRow(
                        title = stringResource(R.string.you_tentative_title),
                        subtitle = stringResource(R.string.you_tentative_subtitle),
                        showsChevron = false,
                        onClick = {
                            onOpenWebPortal(
                                "Tentative exam form",
                                TENTATIVE_FORM_URL,
                                true
                            )
                        }
                    )
                }
            }
        }
    }
}
