package com.arsdportal.notifications

import android.content.Context
import com.arsdportal.data.SecureStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

    /** Where a token is taken back off the list, so a notification cannot arrive after a sign-out. */
    const val UNREGISTER_ENDPOINT = "https://divyaability.org/arsd/push/unregister.php"

    /** How long a registration is trusted before it is repeated. A token can go stale silently. */
    private const val FRESH_MILLIS = 24 * 60 * 60 * 1000L

    /** A phone that cannot reach the endpoint waits this long before trying again. */
    private const val RETRY_MILLIS = 6 * 60 * 60 * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** One attempt at a time: a second caller waits for the next start rather than piling on. */
    private val inFlight = java.util.concurrent.atomic.AtomicBoolean(false)
    private val queuedRetry = java.util.concurrent.atomic.AtomicBoolean(false)
    private val queuedForce = java.util.concurrent.atomic.AtomicBoolean(false)
    private val sessionEpoch = java.util.concurrent.atomic.AtomicLong(0L)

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
        registeredToken: String = token,
        failures: Int = 0
    ): Boolean {
        if (token.isBlank()) return false
        if (force) return true
        // The endpoint has never seen this exact token, so it is told at once: a launch must not
        // wait a day because a different token was accepted yesterday.
        if (registeredToken != token) return true
        if (lastRegisteredAt > 0L && now - lastRegisteredAt < FRESH_MILLIS) return false
        if (lastAttemptAt > 0L && now - lastAttemptAt < retryDelayMillis(failures)) return false
        return true
    }

    /**
     * How long to wait after a failed attempt: fifteen minutes, doubling each time, never more than
     * six hours. A phone that is offline in the morning is not asked again all day, and a server
     * that is down is not hammered while it recovers.
     */
    fun retryDelayMillis(failures: Int): Long {
        if (failures <= 0) return RETRY_MILLIS
        val steps = failures.coerceAtMost(5)
        return (15 * 60 * 1000L shl (steps - 1)).coerceAtMost(RETRY_MILLIS)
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
        val startEpoch = sessionEpoch.get()
        runCatching {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().token
                .addOnCompleteListener { task ->
                    if (sessionEpoch.get() != startEpoch) return@addOnCompleteListener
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
        }.onFailure { if (sessionEpoch.get() == startEpoch) store.pushLastError = it.javaClass.simpleName }
        maybeRegister(app, store)
    }

    fun maybeRegister(context: Context, store: SecureStore, force: Boolean = false) {
        if (!notificationsGranted(context)) return
        val startEpoch = sessionEpoch.get()
        val token = store.pushToken
        val now = System.currentTimeMillis()
        if (!shouldAttempt(
                token = token,
                lastRegisteredAt = store.pushRegisteredAt,
                lastAttemptAt = store.pushAttemptedAt,
                now = now,
                force = force,
                registeredToken = store.pushRegisteredToken,
                failures = store.pushFailures
            )
        ) {
            return
        }
        if (!inFlight.compareAndSet(false, true)) {
            if (force) queuedForce.set(true)
            queuedRetry.set(true)
            return
        }
        val appCtx = context.applicationContext
        store.pushAttemptedAt = now
        scope.launch {
            try {
                if (sessionEpoch.get() != startEpoch) return@launch
                when (val outcome = runCatching { post(token) }
                    .getOrElse { PushOutcome.Retry(it.javaClass.simpleName) }) {
                    is PushOutcome.Accepted -> {
                        if (sessionEpoch.get() != startEpoch) return@launch
                        store.pushRegisteredAt = System.currentTimeMillis()
                        store.pushRegisteredToken = token
                        store.pushFailures = 0
                        store.pushLastError = ""
                    }
                    is PushOutcome.Rejected -> {
                        if (sessionEpoch.get() != startEpoch) return@launch
                        // The server will not take this token, so it is dropped and asked for
                        // again. Sitting on a token the server refuses would leave notifications
                        // broken until the next install.
                        store.pushToken = ""
                        store.pushRegisteredToken = ""
                        store.pushFailures = 0
                        store.pushLastError = outcome.reason
                        runCatching {
                            com.google.firebase.messaging.FirebaseMessaging.getInstance().deleteToken()
                        }
                    }
                    is PushOutcome.Retry -> {
                        if (sessionEpoch.get() != startEpoch) return@launch
                        store.pushFailures = store.pushFailures + 1
                        store.pushLastError = outcome.reason
                    }
                }
            } finally {
                inFlight.set(false)
                if (queuedRetry.getAndSet(false)) {
                    val followForce = queuedForce.getAndSet(false)
                    if (sessionEpoch.get() == startEpoch) {
                        maybeRegister(appCtx, store, force = followForce)
                    }
                }
            }
        }
    }

    /** What the endpoint said, in the three terms the app can act on. */
    internal sealed interface PushOutcome {
        data object Accepted : PushOutcome
        data class Rejected(val reason: String) : PushOutcome
        data class Retry(val reason: String) : PushOutcome
    }

    /** A 2xx is taken; a 4xx means this token is refused; anything else is worth another try. */
    internal fun outcomeFor(code: Int): PushOutcome = when {
        code in 200..299 -> PushOutcome.Accepted
        code == 408 || code == 429 || code >= 500 -> PushOutcome.Retry("HTTP " + code)
        code in 400..499 -> PushOutcome.Rejected("HTTP " + code)
        else -> PushOutcome.Retry("HTTP " + code)
    }

    /**
     * Drops the registration on a sign-out: the token is deleted from this phone and Firebase is
     * told to forget it, so a notification for this student cannot arrive after they left.
     */
    @Suppress("UNUSED_PARAMETER")
    suspend fun forget(context: Context, store: SecureStore) {
        sessionEpoch.incrementAndGet()
        queuedRetry.set(false)
        queuedForce.set(false)
        // The token is read before anything is cleared, and the server is told before the local
        // copy goes. Deleting it from Firebase alone is not enough: Firebase would forget it while
        // this phone kept the string, and the server would keep sending until a push bounced.
        val token = store.pushToken
        PushUnregister.run(
            token = token,
            send = { t -> withContext(Dispatchers.IO) { sendUnregister(t) } },
            clearLocal = {
                store.pushToken = ""
                store.pushRegisteredToken = ""
                store.pushRegisteredAt = 0L
                store.pushAttemptedAt = 0L
                store.pushFailures = 0
                store.pushLastError = ""
            },
            deleteFirebaseToken = {
                runCatching {
                    com.google.firebase.messaging.FirebaseMessaging.getInstance().deleteToken()
                }
                Unit
            }
        )
    }

    /**
     * Takes the token off the server's list. The endpoint answers 204 whether or not it knew the
     * token, so the body is never read and only the status decides. A failure here is not allowed
     * to hold up a sign-out: the local copy goes either way, and the server's own expiry catches
     * what this call did not.
     */
    private fun sendUnregister(token: String): Boolean {
        val connection = (URL(UNREGISTER_ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("X-Arsd-App", "com.arsdportal")
        }
        return try {
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(org.json.JSONObject().put("token", token).toString())
            }
            connection.responseCode in 200..299
        } finally {
            connection.disconnect()
        }
    }

    private fun post(token: String): PushOutcome {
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
                writer.write(org.json.JSONObject().put("token", token).toString())
            }
            return outcomeFor(connection.responseCode)
        } finally {
            connection.disconnect()
        }
    }
}
