package com.electrahub.driverportal.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedReader
import java.util.concurrent.Executors

data class SseEvent(val event: String?, val data: String)

class SseClient(
    private val tokenProvider: () -> String?,
    private val client: OkHttpClient = OkHttpClient()
) {
    fun connect(url: String): Flow<SseEvent> = callbackFlow {
        val executor = Executors.newSingleThreadExecutor()
        var call: Call? = null
        executor.execute {
            val requestBuilder = Request.Builder()
                .url(url)
                .header("Accept", "text/event-stream")
            tokenProvider()?.takeIf { it.isNotBlank() }?.let {
                requestBuilder.header("Authorization", "Bearer $it")
            }
            call = client.newCall(requestBuilder.build())
            try {
                call?.execute()?.use { response ->
                    if (!response.isSuccessful) {
                        close(ApiException(response.code, response.message))
                        return@use
                    }
                    val reader: BufferedReader = response.body?.charStream()?.buffered()
                        ?: return@use
                    var eventName: String? = null
                    val dataLines = mutableListOf<String>()
                    while (call?.isCanceled() != true) {
                        val line = reader.readLine() ?: break
                        when {
                            line.startsWith("event:") -> eventName = line.removePrefix("event:").trim()
                            line.startsWith("data:") -> dataLines += line.removePrefix("data:").trim()
                            line.isBlank() && dataLines.isNotEmpty() -> {
                                trySend(SseEvent(eventName, dataLines.joinToString("\n")))
                                eventName = null
                                dataLines.clear()
                            }
                        }
                    }
                }
            } catch (ex: Exception) {
                close(ex)
            }
        }
        awaitClose {
            call?.cancel()
            executor.shutdownNow()
        }
    }
}
