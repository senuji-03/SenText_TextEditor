package com.example.thelastproject

import android.content.Context
import android.util.Log
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class HttpCompilerClient(private val context: Context) {

    companion object {
        private const val TAG = "HttpCompilerClient"
        private const val DEFAULT_PORT = 8080
        private const val COMPILE_ENDPOINT = "/compile"
        private const val PING_ENDPOINT = "/ping"
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    interface CompilationListener {
        fun onCompilationStarted()
        fun onCompilationSuccess(output: String)
        fun onCompilationError(error: String, lineNumber: Int = -1)
        fun onConnectionError(error: String)
    }

    // Test connection to desktop server
    suspend fun testConnection(hostIp: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val url = "http://$hostIp:$DEFAULT_PORT$PING_ENDPOINT"
            val request = Request.Builder()
                .url(url)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        } catch (e: Exception) {
            Log.e(TAG, "Connection test failed", e)
            false
        }
    }

    suspend fun compileKotlinCode(
        code: String,
        fileName: String,
        hostIp: String,
        listener: CompilationListener
    ) = withContext(Dispatchers.IO) {

        listener.onCompilationStarted()

        try {
            val url = "http://$hostIp:$DEFAULT_PORT$COMPILE_ENDPOINT"

            val jsonRequest = JSONObject().apply {
                put("fileName", fileName)
                put("code", code)
                put("language", "kotlin")
            }

            Log.d(TAG, "Sending compilation request to: $url")

            val requestBody = jsonRequest.toString()
                .toRequestBody("application/json; charset=utf-8".toMediaType())

            val request = Request.Builder()
                .url(url)
                .post(requestBody)
                .addHeader("Content-Type", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                when {
                    response.isSuccessful -> {
                        val responseBody = response.body?.string() ?: ""
                        parseCompilationResponse(responseBody, listener)
                    }
                    response.code == 404 -> {
                        listener.onConnectionError("Desktop compiler server not found. Make sure it's running.")
                    }
                    else -> {
                        listener.onConnectionError("Server error: ${response.code} - ${response.message}")
                    }
                }
            }

        } catch (e: IOException) {
            listener.onConnectionError("Network error: Cannot reach desktop server. Check IP address and connection.")
        } catch (e: Exception) {
            listener.onConnectionError("Compilation failed: ${e.message}")
        }
    }

    private fun parseCompilationResponse(response: String, listener: CompilationListener) {
        try {
            Log.d(TAG, "Received response: $response")
            val jsonResponse = JSONObject(response)
            val success = jsonResponse.getBoolean("success")

            if (success) {
                val output = jsonResponse.optString("output", "Compilation successful ✅")
                listener.onCompilationSuccess(output)
            } else {
                val error = jsonResponse.getString("error")
                val lineNumber = jsonResponse.optInt("lineNumber", -1)
                listener.onCompilationError(error, lineNumber)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse response", e)
            listener.onConnectionError("Invalid response from server: ${e.message}")
        }
    }
}