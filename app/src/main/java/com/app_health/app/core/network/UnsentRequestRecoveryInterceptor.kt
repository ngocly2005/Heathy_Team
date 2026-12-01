package com.app_health.app.core.network

import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ProtocolException
import java.net.SocketTimeoutException
import javax.net.ssl.SSLException

/** The connection failed before any network interceptor could start sending this request. */
class RequestNotSentIOException(cause: IOException) : IOException(cause.message, cause)

private class RequestDelivery {
    var started = false
}

/** Must be installed as a network interceptor, after a connection has been established. */
class RequestDeliveryMarker : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        chain.request().tag(RequestDelivery::class.java)?.started = true
        return chain.proceed(chain.request())
    }
}

/** Recover a connection failure only while we can prove that a write has never been sent. */
class UnsentRequestRecoveryInterceptor(
    private val diagnostic: (method: String, path: String, failureType: String) -> Unit = { _, _, _ -> }
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        if (original.method == "GET" || original.method == "HEAD") return chain.proceed(original)
        for (attempt in 0..1) {
            val delivery = RequestDelivery()
            val request = original.newBuilder().tag(RequestDelivery::class.java, delivery).build()
            try {
                return chain.proceed(request)
            } catch (failure: IOException) {
                diagnostic(original.method, original.url.encodedPath,
                    "${if (delivery.started) "send-started" else "not-sent"}/${failure.javaClass.simpleName}")
                // A server response or an auth refresh may already have changed data.
                if (delivery.started || failure is ApiFailure || failure is NonReplayableIOException ||
                    chain.call().isCanceled()) throw failure
                val permanent = failure is SSLException || failure is ProtocolException ||
                    failure is InterruptedIOException && failure !is SocketTimeoutException
                if (attempt == 1 || permanent || original.body?.isOneShot() == true) {
                    throw RequestNotSentIOException(failure)
                }
            }
        }
        error("Unreachable recovery state")
    }
}
