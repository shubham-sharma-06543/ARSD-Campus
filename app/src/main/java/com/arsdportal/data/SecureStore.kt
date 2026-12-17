package com.arsdportal.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Encrypted local store backed by Android Keystore AES-256.
 * Account-specific data is strictly separated from device-level UI preferences
 * and wiped completely on logout.
 */
class SecureStore(context: Context) {

    private val appCtx = context.applicationContext
    private val docCacheDir = File(appCtx.filesDir, "doc_cache")
    private val docCacheLock = Any()
    private val prefs: SharedPreferences = createEncryptedPrefs(appCtx)

    private fun createEncryptedPrefs(appCtx: Context): SharedPreferences {
        fun open(): SharedPreferences {
            val key = MasterKey.Builder(appCtx)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            return EncryptedSharedPreferences.create(
                appCtx,
                "arsd_portal_secure",
                key,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }
        return try {
            open()
        } catch (_: Throwable) {
            // Recover cleanly if Keystore keys were reset across Android OS updates or on legacy API levels.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                appCtx.deleteSharedPreferences("arsd_portal_secure")
            } else {
                appCtx.getSharedPreferences("arsd_portal_secure", Context.MODE_PRIVATE).edit().clear().apply()
                File(appCtx.applicationInfo.dataDir, "shared_prefs/arsd_portal_secure.xml").delete()
            }
            try {
                open()
            } catch (_: Throwable) {
                runCatching {
                    val ks = java.security.KeyStore.getInstance("AndroidKeyStore")
                    ks.load(null)
                    if (ks.containsAlias(MasterKey.DEFAULT_MASTER_KEY_ALIAS)) {
                        ks.deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)
                    }
                }
                open()
            }
        }
    }

    // ---- Onboarding & Legal Acknowledgement (device-level) ----

    var disclaimerAccepted: Boolean
        get() = prefs.getBoolean("disclaimerAccepted", false)
        set(v) = prefs.edit().putBoolean("disclaimerAccepted", v).apply()

    var acceptedDisclaimerVersion: Int
        get() = prefs.getInt("acceptedDisclaimerVersion", 0)
        set(v) = prefs.edit().putInt("acceptedDisclaimerVersion", v).apply()

    var acceptedAtMillis: Long
        get() = prefs.getLong("acceptedAtMillis", 0L)
        set(v) = prefs.edit().putLong("acceptedAtMillis", v).apply()

    var firstLoginWelcomeShown: Boolean
        get() = prefs.getBoolean("firstLoginWelcomeShown", false)
        set(v) = prefs.edit().putBoolean("firstLoginWelcomeShown", v).apply()

    var lastUpdateCheckAt: Long
        get() = prefs.getLong("lastUpdateCheckAt", 0L)
        set(v) = prefs.edit().putLong("lastUpdateCheckAt", v).apply()

    /** The college's staff list, cached as name and code lines so it survives a failed fetch. */
    /** The push token this phone was given, kept in the same encrypted store as everything else. */
    /** How many registration attempts have failed in a row, so the next try waits longer. */
    var pushFailures: Int
        get() = prefs.getInt("pushFailures", 0).coerceIn(0, 20)
        set(v) = prefs.edit().putInt("pushFailures", v.coerceIn(0, 20)).apply()

    /** Whether the one notification permission request has already been made. */
    var pushAskedOnce: Boolean
        get() = prefs.getBoolean("pushAskedOnce", false)
        set(v) = prefs.edit().putBoolean("pushAskedOnce", v).apply()

    var pushToken: String
        get() = prefs.getString("pushToken", "") ?: ""
        set(v) = prefs.edit().putString("pushToken", v).apply()

    /** When this phone last told the endpoint where it is, so it does not say it again daily. */
    var pushRegisteredAt: Long
        get() = prefs.getLong("pushRegisteredAt", 0L)
        set(v) = prefs.edit().putLong("pushRegisteredAt", v).apply()

    /** The exact token the endpoint has accepted, so an unchanged one is not sent again. */
    var pushRegisteredToken: String
        get() = prefs.getString("pushRegisteredToken", "") ?: ""
        set(v) = prefs.edit().putString("pushRegisteredToken", v).apply()

    /** Why the last attempt failed, in a few words, so the You tab can say it. Never record data. */
    var pushLastError: String
        get() = prefs.getString("pushLastError", "") ?: ""
        set(v) = prefs.edit().putString("pushLastError", v).apply()

    /** When it last tried, so a failed attempt waits before trying again. */
    var pushAttemptedAt: Long
        get() = prefs.getLong("pushAttemptedAt", 0L)
        set(v) = prefs.edit().putLong("pushAttemptedAt", v).apply()

    var teacherDirectory: String
        get() = prefs.getString("teacherDirectory", "") ?: ""
        set(v) = prefs.edit().putString("teacherDirectory", v).apply()

    var teacherDirectoryAt: Long
        get() = prefs.getLong("teacherDirectoryAt", 0L)
        set(v) = prefs.edit().putLong("teacherDirectoryAt", v).apply()

    /** Question papers already matched for this student, so a second visit is instant. */
    var pyqCache: String
        get() = prefs.getString("pyqCache", "") ?: ""
        set(v) = prefs.edit().putString("pyqCache", v).apply()

    var pyqCacheAt: Long
        get() = prefs.getLong("pyqCacheAt", 0L)
        set(v) = prefs.edit().putLong("pyqCacheAt", v).apply()

    /** The change list of the version installed through the app, so Settings can show it. */

    /** The release a student asked not to be offered again, by its tag. */
    var dismissedUpdateTag: String
        get() = prefs.getString("dismissedUpdateTag", "") ?: ""
        set(v) = prefs.edit().putString("dismissedUpdateTag", v).apply()

    /**
     * The release a background check found, so the app can show it when it opens instead of
     * asking GitHub the same question again with the request it has already spent.
     */
    var offeredUpdateJson: String
        get() = prefs.getString("offeredUpdateJson", "") ?: ""
        set(v) = prefs.edit().putString("offeredUpdateJson", v).apply()

    /** Persisted pending update metadata so granting Unknown App Sources survives process restart. */
    var pendingUpdateJson: String
        get() = prefs.getString("pendingUpdateJson", "") ?: ""
        set(v) = prefs.edit().putString("pendingUpdateJson", v).apply()

    fun publicCacheFetchedAt(key: String): Long = prefs.getLong("pub_ts_$key", 0L)

    fun markPublicCacheFetched(key: String, atMillis: Long = System.currentTimeMillis()) {
        prefs.edit().putLong("pub_ts_$key", atMillis).apply()
    }

    // ---- Credentials & Session ----

    var lastRoll: String
        get() = prefs.getString("lastRoll", "") ?: ""
        set(v) = prefs.edit().putString("lastRoll", v).apply()

    var lastName: String
        get() = prefs.getString("lastName", "") ?: ""
        set(v) = prefs.edit().putString("lastName", v).apply()

    var rememberIdentity: Boolean
        get() = prefs.getBoolean("rememberIdentity", true)
        set(v) = prefs.edit().putBoolean("rememberIdentity", v).apply()

    var roll: String
        get() = prefs.getString("roll", "") ?: ""
        set(v) = prefs.edit().putString("roll", v).apply()

    var studentName: String
        get() = prefs.getString("studentName", "") ?: ""
        set(v) = prefs.edit().putString("studentName", v).apply()

    var password: String
        get() = prefs.getString("password", "") ?: ""
        set(v) = prefs.edit().putString("password", v).apply()

    var cookies: String
        get() = prefs.getString("cookies", "") ?: ""
        set(v) = prefs.edit().putString("cookies", v).apply()

    fun hasLogin(): Boolean = roll.isNotBlank() && password.isNotBlank()

    /**
     * True when this phone still holds a record for a student, even if the password is
     * gone because the portal session expired. The saved attendance and marks stay
     * readable in that state; only a refresh needs credentials.
     */
    fun hasStoredRecord(): Boolean = roll.isNotBlank() || loadSnapshot() != null

    // ---- App Preferences (non-PII) ----

    var themeMode: ThemeMode
        get() {
            val raw = prefs.getString("themeMode", ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name
            return runCatching { ThemeMode.valueOf(raw) }.getOrDefault(ThemeMode.SYSTEM)
        }
        set(v) = prefs.edit().putString("themeMode", v.name).apply()

    var highContrast: Boolean
        get() = prefs.getBoolean("highContrast", false)
        set(v) = prefs.edit().putBoolean("highContrast", v).apply()

    /**
     * How much larger this app's text is than the phone asks for, 1.0 meaning exactly as asked.
     * It multiplies the phone's own font scale rather than replacing it, so a student who has
     * already made every app bigger is not quietly made smaller by turning this on.
     */
    var textScale: Float
        get() = prefs.getFloat("textScale", 1f).coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE)
        set(v) = prefs.edit().putFloat("textScale", v.coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE)).apply()

    /** True when the student asked the app to stop animating things. */
    var reduceMotion: Boolean
        get() = prefs.getBoolean("reduceMotion", false)
        set(v) = prefs.edit().putBoolean("reduceMotion", v).apply()

    /** The accent palette. An unknown or missing value falls back to the app's own blue. */
    var accent: AccentPalette
        get() {
            val raw = prefs.getString("accent", AccentPalette.BLUE.name) ?: AccentPalette.BLUE.name
            return runCatching { AccentPalette.valueOf(raw) }.getOrDefault(AccentPalette.BLUE)
        }
        set(v) = prefs.edit().putString("accent", v.name).apply()

    /** True-black surfaces for an OLED panel. Only affects the dark palette. */
    var amoledBlack: Boolean
        get() = prefs.getBoolean("amoledBlack", false)
        set(v) = prefs.edit().putBoolean("amoledBlack", v).apply()

    /** Take the palette from the wallpaper. Read only on Android 12 and above. */
    var dynamicColour: Boolean
        get() = prefs.getBoolean("dynamicColour", false)
        set(v) = prefs.edit().putBoolean("dynamicColour", v).apply()

    var biometricLock: Boolean
        get() = prefs.getBoolean("biometricLock", false)
        set(v) = prefs.edit().putBoolean("biometricLock", v).apply()

    var shortageAlerts: Boolean
        get() = prefs.getBoolean("shortageAlerts", true)
        set(v) = prefs.edit().putBoolean("shortageAlerts", v).apply()

    /**
     * Whether the one question about attendance alerts has been answered.
     *
     * False on a phone that has never been asked, which is every student until they meet the screen
     * once, including a student upgrading from a version that never asked. Attendance alerts are off
     * until it is true: a background sign-in to the portal is not something the app does for a
     * student who was never given the choice.
     */
    var attendanceAlertsAsked: Boolean
        get() = prefs.getBoolean("attendanceAlertsAsked", false)
        set(v) = prefs.edit().putBoolean("attendanceAlertsAsked", v).apply()

    /** Attendance alerts as they actually run: asked and answered yes, and the switch still on. */
    val attendanceAlertsActive: Boolean
        get() = com.arsdportal.notifications.ArsdAlerts.attendanceAlertsRun(attendanceAlertsAsked, shortageAlerts)

    /** Exam reminders are their own switch, so turning attendance alerts off does not stop them. */
    var examReminders: Boolean
        get() = prefs.getBoolean("examReminders", true)
        set(v) = prefs.edit().putBoolean("examReminders", v).apply()

    /**
     * The last few launches in milliseconds, newest first, comma separated. Written by the app
     * timing itself and read by the diagnostics section; nothing here leaves the phone.
     */
    var launchMillis: String
        get() = prefs.getString("launchMillis", "").orEmpty()
        set(v) = prefs.edit().putString("launchMillis", v).apply()

    var updateAlerts: Boolean
        get() = prefs.getBoolean("updateAlerts", false)
        set(v) = prefs.edit().putBoolean("updateAlerts", v).apply()

    /** Until when the app leaves GitHub's release API alone, after it said the limit was reached. */
    var updateCooldownUntil: Long
        get() = prefs.getLong("updateCooldownUntil", 0L)
        set(v) = prefs.edit().putLong("updateCooldownUntil", v).apply()

    /**
     * How often the phone checks the portal for a change in his record while the app is closed,
     * in minutes. 0 means never. One setting, so it can be slowed down or stopped without losing
     * the other notifications.
     */
    /** A notification when a sync finds a real change in his own record. */
    var recordNotifications: Boolean
        get() = prefs.getBoolean("recordNotifications", true)
        set(v) = prefs.edit().putBoolean("recordNotifications", v).apply()

    /** Off by default: a background sync is something a student turns on, not something done to them. */
    var recordSyncMinutes: Int
        get() = prefs.getInt("recordSyncMinutes", 0).coerceIn(0, 480)
        set(v) = prefs.edit().putInt("recordSyncMinutes", v.coerceIn(0, 480)).apply()

    var targetAttendancePercent: Int
        get() = prefs.getInt("targetAttendancePercent", 67).coerceIn(50, 95)
        set(v) = prefs.edit().putInt("targetAttendancePercent", v.coerceIn(50, 95)).apply()

    var lastShortageSignature: String
        get() = prefs.getString("lastShortageSignature", "") ?: ""
        set(v) = prefs.edit().putString("lastShortageSignature", v).apply()

    var lastExamReminderSignature: String
        get() = prefs.getString("lastExamReminderSignature", "") ?: ""
        set(v) = prefs.edit().putString("lastExamReminderSignature", v).apply()

    var lastWeeklyDigestAt: Long
        get() = prefs.getLong("lastWeeklyDigestAt", 0L)
        set(v) = prefs.edit().putLong("lastWeeklyDigestAt", v).apply()

    // ---- Account-Bound Data ----

    var timetableJson: String
        get() = prefs.getString("timetable", "") ?: ""
        set(v) = prefs.edit().putString("timetable", v).apply()

    fun saveExams(r: ExamResult) = prefs.edit().putString("exams", ExamsRepository.encode(r)).apply()

    fun loadExams(): ExamResult? =
        prefs.getString("exams", null)?.let { ExamsRepository.decode(it) }

    fun saveSnapshot(s: Snapshot) = prefs.edit().putString("snapshot", SnapshotJson.encode(s)).apply()

    fun loadSnapshot(): Snapshot? = prefs.getString("snapshot", null)?.let {
        runCatching { SnapshotJson.decode(it) }.getOrNull()
    }?.let { saved ->
        // A record written by an earlier build can hold a placeholder the parser now refuses, so
        // the saved profile is put through the same guard on the way in.
        saved.copy(profile = PortalParser.sanitizeProfile(saved.profile))
    }

    // ---- Public Cached Website Data ----

    fun saveNotices(list: List<CollegeNotice>, fetchedAt: Long) {
        val o = JSONObject()
        o.put("fetchedAt", fetchedAt)
        o.put("items", JSONArray().apply {
            list.forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id)
                    put("title", n.title)
                    put("dateText", n.dateText)
                    put("url", n.url)
                    put("category", n.category.name)
                    put("attachmentType", n.attachmentType)
                    put("source", n.source)
                })
            }
        })
        prefs.edit().putString("notices_cache", o.toString()).apply()
    }

    fun loadNotices(): Pair<List<CollegeNotice>, Long> {
        val raw = prefs.getString("notices_cache", null) ?: return emptyList<CollegeNotice>() to 0L
        return runCatching {
            val o = JSONObject(raw)
            val fetchedAt = o.optLong("fetchedAt", 0L)
            val arr = o.optJSONArray("items") ?: JSONArray()
            val out = ArrayList<CollegeNotice>(arr.length())
            for (i in 0 until arr.length()) {
                val n = arr.getJSONObject(i)
                val cat = runCatching { NoticeCategory.valueOf(n.optString("category")) }
                    .getOrDefault(NoticeCategory.GENERAL)
                out.add(
                    CollegeNotice(
                        id = n.optString("id"),
                        title = n.optString("title"),
                        dateText = n.optString("dateText"),
                        url = n.optString("url"),
                        category = cat,
                        attachmentType = n.optString("attachmentType"),
                        source = n.optString("source", "arsdcollege.ac.in")
                    )
                )
            }
            out to fetchedAt
        }.getOrElse { emptyList<CollegeNotice>() to 0L }
    }

    fun saveDepartmentTimetables(list: List<DepartmentTimetableLink>) {
        val arr = JSONArray()
        list.forEach {
            arr.put(JSONObject().apply {
                put("title", it.title)
                put("url", it.url)
            })
        }
        prefs.edit().putString("dept_timetables", arr.toString()).apply()
    }

    fun loadDepartmentTimetables(): List<DepartmentTimetableLink> {
        val raw = prefs.getString("dept_timetables", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                DepartmentTimetableLink(o.optString("title"), o.optString("url"))
            }
        }.getOrElse { emptyList() }
    }

    fun clearPublicCaches() {
        prefs.edit()
            .remove("notices_cache")
            .remove("dept_timetables")
            .remove("scholarships_cache")
            .remove("calendar_cache")
            .remove("events_cache")
            .remove("help_desk_cache")
            .remove("syllabi_cache")
            .remove("societies_cache")
            .remove("departments_cache")
            .remove("auto_timetable_cache")
            .remove("pub_ts_dept_timetables")
            .remove("pub_ts_scholarships")
            .remove("pub_ts_calendar")
            .remove("pub_ts_events")
            .remove("pub_ts_help_desk")
            .remove("pub_ts_syllabi")
            .remove("pub_ts_societies")
            .remove("pub_ts_departments")
            .apply()
        clearDocCache()
        // The exported PDF is the student's own copy of their record. Clearing saved pages must
        // not delete it; it goes only on log out, where the whole account is being removed.
    }

    fun clearExportsCache() {
        runCatching {
            File(appCtx.cacheDir, "exports").listFiles()?.forEach { it.delete() }
        }
    }

    fun loadCachedDocBytes(url: String): ByteArray? = synchronized(docCacheLock) {
        runCatching {
            val f = File(docCacheDir, docCacheKey(url))
            if (!f.exists() || f.length() < SealedBytes.MIN_SEALED_BYTES) return@synchronized null
            val opened = SealedBytes.open(DOC_CACHE_KEY_ALIAS, f.readBytes())
            if (opened == null) {
                // Either a file this phone's key no longer opens, or one written before the cache
                // was sealed. Either way it is useless now, and it goes rather than lingering.
                runCatching { f.delete() }
            } else {
                f.setLastModified(System.currentTimeMillis())
            }
            opened
        }.getOrNull()
    }

    fun saveCachedDocBytes(url: String, bytes: ByteArray) {
        if (bytes.isEmpty() || bytes.size > MAX_CACHED_DOC_BYTES) return
        synchronized(docCacheLock) {
            runCatching {
                if (!docCacheDir.exists()) docCacheDir.mkdirs()
                val sealed = SealedBytes.seal(DOC_CACHE_KEY_ALIAS, bytes) ?: return@synchronized
                val target = File(docCacheDir, docCacheKey(url))
                target.writeBytes(sealed)
                pruneDocCache()
            }
        }
    }

    /**
     * The exam sheets cache their extracted text rather than the PDF.
     *
     * The PDF is the expensive part and the part that does not fit: the discipline specific elective
     * sheet alone is 17.3 MB, over the 10 MB per-document limit, so it was never cached and was
     * downloaded again on every refresh - the one sheet most students need. Its text is a few
     * hundred kilobytes. Caching the text also skips the parse, so a second refresh reads no bytes
     * and does no PDF work at all.
     */
    fun loadCachedSheetText(key: String): String? = synchronized(docCacheLock) {
        runCatching {
            val f = File(docCacheDir, sheetTextCacheKey(key))
            if (!f.exists() || f.length() < SealedBytes.MIN_SEALED_BYTES) return@synchronized null
            val opened = SealedBytes.open(DOC_CACHE_KEY_ALIAS, f.readBytes())
            if (opened == null) {
                runCatching { f.delete() }
                null
            } else {
                f.setLastModified(System.currentTimeMillis())
                String(opened, Charsets.UTF_8)
            }
        }.getOrNull()
    }

    fun saveCachedSheetText(key: String, text: String) {
        if (text.isBlank()) return
        val raw = text.toByteArray(Charsets.UTF_8)
        // A real sheet's text is a fraction of this; the cap only stops a hostile one filling the
        // cache with the output of the reader's own limits.
        if (raw.size > MAX_CACHED_SHEET_TEXT_BYTES) return
        synchronized(docCacheLock) {
            runCatching {
                if (!docCacheDir.exists()) docCacheDir.mkdirs()
                val sealed = SealedBytes.seal(DOC_CACHE_KEY_ALIAS, raw) ?: return@synchronized
                File(docCacheDir, sheetTextCacheKey(key)).writeBytes(sealed)
                pruneDocCache()
            }
        }
    }

    /**
     * How many bytes the documents kept for offline reading take on this phone.
     *
     * The row in Settings that offers to clear them says how much it will free, so the number is
     * read from the files themselves rather than estimated. A cache that cannot be read reports
     * nothing rather than a made-up figure.
     */
    fun docCacheBytes(): Long = synchronized(docCacheLock) {
        runCatching { docCacheDir.listFiles()?.sumOf { it.length() } ?: 0L }.getOrDefault(0L)
    }

    fun clearDocCache() {
        synchronized(docCacheLock) {
            runCatching {
                docCacheDir.listFiles()?.forEach { it.delete() }
            }
        }
    }

    private fun pruneDocCache() {
        val files = docCacheDir.listFiles()?.sortedBy { it.lastModified() }?.toMutableList() ?: return
        var total = files.sumOf { it.length() }
        while (files.size > MAX_CACHED_DOCS || total > MAX_DOC_CACHE_TOTAL_BYTES) {
            val oldest = files.removeAt(0)
            total -= oldest.length()
            oldest.delete()
        }
    }

    private fun sheetTextCacheKey(key: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(key.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) } + ".txt.bin"
    }

    private fun docCacheKey(url: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) } + ".bin"
    }

    fun saveScholarships(list: List<ScholarshipInfo>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("name", s.name)
                put("criteria", s.criteria)
                put("course", s.course)
            })
        }
        prefs.edit().putString("scholarships_cache", arr.toString()).apply()
    }

    fun loadScholarships(): List<ScholarshipInfo> {
        val raw = prefs.getString("scholarships_cache", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ScholarshipInfo(o.optString("name"), o.optString("criteria"), o.optString("course"))
            }
        }.getOrElse { emptyList() }
    }

    fun saveCalendar(list: List<AcademicCalendarItem>) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(JSONObject().apply {
                put("title", c.title)
                put("url", c.url)
                put("isCurrent", c.isCurrent)
            })
        }
        prefs.edit().putString("calendar_cache", arr.toString()).apply()
    }

    fun loadCalendar(): List<AcademicCalendarItem> {
        val raw = prefs.getString("calendar_cache", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                AcademicCalendarItem(o.optString("title"), o.optString("url"), o.optBoolean("isCurrent"))
            }
        }.getOrElse { emptyList() }
    }

    fun saveEvents(list: List<CampusEventItem>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("title", e.title)
                put("dateText", e.dateText)
                put("timeText", e.timeText)
                put("venue", e.venue)
                put("summary", e.summary)
                put("url", e.url)
                put("bannerUrl", e.bannerUrl)
            })
        }
        prefs.edit().putString("events_cache", arr.toString()).apply()
    }

    fun loadEvents(): List<CampusEventItem> {
        val raw = prefs.getString("events_cache", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                CampusEventItem(
                    id = o.optString("id"),
                    title = o.optString("title"),
                    dateText = o.optString("dateText"),
                    timeText = o.optString("timeText"),
                    venue = o.optString("venue"),
                    summary = o.optString("summary"),
                    url = o.optString("url"),
                    bannerUrl = o.optString("bannerUrl")
                )
            }
        }.getOrElse { emptyList() }
    }

    fun saveHelpDesk(list: List<HelpDeskContact>) {
        val arr = JSONArray()
        list.forEach { h ->
            arr.put(JSONObject().apply {
                put("stream", h.stream)
                put("officerName", h.officerName)
                put("phone", h.phone)
                put("email", h.email)
            })
        }
        prefs.edit().putString("help_desk_cache", arr.toString()).apply()
    }

    fun loadHelpDesk(): List<HelpDeskContact> {
        val raw = prefs.getString("help_desk_cache", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                HelpDeskContact(o.optString("stream"), o.optString("officerName"), o.optString("phone"), o.optString("email"))
            }
        }.getOrElse { emptyList() }
    }

    fun loadSeenNoticeIds(): Set<String> {
        val raw = prefs.getString("seen_notice_ids", null) ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }.toSet()
        }.getOrElse { emptySet() }
    }

    fun saveSeenNoticeIds(ids: Set<String>) {
        // Keep the newest 200 entries rather than the oldest 200.
        prefs.edit().putString("seen_notice_ids", JSONArray(ids.toList().takeLast(200)).toString()).apply()
    }

    fun saveSyllabi(list: List<SyllabusItem>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("course", s.course)
                put("department", s.department)
                put("semester", s.semester)
                put("title", s.title)
                put("url", s.url)
            })
        }
        prefs.edit().putString("syllabi_cache", arr.toString()).apply()
    }

    fun loadSyllabi(): List<SyllabusItem> {
        val raw = prefs.getString("syllabi_cache", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SyllabusItem(
                    course = o.optString("course"),
                    department = o.optString("department"),
                    semester = o.optString("semester"),
                    title = o.optString("title"),
                    url = o.optString("url")
                )
            }
        }.getOrElse { emptyList() }
    }

    fun saveSocieties(list: List<CollegeSocietyItem>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("name", s.name)
                put("category", s.category)
                put("url", s.url)
            })
        }
        prefs.edit().putString("societies_cache", arr.toString()).apply()
    }

    fun loadSocieties(): List<CollegeSocietyItem> {
        val raw = prefs.getString("societies_cache", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                CollegeSocietyItem(
                    name = o.optString("name"),
                    category = o.optString("category"),
                    url = o.optString("url")
                )
            }
        }.getOrElse { emptyList() }
    }

    fun saveDepartments(list: List<DepartmentInfo>) {
        val arr = JSONArray()
        list.forEach { d ->
            arr.put(JSONObject().apply {
                put("name", d.name)
                put("url", d.url)
            })
        }
        prefs.edit().putString("departments_cache", arr.toString()).apply()
    }

    fun loadDepartments(): List<DepartmentInfo> {
        val raw = prefs.getString("departments_cache", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                DepartmentInfo(name = o.optString("name"), url = o.optString("url"))
            }
        }.getOrElse { emptyList() }
    }

    fun saveAutoTimetable(res: AutoTimetableResult) {
        val o = JSONObject().apply {
            put("sessionLabel", res.sessionLabel)
            put("courseLabel", res.courseLabel)
            put("semester", res.semester)
            put("section", res.section)
            put("availableSections", JSONArray(res.availableSections))
            put("coreSheetName", res.coreSheetName)
            put("coreWorkbookTitle", res.coreWorkbookTitle)
            put("coreWorkbookUrl", res.coreWorkbookUrl)
            put("sourceSheets", JSONArray(res.sourceSheets))
            put("warnings", JSONArray(res.warnings))
            put("problem", res.problem)
            put("fetchedAt", res.fetchedAt)
            put("sourceUpdatedAt", res.sourceUpdatedAt)
            put("sourceSha256", res.sourceSha256)
            put("unmatchedCells", res.unmatchedCells)
            put("semesterWasDerived", res.semesterWasDerived)
            put("classes", JSONArray().apply {
                res.classes.forEach { c ->
                    put(JSONObject().apply {
                        put("day", c.day)
                        put("start", c.start)
                        put("end", c.end)
                        put("periodLabel", c.periodLabel)
                        put("subject", c.subject)
                        put("rawDetails", c.rawDetails)
                        put("teacher", c.teacher)
                        put("room", c.room)
                        put("type", c.type)
                        put("isElectivePlaceholder", c.isElectivePlaceholder)
                        put("periodNumber", c.periodNumber)
                        put("sourceWorkbook", c.sourceWorkbook)
                    })
                }
            })
            put("electives", JSONArray().apply {
                res.electives.forEach { e ->
                    put(JSONObject().apply {
                        put("category", e.category)
                        put("paperCode", e.paperCode)
                        put("paperName", e.paperName)
                        put("department", e.department)
                        put("section", e.section)
                        put("teacher", e.teacher)
                        put("room", e.room)
                        put("daysSummary", e.daysSummary)
                        put("slotTimeHint", e.slotTimeHint)
                        put("sheetUrl", e.sheetUrl)
                    })
                }
            })
        }
        prefs.edit().putString("auto_timetable_cache", o.toString()).apply()
    }

    fun loadAutoTimetable(): AutoTimetableResult? {
        val raw = prefs.getString("auto_timetable_cache", null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            fun strList(key: String): List<String> {
                val arr = o.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
            }
            val clsArr = o.optJSONArray("classes") ?: JSONArray()
            val classes = (0 until clsArr.length()).map { i ->
                val c = clsArr.getJSONObject(i)
                AutoTimetableClass(
                    day = c.optInt("day", 1),
                    start = c.optString("start"),
                    end = c.optString("end"),
                    periodLabel = c.optString("periodLabel"),
                    subject = c.optString("subject"),
                    rawDetails = c.optString("rawDetails"),
                    teacher = c.optString("teacher"),
                    room = c.optString("room"),
                    type = c.optString("type", "Theory"),
                    isElectivePlaceholder = c.optBoolean("isElectivePlaceholder", false),
                    periodNumber = c.optInt("periodNumber", 0),
                    sourceWorkbook = c.optString("sourceWorkbook")
                )
            }
            val elArr = o.optJSONArray("electives") ?: JSONArray()
            val electives = (0 until elArr.length()).map { i ->
                val e = elArr.getJSONObject(i)
                AutoElectiveSchedule(
                    category = e.optString("category"),
                    paperCode = e.optString("paperCode"),
                    paperName = e.optString("paperName"),
                    department = e.optString("department"),
                    section = e.optString("section"),
                    teacher = e.optString("teacher"),
                    room = e.optString("room"),
                    daysSummary = e.optString("daysSummary"),
                    slotTimeHint = e.optString("slotTimeHint"),
                    sheetUrl = e.optString("sheetUrl")
                )
            }
            AutoTimetableResult(
                sessionLabel = o.optString("sessionLabel"),
                courseLabel = o.optString("courseLabel"),
                semester = o.optInt("semester", 1),
                section = o.optString("section"),
                availableSections = strList("availableSections"),
                coreSheetName = o.optString("coreSheetName"),
                coreWorkbookTitle = o.optString("coreWorkbookTitle"),
                coreWorkbookUrl = o.optString("coreWorkbookUrl"),
                classes = classes,
                electives = electives,
                sourceSheets = strList("sourceSheets"),
                warnings = strList("warnings"),
                problem = o.optString("problem"),
                fetchedAt = o.optLong("fetchedAt", 0L),
                sourceUpdatedAt = o.optString("sourceUpdatedAt"),
                sourceSha256 = o.optString("sourceSha256"),
                unmatchedCells = o.optInt("unmatchedCells", 0),
                semesterWasDerived = o.optBoolean("semesterWasDerived", false)
            )
        }.getOrNull()
    }

    companion object {
        private const val DOC_CACHE_KEY_ALIAS = "arsd_doc_cache_v1"

        /** The two ends of the app's own text-size setting. */
        const val MIN_TEXT_SCALE = 0.85f
        const val MAX_TEXT_SCALE = 1.5f
        private const val MAX_CACHED_DOCS = 25
        private const val MAX_CACHED_DOC_BYTES = 10_000_000
        private const val MAX_DOC_CACHE_TOTAL_BYTES = 40_000_000L
        // The reader's own text cap, in bytes, so a cached sheet can never be larger than what the
        // reader was willing to produce.
        private const val MAX_CACHED_SHEET_TEXT_BYTES = 8_000_000
    }

    /** Clears active credentials/cookies when a portal session expires while preserving cached academic snapshot & timetable. */
    fun clearAuthOnly() {
        prefs.edit()
            .remove("password")
            .remove("cookies")
            .commit()
    }

    /** Wipes every piece of student-specific data on logout. */
    fun clearAccountData() {
        val edit = prefs.edit()
            .remove("roll")
            .remove("studentName")
            .remove("password")
            .remove("cookies")
            .remove("snapshot")
            .remove("exams")
            .remove("timetable")
            .remove("auto_timetable_cache")
            .remove("pyqCache")
            .remove("pyqCacheAt")
            .remove("teacherDirectory")
            .remove("teacherDirectoryAt")
            .remove("lastShortageSignature")
            .remove("lastExamReminderSignature")
            .remove("lastWeeklyDigestAt")
            .remove("biometricLock")
        if (!rememberIdentity) {
            edit.remove("lastRoll").remove("lastName")
        }
        edit.commit()
        clearExportsCache()
        // The cached documents are the student's own paperwork, so signing out takes them too.
        clearDocCache()
    }
}

/** Pure JSON serializer/deserializer for Snapshot, separated for unit testing. */
object SnapshotJson {

    fun encode(s: Snapshot): String {
        val o = JSONObject()
        o.put("fetchedAt", s.fetchedAt)
        o.put("partialWarnings", JSONArray(s.partialWarnings))
        o.put("profile", JSONObject().apply {
            put("collegeRoll", s.profile.collegeRoll)
            put("examRoll", s.profile.examRoll)
            put("enrolment", s.profile.enrolment)
            put("name", s.profile.name)
            put("fathersName", s.profile.fathersName)
            put("courseCode", s.profile.courseCode)
            put("courseName", s.profile.courseName)
            put("part", s.profile.part)
            put("semester", s.profile.semester)
            put("category", s.profile.category)
            put("mobile", s.profile.mobile)
            put("email", s.profile.email)
            put("address", s.profile.address)
            put("dateOfBirth", s.profile.dateOfBirth)
            put("gender", s.profile.gender)
            put("admissionCategory", s.profile.admissionCategory)
            put("homeState", s.profile.homeState)
            put("nameHindi", s.profile.nameHindi)
            put("fatherNameHindi", s.profile.fatherNameHindi)
            put("motherName", s.profile.motherName)
            put("motherNameHindi", s.profile.motherNameHindi)
            put("studentMobile", s.profile.studentMobile)
            put("studentEmailPersonal", s.profile.studentEmailPersonal)
            put("fatherMobile", s.profile.fatherMobile)
            put("fatherEmail", s.profile.fatherEmail)
            put("correspondenceAddress", s.profile.correspondenceAddress)
            put("examType", s.profile.examType)
            put("collegeEmail", s.profile.collegeEmail)
        })
        o.put("attendance", JSONArray().apply {
            s.attendance.forEach { p ->
                put(JSONObject().apply {
                    put("paperCode", p.paperCode)
                    put("paperName", p.paperName)
                    put("paperType", p.paperType)
                    put("held", p.held)
                    put("attended", p.attended)
                    put("finalHeld", p.finalHeld)
                    put("finalAttended", p.finalAttended)
                    put("faculty", p.faculty)
                    // Kept with the record: without it a record read back from this cache would
                    // quietly claim the page had printed a total it could not read.
                    put("totalIsUnreadable", p.totalIsUnreadable)
                    put("months", JSONArray().apply {
                        p.months.forEach { m ->
                            put(JSONObject().apply {
                                put("paperCode", m.paperCode)
                                put("paperName", m.paperName)
                                put("paperType", m.paperType)
                                put("month", m.month)
                                put("held", m.held)
                                put("attended", m.attended)
                                put("finalHeld", m.finalHeld)
                                put("finalAttended", m.finalAttended)
                                put("faculty", m.faculty)
                                put("medical", m.medical)
                                put("eca", m.eca)
                                put("sports", m.sports)
                                put("ncc", m.ncc)
                                put("nss", m.nss)
                                put("printedTotal", m.printedTotal)
                            })
                        }
                    })
                })
            }
        })
        o.put("marks", encodeMarksArray(s.marks))
        o.put("classTest", encodeMarksArray(s.classTest))
        o.put("tentative", JSONArray().apply {
            s.tentative.forEach { t ->
                put(JSONObject().apply {
                    put("paperCode", t.paperCode)
                    put("paperName", t.paperName)
                    put("paperType", t.paperType)
                    put("preference", t.preference)
                    put("combination", t.combination)
                    put("part", t.part)
                    put("semester", t.semester)
                })
            }
        })
        o.put("mentor", JSONObject().apply {
            put("name", s.mentor.name)
            put("department", s.mentor.department)
            put("email", s.mentor.email)
        })
        o.put("papers", JSONArray().apply {
            s.papers.forEach { p ->
                put(JSONObject().apply {
                    put("paperCode", p.paperCode)
                    put("paperName", p.paperName)
                    put("paperType", p.paperType)
                    put("maxTheory", p.maxTheory)
                    put("maxIa", p.maxIa)
                    put("faculty", p.faculty)
                    put("facultyCode", p.facultyCode)
                    put("section", p.section)
                })
            }
        })
        // The one fact he asked not to lose across a restart.
        o.put("iaConfirmStatus", s.iaConfirmStatus)
        o.put("iaConfirmDate", s.iaConfirmDate)
        o.put("portalLinks", JSONArray().apply {
            s.portalLinks.forEach { l ->
                put(JSONObject().apply {
                    put("title", l.title)
                    put("path", l.path)
                })
            }
        })
        return o.toString()
    }

    private fun encodeMarksArray(list: List<MarksRow>): JSONArray = JSONArray().apply {
        list.forEach { m ->
            put(JSONObject().apply {
                put("paperCode", m.paperCode)
                put("paperName", m.paperName)
                put("maxIa", m.maxIa)
                put("ia", m.ia)
                put("maxTu", m.maxTu)
                put("tu", m.tu)
                put("classTest", m.classTest)
                put("maxClassTest", m.maxClassTest)
                put("assignment", m.assignment)
                put("maxAssignment", m.maxAssignment)
            })
        }
    }

    fun decode(text: String): Snapshot {
        val o = JSONObject(text)
        val pr = o.optJSONObject("profile") ?: JSONObject()
        val profile = Profile(
            collegeRoll = pr.optString("collegeRoll"),
            examRoll = pr.optString("examRoll"),
            enrolment = pr.optString("enrolment"),
            name = pr.optString("name"),
            fathersName = pr.optString("fathersName"),
            courseCode = pr.optString("courseCode"),
            courseName = pr.optString("courseName"),
            part = pr.optString("part"),
            semester = pr.optString("semester"),
            category = pr.optString("category"),
            mobile = pr.optString("mobile"),
            email = pr.optString("email"),
            address = pr.optString("address"),
            dateOfBirth = pr.optString("dateOfBirth"),
            collegeEmail = pr.optString("collegeEmail"),
            gender = pr.optString("gender"),
            admissionCategory = pr.optString("admissionCategory"),
            homeState = pr.optString("homeState"),
            nameHindi = pr.optString("nameHindi"),
            fatherNameHindi = pr.optString("fatherNameHindi"),
            motherName = pr.optString("motherName"),
            motherNameHindi = pr.optString("motherNameHindi"),
            studentMobile = pr.optString("studentMobile"),
            studentEmailPersonal = pr.optString("studentEmailPersonal"),
            fatherMobile = pr.optString("fatherMobile"),
            fatherEmail = pr.optString("fatherEmail"),
            correspondenceAddress = pr.optString("correspondenceAddress"),
            examType = pr.optString("examType")
        )
        val att = ArrayList<PaperAttendance>()
        o.optJSONArray("attendance")?.let { arr ->
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                val months = ArrayList<AttendanceRow>()
                p.optJSONArray("months")?.let { m ->
                    for (j in 0 until m.length()) {
                        val r = m.optJSONObject(j) ?: continue
                        months.add(
                            AttendanceRow(
                                paperCode = r.optString("paperCode"),
                                paperName = r.optString("paperName"),
                                paperType = r.optString("paperType"),
                                month = r.optString("month"),
                                held = r.optInt("held"),
                                attended = r.optInt("attended"),
                                finalHeld = r.optInt("finalHeld", r.optInt("held")),
                                finalAttended = r.optInt("finalAttended", r.optInt("attended")),
                                faculty = r.optString("faculty"),
                                medical = r.optInt("medical"),
                                eca = r.optInt("eca"),
                                sports = r.optInt("sports"),
                                ncc = r.optInt("ncc"),
                                nss = r.optInt("nss"),
                                printedTotal = r.optBoolean("printedTotal", false)
                            )
                        )
                    }
                }
                val held = p.optInt("held")
                val attended = p.optInt("attended")
                att.add(
                    PaperAttendance(
                        paperCode = p.optString("paperCode"),
                        paperName = p.optString("paperName"),
                        paperType = p.optString("paperType"),
                        held = held,
                        attended = attended,
                        finalHeld = p.optInt("finalHeld", held),
                        finalAttended = p.optInt("finalAttended", attended),
                        faculty = p.optString("faculty"),
                        months = months,
                        totalIsUnreadable = p.optBoolean("totalIsUnreadable", false)
                    )
                )
            }
        }
        val marks = decodeMarksArray(o.optJSONArray("marks"))
        val ct = decodeMarksArray(o.optJSONArray("classTest"))
        val papers = ArrayList<PaperDetail>()
        o.optJSONArray("papers")?.let { arr ->
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                papers.add(
                    PaperDetail(
                        paperCode = p.optString("paperCode"),
                        paperName = p.optString("paperName"),
                        paperType = p.optString("paperType"),
                        maxTheory = p.optString("maxTheory"),
                        maxIa = p.optString("maxIa"),
                        faculty = p.optString("faculty"),
                        facultyCode = p.optString("facultyCode"),
                        section = p.optString("section")
                    )
                )
            }
        }
        val mn = o.optJSONObject("mentor") ?: JSONObject()
        val mentor = Mentor(
            name = mn.optString("name"),
            department = mn.optString("department"),
            email = mn.optString("email")
        )
        val tent = ArrayList<TentativeChoice>()
        o.optJSONArray("tentative")?.let { arr ->
            for (i in 0 until arr.length()) {
                val t = arr.optJSONObject(i) ?: continue
                tent.add(
                    TentativeChoice(
                        paperCode = t.optString("paperCode"),
                        paperName = t.optString("paperName"),
                        paperType = t.optString("paperType"),
                        preference = t.optString("preference"),
                        combination = t.optString("combination"),
                        part = t.optString("part"),
                        semester = t.optString("semester")
                    )
                )
            }
        }
        val warnings = ArrayList<String>()
        o.optJSONArray("partialWarnings")?.let { arr ->
            for (i in 0 until arr.length()) warnings.add(arr.getString(i))
        }
        val portalLinks = ArrayList<PortalLink>()
        o.optJSONArray("portalLinks")?.let { arr ->
            for (i in 0 until arr.length()) {
                val l = arr.optJSONObject(i) ?: continue
                portalLinks.add(PortalLink(l.optString("title"), l.optString("path")))
            }
        }
        return Snapshot(
            profile = profile,
            attendance = att,
            marks = marks,
            papers = papers,
            fetchedAt = o.optLong("fetchedAt"),
            mentor = mentor,
            tentative = tent,
            classTest = ct,
            partialWarnings = warnings,
            portalLinks = portalLinks,
            iaConfirmStatus = o.optString("iaConfirmStatus"),
            iaConfirmDate = o.optString("iaConfirmDate")
        )
    }

    private fun decodeMarksArray(arr: JSONArray?): List<MarksRow> {
        if (arr == null) return emptyList()
        val out = ArrayList<MarksRow>(arr.length())
        for (i in 0 until arr.length()) {
            val m = arr.optJSONObject(i) ?: continue
            out.add(
                MarksRow(
                    paperCode = m.optString("paperCode"),
                    paperName = m.optString("paperName"),
                    maxIa = m.optString("maxIa"),
                    ia = m.optString("ia"),
                    maxTu = m.optString("maxTu"),
                    tu = m.optString("tu"),
                    classTest = m.optString("classTest"),
                    maxClassTest = m.optString("maxClassTest"),
                    assignment = m.optString("assignment"),
                    maxAssignment = m.optString("maxAssignment")
                )
            )
        }
        return out
    }
}
