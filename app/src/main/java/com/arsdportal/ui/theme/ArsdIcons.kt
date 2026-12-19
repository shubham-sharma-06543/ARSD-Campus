package com.arsdportal.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.*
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
 * Weight: Rounded throughout. The arrows and the menu book are the auto-mirrored versions, so
 * they flip in a right-to-left layout instead of pointing the wrong way.
 */
object ArsdIcons {
    val AccessibilityNew: ImageVector get() = Icons.Rounded.AccessibilityNew
    val AccountBalance: ImageVector get() = Icons.Rounded.AccountBalance
    val Add: ImageVector get() = Icons.Rounded.Add
    val ArrowBack: ImageVector get() = Icons.AutoMirrored.Rounded.ArrowBack
    val Assessment: ImageVector get() = Icons.Rounded.Assessment
    val ArrowDropDown: ImageVector get() = Icons.Rounded.ArrowDropDown
    val ArrowForward: ImageVector get() = Icons.AutoMirrored.Rounded.ArrowForward
    val Badge: ImageVector get() = Icons.Rounded.Badge
    val BugReport: ImageVector get() = Icons.Rounded.BugReport
    val CalendarViewWeek: ImageVector get() = Icons.Rounded.CalendarViewWeek
    val Call: ImageVector get() = Icons.Rounded.Call
    val Chat: ImageVector get() = Icons.AutoMirrored.Rounded.Chat
    val Check: ImageVector get() = Icons.Rounded.Check
    val CheckCircle: ImageVector get() = Icons.Rounded.CheckCircle
    val Circle: ImageVector get() = Icons.Rounded.Circle
    val Clear: ImageVector get() = Icons.Rounded.Clear
    val Close: ImageVector get() = Icons.Rounded.Close
    val CloudDone: ImageVector get() = Icons.Rounded.CloudDone
    val CloudQueue: ImageVector get() = Icons.Rounded.CloudQueue
    val Code: ImageVector get() = Icons.Rounded.Code
    val ContactSupport: ImageVector get() = Icons.AutoMirrored.Rounded.ContactSupport
    val Copyright: ImageVector get() = Icons.Rounded.Copyright
    val DateRange: ImageVector get() = Icons.Rounded.DateRange
    val Delete: ImageVector get() = Icons.Rounded.Delete
    val DeleteSweep: ImageVector get() = Icons.Rounded.DeleteSweep
    val Description: ImageVector get() = Icons.Rounded.Description
    val Edit: ImageVector get() = Icons.Rounded.Edit
    val Email: ImageVector get() = Icons.Rounded.Email
    val EventAvailable: ImageVector get() = Icons.Rounded.EventAvailable
    val ExitToApp: ImageVector get() = Icons.AutoMirrored.Rounded.ExitToApp
    val Favorite: ImageVector get() = Icons.Rounded.Favorite
    val Gavel: ImageVector get() = Icons.Rounded.Gavel
    val Groups: ImageVector get() = Icons.Rounded.Groups
    val HelpOutline: ImageVector get() = Icons.AutoMirrored.Rounded.HelpOutline
    val History: ImageVector get() = Icons.Rounded.History
    val Home: ImageVector get() = Icons.Rounded.Home
    val Info: ImageVector get() = Icons.Rounded.Info
    val Key: ImageVector get() = Icons.Rounded.Key
    val KeyboardArrowRight: ImageVector get() = Icons.AutoMirrored.Rounded.KeyboardArrowRight
    val Language: ImageVector get() = Icons.Rounded.Language
    val Link: ImageVector get() = Icons.Rounded.Link
    val LocalHospital: ImageVector get() = Icons.Rounded.LocalHospital
    val Lock: ImageVector get() = Icons.Rounded.Lock
    val MenuBook: ImageVector get() = Icons.AutoMirrored.Rounded.MenuBook
    val MoreVert: ImageVector get() = Icons.Rounded.MoreVert
    val Notifications: ImageVector get() = Icons.Rounded.Notifications
    val NotificationsActive: ImageVector get() = Icons.Rounded.NotificationsActive
    val NotificationsNone: ImageVector get() = Icons.Rounded.NotificationsNone
    val OpenInNew: ImageVector get() = Icons.AutoMirrored.Rounded.OpenInNew
    val Palette: ImageVector get() = Icons.Rounded.Palette
    val PendingActions: ImageVector get() = Icons.Rounded.PendingActions
    val Person: ImageVector get() = Icons.Rounded.Person
    val PictureAsPdf: ImageVector get() = Icons.Rounded.PictureAsPdf
    val Public: ImageVector get() = Icons.Rounded.Public
    val QrCode2: ImageVector get() = Icons.Rounded.QrCode2
    val QrCodeScanner: ImageVector get() = Icons.Rounded.QrCodeScanner
    val Refresh: ImageVector get() = Icons.Rounded.Refresh
    val Schedule: ImageVector get() = Icons.Rounded.Schedule
    val School: ImageVector get() = Icons.Rounded.School
    val Search: ImageVector get() = Icons.Rounded.Search
    val Security: ImageVector get() = Icons.Rounded.Security
    val Settings: ImageVector get() = Icons.Rounded.Settings
    val Share: ImageVector get() = Icons.Rounded.Share
    val SupervisorAccount: ImageVector get() = Icons.Rounded.SupervisorAccount
    val Tune: ImageVector get() = Icons.Rounded.Tune
    val Visibility: ImageVector get() = Icons.Rounded.Visibility
    val VisibilityOff: ImageVector get() = Icons.Rounded.VisibilityOff
}
