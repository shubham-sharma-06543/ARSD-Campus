package com.arsdportal.data

import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import okhttp3.Call
import okhttp3.OkHttpClient

/**
 * The connection the update download goes through.
 *
 * The download used to be written by hand on the phone's own connection class. That class can ask
 * for part of a file, but it cannot reuse a connection between the attempts of one download, it
 * cannot be told to give up in the middle of a read, and its own retry is off by default. A
 * student downloading over campus Wi-Fi needs all three:
 *
 *  - one connection for the attempts, so a retry is not a fresh handshake on a slow network;
 *  - a stop that closes the socket, so "Pause" pauses now rather than after a read timeout;
 *  - one place that owns the timeouts, so a stalled network cannot hold the app open for minutes.
 *
 * Nothing here talks to any server except the release file the check already found, and nothing
 * about the phone or the student is sent anywhere.
 */
object UpdateHttp {

    private const val CONNECT_TIMEOUT_SECONDS = 12L

    /** A download is one long read, so this is generous; a stalled one still ends. */
    private const val READ_TIMEOUT_SECONDS = 50L

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            // Redirects are followed by the download itself, one hop at a time, because every hop
            // is checked for a secure address before it is used.
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(true)
            .cache(null)
            .build()
    }
}

/**
 * The handle a running download is stopped through.
 *
 * Checking a flag between blocks stops the loop, but a read that is already waiting for data
 * would keep waiting until its timeout. Keeping the live request here lets a stop close the
 * socket, which ends that read at once. The flag still matters: it is what keeps a stopped
 * download from starting another attempt.
 */
class UpdateCancelToken {

    private val cancelled = AtomicBoolean(false)

    @Volatile
    private var liveCall: Call? = null

    val isCancelled: Boolean get() = cancelled.get()

    /** Stops the download now, including a read that is already waiting. Safe to call twice. */
    fun cancel() {
        cancelled.set(true)
        runCatching { liveCall?.cancel() }
    }

    /** Called before a request starts, so a stop can reach that request. */
    fun attach(call: Call) {
        liveCall = call
        if (cancelled.get()) runCatching { call.cancel() }
    }

    fun detach(call: Call) {
        if (liveCall === call) liveCall = null
    }
}
