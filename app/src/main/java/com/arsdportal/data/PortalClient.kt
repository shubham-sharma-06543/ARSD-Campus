package com.arsdportal.data

import com.arsdportal.core.LoginFailedException
import com.arsdportal.core.NetworkClient
import com.arsdportal.core.PortalUnavailableException
import com.arsdportal.core.SessionExpiredException
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.net.URL
import java.util.Locale

/**
 * Communicates with the official ARSD ASP.NET WebForms student portal over HTTPS.
 */
class PortalClient(private val http: NetworkClient = NetworkClient()) {

    fun clearSession() = http.clearCookies()

    fun beginOperation() = http.beginOperation()

    /** Stops the blocking login request at its next check point. */
    fun cancelLogin() = http.cancelOperation()

    fun hasSession(): Boolean = http.hasSessionCookie()

    fun exportCookies(): String = http.serializeCookies()

    fun restoreCookies(raw: String) = http.restoreCookies(raw)

    fun login(roll: String, name: String, password: String) {
        // A fresh login clears any cancel left over from the previous attempt.
        http.beginOperation()
        http.clearCookies()
        val page = http.get(LOGIN_URL)
        val doc = Jsoup.parse(page.body, page.finalUrl)
        val form = doc.selectFirst("form")
            ?: throw PortalUnavailableException("The college portal login page did not load correctly.")

        val action = resolve(form.attr("action").ifBlank { LOGIN_URL }, page.finalUrl)
        val fields = collectFields(form)
        val rollField = doc.selectFirst("#txtrollno")?.attr("name")?.takeIf { it.isNotBlank() } ?: "txtrollno"
        val nameField = doc.selectFirst("#txtname")?.attr("name")?.takeIf { it.isNotBlank() } ?: "txtname"
        val passField = doc.selectFirst("#txtpassword")?.attr("name")?.takeIf { it.isNotBlank() } ?: "txtpassword"
        val btnEl = doc.selectFirst("#btnsearch")
        val button = btnEl?.attr("name")?.takeIf { it.isNotBlank() } ?: "btnsearch"
        val buttonVal = btnEl?.attr("value")?.takeIf { it.isNotBlank() } ?: "Submit & Login"

        val params = fields
            .filterNot { it.first == rollField || it.first == nameField || it.first == passField }
            .toMutableList()
        params.add(rollField to roll.trim())
        params.add(nameField to name.trim().uppercase(Locale.US))
        params.add(passField to password)
        params.add(button to buttonVal)

        val result = try {
            http.postForm(action, params, page.finalUrl)
        } catch (e: PortalUnavailableException) {
            if (e.finalUrl.contains("Generate_Std_Password", ignoreCase = true)) {
                throw LoginFailedException(
                    "The college did not accept your roll number, name or password. Check them, or create or reset your password."
                )
            }
            throw e
        }
        val html = result.body
        if (!loginSucceeded(result.finalUrl, html)) {
            throw LoginFailedException(loginFailureReason(result.finalUrl, html))
        }
    }

    /**
     * Whether the page that came back is the signed-in portal. Read on its own so the rule can be
     * tested against the portal's own answers without a network.
     */
    internal fun loginSucceeded(finalUrl: String, html: String): Boolean {
        val url = finalUrl.lowercase(Locale.US)
        return html.contains("StudentHeader1_btnlogout", ignoreCase = true) ||
            url.contains("home.aspx") ||
            url.contains("update_mandatory_basic_details.aspx")
    }

    /** What to tell a student when the login did not go through, in the plainest terms the page allows. */
    internal fun loginFailureReason(finalUrl: String, html: String): String {
        val url = finalUrl.lowercase(Locale.US)
        return when {
            url.contains("generate_std_password") ->
                "The college did not accept that roll number, name and password. Check them, or generate your password on the portal and try again."
            html.contains("invalid", ignoreCase = true) || html.contains("incorrect", ignoreCase = true) ->
                "The college did not accept that roll number, name and password. Check them, then try again."
            html.contains("txtpassword", ignoreCase = true) ->
                "The college did not accept that roll number, name and password. Check them, then try again."
            else ->
                "The college did not accept that sign-in. Check your details, then try again."
        }
    }

    fun studentGet(path: String): Document {
        val target = studentAddress(path)
        val res = http.get(target, URL_STUDENT + "Home.aspx", hostGuard = ExamHosts::allows)
        if (isLoginPage(res.body, res.finalUrl)) throw SessionExpiredException()
        return Jsoup.parse(res.body, res.finalUrl)
    }

    fun studentPost(
        path: String,
        values: Map<String, String>,
        buttonName: String,
        buttonValue: String,
        initialDoc: Document? = null
    ): Document {
        val url = studentAddress(path)
        val doc = initialDoc ?: studentGet(path)
        val form = doc.selectFirst("form")
        val action = if (form != null && form.attr("action").isNotBlank()) {
            resolve(form.attr("action"), url)
        } else url
        // The action is the page's own word for where to post, and an absolute address there used
        // to be posted to as written. The date sheet path already refuses an address off the
        // college's hosts before it reads; this is the same rule, applied before the post.
        if (!ExamHosts.allows(action)) {
            throw PortalUnavailableException(
                "The page tried to send your details to another site, so it was stopped."
            )
        }

        val params = collectFields(form ?: doc).toMutableList()
        values.forEach { (k, v) ->
            params.removeAll { it.first == k }
            params.add(k to v)
        }
        params.add(buttonName to buttonValue)

        val res = http.postForm(action, params, url, hostGuard = ExamHosts::allows)
        if (isLoginPage(res.body, res.finalUrl)) throw SessionExpiredException()
        return Jsoup.parse(res.body, res.finalUrl)
    }

    fun signOutBestEffort() {
        runCatching {
            val home = studentGet("Home.aspx")
            val logoutTarget = home.selectFirst("#StudentHeader1_btnlogout")
            if (logoutTarget != null) {
                studentPost("Home.aspx", mapOf("__EVENTTARGET" to "StudentHeader1\$btnlogout"), "StudentHeader1\$btnlogout", "Logout", home)
            }
        }
        http.clearCookies()
    }

    internal fun isLoginPage(html: String, finalUrl: String): Boolean {
        val lowerUrl = finalUrl.lowercase(Locale.US)
        if (lowerUrl.contains("login.aspx")) return true
        return html.contains("txtpassword", ignoreCase = true) &&
            !html.contains("StudentHeader1_btnlogout", ignoreCase = true)
    }

    private fun collectFields(scope: org.jsoup.nodes.Element): List<Pair<String, String>> {
        val out = ArrayList<Pair<String, String>>()
        scope.select("input").forEach { el ->
            val name = el.attr("name").trim()
            if (name.isBlank()) return@forEach
            val type = el.attr("type").lowercase(Locale.US)
            when {
                type == "submit" || type == "button" || type == "image" -> {}
                type == "checkbox" || type == "radio" ->
                    if (el.hasAttr("checked")) out.add(name to el.attr("value"))
                else -> out.add(name to el.attr("value"))
            }
        }
        scope.select("textarea").forEach { ta ->
            val name = ta.attr("name").trim()
            if (name.isNotBlank()) out.add(name to ta.text())
        }
        scope.select("select").forEach { sel ->
            val name = sel.attr("name").trim()
            if (name.isBlank()) return@forEach
            val chosen = sel.selectFirst("option[selected]") ?: sel.selectFirst("option")
            if (chosen != null) {
                val value = if (chosen.hasAttr("value")) chosen.attr("value") else chosen.text()
                out.add(name to value)
            }
        }
        return out
    }

    /**
     * The address of a student page, resolved against the portal rather than glued onto it.
     *
     * A caller-supplied path used to be concatenated, so what the address meant depended on how
     * the path was written, and a path that is an absolute URL was resolved by [URL] onto whatever
     * host it named. Every address this client asks for goes through here, and an address off the
     * college's hosts is refused before the request is built.
     */
    private fun studentAddress(path: String): String {
        val resolved = runCatching { URL(URL(URL_STUDENT), path).toString() }.getOrNull()
            ?: throw PortalUnavailableException("The app could not open that page.")
        if (!ExamHosts.allows(resolved)) {
            throw PortalUnavailableException(
                "The app stopped a request to a site it does not read from. Try again, and if it keeps happening, sign in again."
            )
        }
        return resolved
    }

    private fun resolve(action: String, base: String): String {
        if (action.isBlank()) return base
        return runCatching { URL(URL(base), action).toString() }.getOrDefault(base)
    }

    companion object {
        const val BASE_URL = "https://arsdcollege.in/Internet/"
        const val LOGIN_URL = "https://arsdcollege.in/Internet/Student/Login.aspx"
        const val GENERATE_PASSWORD_URL = "https://www.arsdcollege.in/Internet/Student/Login_Password_Generator.aspx"
        const val URL_STUDENT = "https://arsdcollege.in/Internet/Student/"
    }
}
