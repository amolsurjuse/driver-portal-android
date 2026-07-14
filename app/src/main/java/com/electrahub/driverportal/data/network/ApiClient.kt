package com.electrahub.driverportal.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class ApiException(val statusCode: Int, message: String) : IOException(message)

class ApiClient(
    private val tokenProvider: () -> String?,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
    }

    suspend fun <T> get(baseUrl: String, path: String, serializer: KSerializer<T>): T {
        return request(baseUrl, path, "GET", null, serializer)
    }

    suspend fun <T> getList(baseUrl: String, path: String, serializer: KSerializer<T>): List<T> {
        return request(baseUrl, path, "GET", null, ListSerializer(serializer))
    }

    suspend fun <Body, T> post(
        baseUrl: String,
        path: String,
        body: Body,
        bodySerializer: KSerializer<Body>,
        responseSerializer: KSerializer<T>
    ): T {
        val encoded = json.encodeToString(bodySerializer, body)
        return request(baseUrl, path, "POST", encoded, responseSerializer)
    }

    suspend fun <Body> postNoContent(
        baseUrl: String,
        path: String,
        body: Body,
        bodySerializer: KSerializer<Body>
    ) {
        val encoded = json.encodeToString(bodySerializer, body)
        requestNoContent(baseUrl, path, "POST", encoded)
    }

    private suspend fun <T> request(
        baseUrl: String,
        path: String,
        method: String,
        bodyJson: String?,
        serializer: KSerializer<T>
    ): T = withContext(Dispatchers.IO) {
        val responseBody = execute(baseUrl, path, method, bodyJson)
        json.decodeFromString(serializer, responseBody)
    }

    private suspend fun requestNoContent(
        baseUrl: String,
        path: String,
        method: String,
        bodyJson: String?
    ) = withContext(Dispatchers.IO) {
        execute(baseUrl, path, method, bodyJson)
        Unit
    }

    suspend fun <T> delete(baseUrl: String, path: String, serializer: KSerializer<T>): T {
        return request(baseUrl, path, "DELETE", null, serializer)
    }

    suspend fun deleteNoContent(baseUrl: String, path: String) {
        requestNoContent(baseUrl, path, "DELETE", null)
    }

    private fun execute(baseUrl: String, path: String, method: String, bodyJson: String?): String {
        val url = "${baseUrl.trimEnd('/')}/${path.trimStart('/')}"
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val body = bodyJson?.toRequestBody(mediaType)
        val requestBuilder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")

        tokenProvider()?.takeIf { it.isNotBlank() }?.let {
            requestBuilder.header("Authorization", "Bearer $it")
        }

        when (method) {
            "GET" -> requestBuilder.get()
            "POST" -> requestBuilder.post(body ?: ByteArray(0).toRequestBody(mediaType))
            "DELETE" -> requestBuilder.delete()
            else -> requestBuilder.method(method, body)
        }

        client.newCall(requestBuilder.build()).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw ApiException(response.code, text.ifBlank { response.message })
            }
            return text.ifBlank { "{}" }
        }
    }
}
