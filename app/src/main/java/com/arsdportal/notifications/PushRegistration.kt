package com.arsdportal.notifications

import android.content.Context
import com.arsdportal.data.SecureStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Tells the college's push endpoint where this phone is, so a post can reach it.
 *
 * It sends one thing, a delivery token, and nothing else: no name, no roll number, no record, and
 * no report back about what was read. A failure is quiet and retried later, because a phone that
 * cannot register still shows every post in the app.
 */
object PushRegistration {
    const val ENDPOINT = "https://divyaability.org/arsd/push/register.php"

    /** How long a registration is trusted before it is repeated. A token can go stale silently. */
    private const val FRESH_MILLIS = 24 * 60 * 60 * 1000L

    /** A phone that cannot reach the endpoint waits this long before trying again. */
    private const val RETRY_MILLIS = 6 * 60 * 60 * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Whether this run should try. Kept as a plain function so the rule is tested without a
     * network: no token means nothing to send, a recent success means it is still fresh, and a
     * recent failure means it is too soon to try again.
     */
    fun shouldAttempt(
        token: String,
        lastRegisteredAt: Long,
        lastAttemptAt: Long,
        now: Long,
        force: Boolean = false,
        registeredToken: String = token
    ): Boolean {
        if (token.isBlank()) return false
        if (force) return true
        // The endpoint has never seen this exact token, so it is told at once: a launch must not
        // wait a day because a different token was accepted yesterday.
        if (registeredToken != token) return true
        if (lastRegisteredAt > 0L && now - lastRegisteredAt < FRESH_MILLIS) return false
        if (lastAttemptAt > 0L && now - lastAttemptAt < RETRY_MILLIS) return false
        return true
    }

    /**
     * Asks Firebase for this phone's token and then tells the endpoint.
     *
     * This is the step that was missing: the token was only stored when Firebase chose to call
     * onNewToken, and nothing asked for the token, so nothing was stored and the endpoint was
     * never told. Asking here makes the first launch do the work.
     */
    /** Whether the phone has already allowed this app to post notifications. */
    fun notificationsGranted(context: Context): Boolean =
        android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU ||
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED

    fun start(context: Context, store: SecureStore) {
        // The phone's own permission is the consent. Without it, nothing is asked of Firebase and
        // nothing is sent anywhere.
        if (!notificationsGranted(context)) return
        val app = context.applicationContext
        runCatching {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().token
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        val token = task.result.orEmpty()
                        if (token.isNotBlank()) {
                            store.pushToken = token
                            store.pushLastError = ""
                            maybeRegister(app, store, force = store.pushRegisteredToken != token)
                        } else {
                            store.pushLastError = "Firebase gave no token"
                        }
                    } else {
                        store.pushLastError = task.exception?.javaClass?.simpleName ?: "Firebase failed"
                    }
                }
        }.onFailure { store.pushLastError = it.javaClass.simpleName }
        maybeRegister(app, store)
    }

    fun maybeRegister(context: Context, store: SecureStore, force: Boolean = false) {
        if (!notificationsGranted(context)) return
        val app = context.applicationContext
        val token = store.pushToken
        val now = System.currentTimeMillis()
        if (!shouldAttempt(
                token = token,
                lastRegisteredAt = store.pushRegisteredAt,
                lastAttemptAt = store.pushAttemptedAt,
                now = now,
                force = force,
                registeredToken = store.pushRegisteredToken
            )
        ) {
            return
        }
        store.pushAttemptedAt = now
        scope.launch {
            val result = runCatching { post(token) }
            if (result.getOrDefault(false)) {
                store.pushRegisteredAt = System.currentTimeMillis()
                store.pushRegisteredToken = token
                store.pushLastError = ""
            } else {
                store.pushLastError = result.exceptionOrNull()?.javaClass?.simpleName
                    ?: "the endpoint did not accept the token"
            }
        }
    }

    /**
     * Drops the registration on a sign-out: the token is deleted from this phone and Firebase is
     * told to forget it, so a notification for this student cannot arrive after they left.
     */
    fun forget(context: Context, store: SecureStore) {
        store.pushToken = ""
        store.pushRegisteredToken = ""
        store.pushRegisteredAt = 0L
        store.pushAttemptedAt = 0L
        store.pushLastError = ""
        runCatching {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().deleteToken()
        }
    }

    private fun post(token: String): Boolean {
        val connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("X-Arsd-App", "com.arsdportal")
        }
        try {
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write("{\"token\":\"" + token.replace("\"", "") + "\"}")
            }
            val code = connection.responseCode
            return code in 200..204
        } finally {
            connection.disconnect()
        }
    }
}
