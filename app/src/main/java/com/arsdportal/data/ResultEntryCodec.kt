package com.arsdportal.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Keeps the last SGPA and CGPA the portal gave, so the results screen still reads offline.
 *
 * Only what the screen shows is stored: the figures, the part they belong to, and the session
 * they came from. A field the portal left blank stays blank in the cache too, so a semester with
 * no published result can never come back from storage looking like a zero.
 */
object ResultEntryCodec {

    fun encode(entry: ResultEntry): String = JSONObject().apply {
        put("examSession", entry.examSession)
        put("courseCode", entry.courseCode)
        put("courseName", entry.courseName)
        put("collegeRoll", entry.collegeRoll)
        put("universityRoll", entry.universityRoll)
        put("part", entry.part)
        put("semester", entry.semester)
        put("maxSgpa", entry.maxSgpa)
        put("obtainedSgpa", entry.obtainedSgpa)
        put("maxCgpa", entry.maxCgpa)
        put("obtainedCgpa", entry.obtainedCgpa)
        put("recognised", entry.recognised)
        put("fetchedAt", entry.fetchedAt)
        put("partOptions", JSONArray().apply { entry.partOptions.forEach { put(it) } })
        put("semesters", JSONArray().apply {
            entry.semesters.forEach { row ->
                put(JSONObject().apply {
                    put("semester", row.semester)
                    put("maxSgpa", row.maxSgpa)
                    put("obtainedSgpa", row.obtainedSgpa)
                    put("maxCgpa", row.maxCgpa)
                    put("obtainedCgpa", row.obtainedCgpa)
                })
            }
        })
    }.toString()

    fun decode(raw: String): ResultEntry? {
        if (raw.isBlank()) return null
        return runCatching {
            val o = JSONObject(raw)
            val semesters = ArrayList<ResultSemester>()
            o.optJSONArray("semesters")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val row = arr.optJSONObject(i) ?: continue
                    semesters.add(
                        ResultSemester(
                            semester = row.optString("semester"),
                            maxSgpa = row.optString("maxSgpa"),
                            obtainedSgpa = row.optString("obtainedSgpa"),
                            maxCgpa = row.optString("maxCgpa"),
                            obtainedCgpa = row.optString("obtainedCgpa")
                        )
                    )
                }
            }
            val partOptions = ArrayList<String>()
            o.optJSONArray("partOptions")?.let { arr ->
                for (i in 0 until arr.length()) partOptions.add(arr.optString(i))
            }
            ResultEntry(
                examSession = o.optString("examSession"),
                courseCode = o.optString("courseCode"),
                courseName = o.optString("courseName"),
                collegeRoll = o.optString("collegeRoll"),
                universityRoll = o.optString("universityRoll"),
                part = o.optString("part"),
                semester = o.optString("semester"),
                maxSgpa = o.optString("maxSgpa"),
                obtainedSgpa = o.optString("obtainedSgpa"),
                maxCgpa = o.optString("maxCgpa"),
                obtainedCgpa = o.optString("obtainedCgpa"),
                partOptions = partOptions,
                semesters = semesters,
                recognised = o.optBoolean("recognised", true),
                fetchedAt = o.optLong("fetchedAt")
            )
        }.getOrNull()
    }
}
