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
    private val docCacheLock get() = sharedDocCacheLock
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

    /** The SGPA and CGPA the portal last gave, so the results screen reads offline too. */
    fun saveResults(entry: ResultEntry) {
        prefs.edit().putString("results_json", ResultEntryCodec.encode(entry)).apply()
    }

    fun loadResults(): ResultEntry? = ResultEntryCodec.decode(prefs.getString("results_json", "").orEmpty())

    fun clearResults() {
        prefs.edit().remove("results_json").apply()
    }

    /** The change list of the version installed through the app, so Settings can show it. */
    var notesForVersion: String
        get() = prefs.getString("notesForVersion", "") ?: ""
        set(v) = prefs.edit().putString("notesForVersion", v).apply()

    var notesForVersionText: String
        get() = prefs.getString("notesForVersionText", "") ?: ""
        set(v) = prefs.edit().putString("notesForVersionText", v).apply()

    var dismissedUpdateTag: String
        get() = prefs.getString("dismissedUpdateTag", "") ?: ""
        set(v) = prefs.edit().putString("dismissedUpdateTag", v).apply()

    /** The one release the student asked not to be shown again. A newer release still appears. */
    var skippedUpdateTag: String
        get() = prefs.getString("skippedUpdateTag", "") ?: ""
        set(v) = prefs.edit().putString("skippedUpdateTag", v).apply()

    var lastNotifiedUpdateTag: String
        get() = prefs.getString("lastNotifiedUpdateTag", "") ?: ""
        set(v) = prefs.edit().putString("lastNotifiedUpdateTag", v).apply()

    /** Persisted pending update metadata so granting Unknown App Sources survives process restart. */
    var pendingUpdateJson: String
        get() = prefs.getString("pendingUpdateJson", "") ?: ""
        set(v) = prefs.edit().putString("pendingUpdateJson", v).apply()

    /**
     * The last answer GitHub gave about the newest release, kept so the next check can ask "has
     * this changed?" instead of spending one of a shared network's requests on an answer it
     * already has.
     */
    var updateReleaseEtag: String
        get() = prefs.getString("updateReleaseEtag", "") ?: ""
        set(v) = prefs.edit().putString("updateReleaseEtag", v).apply()

    var updateReleaseJson: String
        get() = prefs.getString("updateReleaseJson", "") ?: ""
        set(v) = prefs.edit().putString("updateReleaseJson", v).apply()

    /** When the background check may ask again. Spread out, so a campus does not ask together. */
    var nextUpdateCheckAt: Long
        get() = prefs.getLong("nextUpdateCheckAt", 0L)
        set(v) = prefs.edit().putLong("nextUpdateCheckAt", v).apply()

    /**
     * The last release the app was told about. Kept so opening the app shows the update bar at
     * once instead of waiting for a network answer, and so the check can be paced rather than run
     * on every return to the app.
     */
    var updateKnownJson: String
        get() = prefs.getString("updateKnownJson", "") ?: ""
        set(v) = prefs.edit().putString("updateKnownJson", v).apply()

    /** The release a download is part-way through, so a closed app can carry on from it. */
    var updateDownloadJson: String
        get() = prefs.getString("updateDownloadJson", "") ?: ""
        set(v) = prefs.edit().putString("updateDownloadJson", v).apply()

    /** The tag the app last handed to Android, so the same release is never offered twice. */
    var updateInstalledTag: String
        get() = prefs.getString("updateInstalledTag", "") ?: ""
        set(v) = prefs.edit().putString("updateInstalledTag", v).apply()

    /** On by default: after an update the app should come back without being looked for. */
    var updateOpenItself: Boolean
        get() = prefs.getBoolean("updateOpenItself", true)
        set(v) = prefs.edit().putBoolean("updateOpenItself", v).apply()

    /** True once the student has been told, once, why Android needs a permission for that. */
    /** Updates wait for Wi-Fi instead of using mobile data. Off unless the student turns it on. */
    var updateWifiOnly: Boolean
        get() = prefs.getBoolean("updateWifiOnly", false)
        set(v) = prefs.edit().putBoolean("updateWifiOnly", v).apply()

    /** The version whose "what's new" was already shown, so it is shown once and not again. */
    var lastWhatsNewVersion: String
        get() = prefs.getString("lastWhatsNewVersion", "") ?: ""
        set(v) = prefs.edit().putString("lastWhatsNewVersion", v).apply()

    var updateOpenItselfAsked: Boolean
        get() = prefs.getBoolean("updateOpenItselfAsked", false)
        set(v) = prefs.edit().putBoolean("updateOpenItselfAsked", v).apply()

    // ---- Permissions ----

    /** The student's last answer for one permission: allowed, declined, or blank for never asked. */
    fun permissionAnswer(id: String): String = prefs.getString("perm_${id}_answer", "") ?: ""

    fun permissionAnsweredAt(id: String): Long = prefs.getLong("perm_${id}_at", 0L)

    fun setPermissionAnswer(id: String, allowed: Boolean, atMillis: Long = System.currentTimeMillis()) {
        prefs.edit()
            .putString("perm_${id}_answer", if (allowed) "allowed" else "declined")
            .putLong("perm_${id}_at", atMillis)
            .apply()
    }

    /** How many times Android's own dialog has been shown for one permission. Two is the limit. */
    fun permissionAskCount(id: String): Int = prefs.getInt("perm_${id}_asks", 0)

    fun setPermissionAskCount(id: String, count: Int) {
        prefs.edit().putInt("perm_${id}_asks", count.coerceAtLeast(0)).apply()
    }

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

    /**
     * The look the student picked. Stored by its written id rather than the enum name, so a theme
     * can be renamed later without quietly sending anyone back to the default.
     */
    var themeFamily: ThemeFamily
        get() = ThemeFamily.fromId(prefs.getString("themeFamily", null))
        set(v) = prefs.edit().putString("themeFamily", v.id).apply()

    /** Light by day and dark by night, on Indian time. Off unless the student turns it on. */
    var autoTheme: Boolean
        get() = prefs.getBoolean("autoTheme", false)
        set(v) = prefs.edit().putBoolean("autoTheme", v).apply()

    var highContrast: Boolean
        get() = prefs.getBoolean("highContrast", false)
        set(v) = prefs.edit().putBoolean("highContrast", v).apply()

    var biometricLock: Boolean
        get() = prefs.getBoolean("biometricLock", false)
        set(v) = prefs.edit().putBoolean("biometricLock", v).apply()

    var shortageAlerts: Boolean
        get() = prefs.getBoolean("shortageAlerts", true)
        set(v) = prefs.edit().putBoolean("shortageAlerts", v).apply()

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
                val n = arr.optJSONObject(i) ?: continue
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
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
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
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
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
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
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
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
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
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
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
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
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
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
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
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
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
            val classes = (0 until clsArr.length()).mapNotNull { i ->
                val c = clsArr.optJSONObject(i) ?: return@mapNotNull null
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
                    isElectivePlaceholder = c.optBoolean("isElectivePlaceholder", false)
                )
            }
            val elArr = o.optJSONArray("electives") ?: JSONArray()
            val electives = (0 until elArr.length()).mapNotNull { i ->
                val e = elArr.optJSONObject(i) ?: return@mapNotNull null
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
                sourceSha256 = o.optString("sourceSha256")
            )
        }.getOrNull()
    }

    companion object {
        private const val DOC_CACHE_KEY_ALIAS = "arsd_doc_cache_v1"
        private const val MAX_CACHED_DOCS = 25
        private const val MAX_CACHED_DOC_BYTES = 10_000_000
        private const val MAX_DOC_CACHE_TOTAL_BYTES = 40_000_000L
        private val sharedDocCacheLock = Any()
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
            .remove("results_json")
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
                                put("totalAttendedWithBenefit", m.totalAttendedWithBenefit)
                            })
                        }
                    })
                })
            }
        })
        o.put("attendanceTypes", JSONArray().apply {
            s.attendanceTypes.forEach { f ->
                put(JSONObject().apply {
                    put("paperType", f.paperType)
                    put("label", f.label)
                    put("collegePercent", f.collegePercent ?: JSONObject.NULL)
                    put("hasRows", f.hasRows)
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
                    put("maxPractical", p.maxPractical)
                    put("faculty", p.faculty)
                    put("facultyCode", p.facultyCode)
                    put("section", p.section)
                    put("paperSection", p.paperSection)
                    put("discipline", p.discipline)
                    put("teachers", JSONArray().apply {
                        p.teachers.forEach { t ->
                            put(JSONObject().apply {
                                put("name", t.name)
                                put("section", t.section)
                                put("code", t.code)
                            })
                        }
                    })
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
                                totalAttendedWithBenefit = r.optInt("totalAttendedWithBenefit")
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
                        months = months
                    )
                )
            }
        }
        val attendanceTypes = ArrayList<AttendanceTypeFigure>()
        o.optJSONArray("attendanceTypes")?.let { arr ->
            for (i in 0 until arr.length()) {
                val f = arr.optJSONObject(i) ?: continue
                val label = f.optString("label")
                if (label.isBlank()) continue
                val raw = if (f.isNull("collegePercent")) null else f.optDouble("collegePercent", -1.0)
                val percent = raw?.takeIf { !it.isNaN() && it >= 0.0 && it <= 100.0 }
                attendanceTypes.add(
                    AttendanceTypeFigure(
                        paperType = f.optString("paperType"),
                        label = label,
                        collegePercent = percent,
                        hasRows = f.optBoolean("hasRows", percent != null)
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
                val teachersList = ArrayList<PaperTeacher>()
                p.optJSONArray("teachers")?.let { tArr ->
                    for (j in 0 until tArr.length()) {
                        val tObj = tArr.optJSONObject(j) ?: continue
                        val name = tObj.optString("name")
                        if (name.isNotBlank()) {
                            teachersList.add(
                                PaperTeacher(
                                    name = name,
                                    section = tObj.optString("section"),
                                    code = tObj.optString("code")
                                )
                            )
                        }
                    }
                }
                papers.add(
                    PaperDetail(
                        paperCode = p.optString("paperCode"),
                        paperName = p.optString("paperName"),
                        paperType = p.optString("paperType"),
                        maxTheory = p.optString("maxTheory"),
                        maxIa = p.optString("maxIa"),
                        maxPractical = p.optString("maxPractical"),
                        faculty = p.optString("faculty"),
                        facultyCode = p.optString("facultyCode"),
                        section = p.optString("section"),
                        paperSection = p.optString("paperSection"),
                        discipline = p.optString("discipline"),
                        teachers = teachersList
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
            for (i in 0 until arr.length()) {
                arr.optString(i).takeIf { it.isNotBlank() }?.let { warnings.add(it) }
            }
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
            iaConfirmDate = o.optString("iaConfirmDate"),
            attendanceTypes = attendanceTypes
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
