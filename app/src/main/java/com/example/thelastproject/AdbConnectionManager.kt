package com.example.thelastproject

import android.content.Context
import android.util.Log
import kotlinx.coroutines.*
import java.io.*
import java.net.Socket
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import org.json.JSONObject

class AdbConnectionManager(private val context: Context) {

    companion object {
        private const val TAG = "AdbConnectionManager"
        private const val COMPILE_PORT = 8080
        private const val CONNECTION_TIMEOUT = 10000
        private const val READ_TIMEOUT = 60000 // Increased to 60 seconds
    }

    interface CompilationListener {
        fun onCompilationStarted()
        fun onCompilationSuccess(output: String)
        fun onCompilationError(error: String, lineNumber: Int = -1)
        fun onConnectionError(error: String)
    }

    private var isConnected = false
    private var desktopIp = ""

    suspend fun connectToDesktop(hostIp: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val reachable = testTcpConnection(hostIp, COMPILE_PORT)
            if (reachable) {
                desktopIp = hostIp
                isConnected = true
                Log.d(TAG, "Connected to desktop compiler at $hostIp:$COMPILE_PORT")
                true
            } else {
                Log.w(TAG, "Cannot reach compiler server at $hostIp:$COMPILE_PORT")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Connection failed", e)
            isConnected = false
            false
        }
    }

    private suspend fun testTcpConnection(hostIp: String, port: Int): Boolean = withContext(Dispatchers.IO) {
        try {
            Socket().use { socket ->
                socket.soTimeout = CONNECTION_TIMEOUT
                socket.connect(java.net.InetSocketAddress(hostIp, port), CONNECTION_TIMEOUT)
                true
            }
        } catch (e: Exception) {
            Log.d(TAG, "TCP connection failed for $hostIp:$port - ${e.message}")
            false
        }
    }

    private fun isJsonComplete(jsonString: String): Boolean {
        return try {
            JSONObject(jsonString)
            true
        } catch (e: Exception) {
            false
        }
    }


    suspend fun compileKotlinCode(
        code: String,
        fileName: String,
        listener: CompilationListener
    ) = withContext(Dispatchers.IO) {

        if (!isConnected) {
            listener.onConnectionError("Not connected to desktop. Please establish connection first.")
            return@withContext
        }

        listener.onCompilationStarted()

        try {
            val socket = Socket()
            socket.soTimeout = READ_TIMEOUT
            socket.connect(java.net.InetSocketAddress(desktopIp, COMPILE_PORT), CONNECTION_TIMEOUT)

            val writer = OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8)
            val reader = BufferedReader(InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))

            val request = JSONObject().apply {
                put("action", "compile")
                put("language", "kotlin")
                put("fileName", fileName)
                put("code", code) // send raw code, server handles multi-line
                put("timestamp", System.currentTimeMillis())
            }

            Log.d(TAG, "Request sent to server:\n$request")

            writer.write(request.toString() + "\n")
            writer.flush()

            // Read full JSON response from server - Fixed implementation
            val responseBuilder = StringBuilder()
            var line: String?


            while (reader.readLine().also { line = it } != null) {
                if (line != null) {
                    responseBuilder.append(line)
                    // Check if we have a complete JSON object
                    if (line!!.trim().endsWith("}") && isJsonComplete(responseBuilder.toString())) {
                        break
                    }
                }
            }

            val response = responseBuilder.toString().trim()
            socket.close()

            Log.d(TAG, "Response received from server:\n$response")

            if (response.isNotEmpty()) {
                parseCompilationResponse(response, listener)
            } else {
                listener.onConnectionError("No response from desktop compiler")
            }

        } catch (e: SocketTimeoutException) {
            listener.onConnectionError("Compilation timeout. The code might be taking too long to compile.")
        } catch (e: IOException) {
            listener.onConnectionError("Network error: ${e.message}")
            isConnected = false
        } catch (e: Exception) {
            listener.onConnectionError("Compilation failed: ${e.message}")
        }
    }

    private fun parseCompilationResponse(response: String, listener: CompilationListener) {
        try {
            val jsonResponse = JSONObject(response)
            val success = jsonResponse.getBoolean("success")
            val type = jsonResponse.optString("type", "")

            if (success) {
                val compilationOutput = jsonResponse.optString("output", "Compilation successful ✅")
                val executionOutput = jsonResponse.optString("executionResult", "")
                val exitCode = jsonResponse.optInt("exitCode", 0)

                val fullOutput = buildString {
                    append(compilationOutput)
                    if (executionOutput.isNotEmpty()) {
                        append("\n\nProgram Output:\n")
                        append(executionOutput)
                    }
                    append("\n\nExit Code: $exitCode")
                }

                listener.onCompilationSuccess(fullOutput)
            } else {
                when (type) {
                    "compilation_error" -> {
                        val error = jsonResponse.getString("error")
                        val lineNumber = jsonResponse.optInt("lineNumber", -1)
                        val compilerOutput = jsonResponse.optString("compilerOutput", "")

                        val errorMessage = buildString {
                            append("Compilation Error: $error")
                            if (lineNumber > 0) append(" at line $lineNumber")
                            if (compilerOutput.isNotEmpty()) append("\n\nCompiler Output:\n$compilerOutput")
                        }

                        listener.onCompilationError(errorMessage, lineNumber)
                    }
                    "compilation_timeout" -> {
                        listener.onCompilationError("Compilation timed out after 30 seconds")
                    }
                    "execution_timeout" -> {
                        listener.onCompilationError("Execution timed out after 10 seconds")
                    }
                    "process_error" -> {
                        val error = jsonResponse.getString("error")
                        listener.onCompilationError("Process error: $error")
                    }
                    else -> {
                        val error = jsonResponse.getString("error")
                        listener.onCompilationError(error)
                    }
                }
            }
        } catch (e: Exception) {
            listener.onConnectionError("Invalid response from desktop compiler: ${e.message}\nRaw response: $response")
        }
    }

    fun disconnect() {
        isConnected = false
        desktopIp = ""
        Log.d(TAG, "Disconnected from desktop")
    }

    fun isConnected(): Boolean = isConnected
    fun getConnectedIp(): String = desktopIp
}