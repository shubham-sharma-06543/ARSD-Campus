package com.arsdportal.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Every icon the app draws, in one place, in one weight.
 *
 * The app used to mix Filled and Outlined glyphs, which is what makes a screen look assembled
 * rather than designed: two arrows of different weight in the same row, a bell that is solid on
 * one screen and drawn on the next. This file is the single answer to "which icon is that", so a
 * screen asks for a name and never picks a style, and changing the weight of the whole app is one
 * edit here.
 *
 * Weight: Outlined throughout. The arrows and the menu book are the auto-mirrored versions, so
 * they flip in a right-to-left layout instead of pointing the wrong way.
 */
object ArsdIcons {
    val AccessibilityNew: ImageVector get() = Icons.Outlined.AccessibilityNew
    val AccountBalance: ImageVector get() = Icons.Outlined.AccountBalance
    val Add: ImageVector get() = Icons.Outlined.Add
    val ArrowBack: ImageVector get() = Icons.AutoMirrored.Outlined.ArrowBack
    val ArrowDropDown: ImageVector get() = Icons.Outlined.ArrowDropDown
    val ArrowForward: ImageVector get() = Icons.AutoMirrored.Outlined.ArrowForward
    val Badge: ImageVector get() = Icons.Outlined.Badge
    val BugReport: ImageVector get() = Icons.Outlined.BugReport
    val CalendarViewWeek: ImageVector get() = Icons.Outlined.CalendarViewWeek
    val Call: ImageVector get() = Icons.Outlined.Call
    val Chat: ImageVector get() = Icons.AutoMirrored.Outlined.Chat
    val Check: ImageVector get() = Icons.Outlined.Check
    val CheckCircle: ImageVector get() = Icons.Outlined.CheckCircle
    val Circle: ImageVector get() = Icons.Outlined.Circle
    val Clear: ImageVector get() = Icons.Outlined.Clear
    val Close: ImageVector get() = Icons.Outlined.Close
    val CloudDone: ImageVector get() = Icons.Outlined.CloudDone
    val CloudQueue: ImageVector get() = Icons.Outlined.CloudQueue
    val Code: ImageVector get() = Icons.Outlined.Code
    val ContactSupport: ImageVector get() = Icons.AutoMirrored.Outlined.ContactSupport
    val Copyright: ImageVector get() = Icons.Outlined.Copyright
    val DateRange: ImageVector get() = Icons.Outlined.DateRange
    val Delete: ImageVector get() = Icons.Outlined.Delete
    val DeleteSweep: ImageVector get() = Icons.Outlined.DeleteSweep
    val Description: ImageVector get() = Icons.Outlined.Description
    val Edit: ImageVector get() = Icons.Outlined.Edit
    val Email: ImageVector get() = Icons.Outlined.Email
    val EventAvailable: ImageVector get() = Icons.Outlined.EventAvailable
    val ExitToApp: ImageVector get() = Icons.AutoMirrored.Outlined.ExitToApp
    val Favorite: ImageVector get() = Icons.Outlined.Favorite
    val Gavel: ImageVector get() = Icons.Outlined.Gavel
    val Groups: ImageVector get() = Icons.Outlined.Groups
    val HelpOutline: ImageVector get() = Icons.AutoMirrored.Outlined.HelpOutline
    val History: ImageVector get() = Icons.Outlined.History
    val Home: ImageVector get() = Icons.Outlined.Home
    val Info: ImageVector get() = Icons.Outlined.Info
    val Key: ImageVector get() = Icons.Outlined.Key
    val KeyboardArrowRight: ImageVector get() = Icons.AutoMirrored.Outlined.KeyboardArrowRight
    val Language: ImageVector get() = Icons.Outlined.Language
    val Link: ImageVector get() = Icons.Outlined.Link
    val LocalHospital: ImageVector get() = Icons.Outlined.LocalHospital
    val Lock: ImageVector get() = Icons.Outlined.Lock
    val MenuBook: ImageVector get() = Icons.AutoMirrored.Outlined.MenuBook
    val MoreVert: ImageVector get() = Icons.Outlined.MoreVert
    val Notifications: ImageVector get() = Icons.Outlined.Notifications
    val NotificationsActive: ImageVector get() = Icons.Outlined.NotificationsActive
    val NotificationsNone: ImageVector get() = Icons.Outlined.NotificationsNone
    val OpenInNew: ImageVector get() = Icons.AutoMirrored.Outlined.OpenInNew
    val Palette: ImageVector get() = Icons.Outlined.Palette
    val PendingActions: ImageVector get() = Icons.Outlined.PendingActions
    val Person: ImageVector get() = Icons.Outlined.Person
    val PictureAsPdf: ImageVector get() = Icons.Outlined.PictureAsPdf
    val Public: ImageVector get() = Icons.Outlined.Public
    val QrCode2: ImageVector get() = Icons.Outlined.QrCode2
    val QrCodeScanner: ImageVector get() = Icons.Outlined.QrCodeScanner
    val Refresh: ImageVector get() = Icons.Outlined.Refresh
    val Schedule: ImageVector get() = Icons.Outlined.Schedule
    val School: ImageVector get() = Icons.Outlined.School
    val Search: ImageVector get() = Icons.Outlined.Search
    val Security: ImageVector get() = Icons.Outlined.Security
    val Settings: ImageVector get() = Icons.Outlined.Settings
    val Share: ImageVector get() = Icons.Outlined.Share
    val SupervisorAccount: ImageVector get() = Icons.Outlined.SupervisorAccount
    val Tune: ImageVector get() = Icons.Outlined.Tune
    val Visibility: ImageVector get() = Icons.Outlined.Visibility
}
