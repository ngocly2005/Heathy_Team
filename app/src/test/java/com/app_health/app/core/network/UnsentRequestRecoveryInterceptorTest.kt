package com.app_health.app.core.network

import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

class UnsentRequestRecoveryInterceptorTest {
    private fun resolving(resolver: (String) -> List<InetAddress>): Dns = object : Dns {
        override fun lookup(hostname: String) = resolver(hostname)
    }

    private fun client(dns: Dns) = OkHttpClient.Builder().retryOnConnectionFailure(false)
        .readTimeout(2, TimeUnit.SECONDS).dns(dns)
        .addInterceptor(UnsentRequestRecoveryInterceptor())
        .addNetworkInterceptor(RequestDeliveryMarker()).build()

    @Test fun temporaryPreconnectionFailureRecoversWithoutDuplicatingAWaterWrite() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("saved"))
            server.start()
            var lookups = 0
            val client = client(resolving {
                if (lookups++ == 0) throw UnknownHostException("Temporary network handover")
                listOf(InetAddress.getByName("127.0.0.1"))
            })
            try {
                val request = Request.Builder().url(server.url("/api/v1/water-logs/adjust").newBuilder().host("backend.test").build())
                    .post("{}".toRequestBody()).build()
                client.newCall(request).execute().use { assertEquals("saved", it.body!!.string()) }
                assertEquals(2, lookups)
                assertEquals(1, server.requestCount)
            } finally { client.connectionPool.evictAll(); client.dispatcher.executorService.shutdown() }
        }
    }

    @Test fun unreachableServerIsReportedAsDefinitelyNotSent() {
        var lookups = 0
        val client = client(resolving { lookups++; throw UnknownHostException("Offline") })
        try {
            val request = Request.Builder().url("http://backend.test/api/v1/water-logs/adjust")
                .post("{}".toRequestBody()).build()
            val failure = assertThrows(RequestNotSentIOException::class.java) { client.newCall(request).execute() }
            assertTrue(failure.cause is UnknownHostException)
            assertEquals(2, lookups)
        } finally { client.connectionPool.evictAll(); client.dispatcher.executorService.shutdown() }
    }

    @Test fun mutationIsNeverRepeatedOnceSendingCouldHaveStarted() {
        MockWebServer().use { server ->
            server.start()
            val client = client(Dns.SYSTEM)
            try {
                for (method in listOf("POST", "PUT", "PATCH", "DELETE")) {
                    val before = server.requestCount
                    server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
                    val request = Request.Builder().url(server.url("/api/v1/water-logs/adjust"))
                        .method(method, "{}".toRequestBody()).build()
                    val failure = assertThrows(IOException::class.java) { client.newCall(request).execute() }
                    assertFalse(failure is RequestNotSentIOException)
                    assertEquals(before + 1, server.requestCount)
                }
            } finally { client.connectionPool.evictAll(); client.dispatcher.executorService.shutdown() }
        }
    }

    @Test fun serverErrorsAndAuthorizationResponsesAreNotReplayed() {
        MockWebServer().use { server ->
            server.start()
            val client = client(Dns.SYSTEM)
            try {
                for (status in listOf(401, 403, 422, 500, 503)) {
                    val before = server.requestCount
                    server.enqueue(MockResponse().setResponseCode(status))
                    val request = Request.Builder().url(server.url("/api/v1/auth/login"))
                        .post("{}".toRequestBody()).build()
                    client.newCall(request).execute().use { assertEquals(status, it.code) }
                    assertEquals(before + 1, server.requestCount)
                }
            } finally { client.connectionPool.evictAll(); client.dispatcher.executorService.shutdown() }
        }
    }
}
