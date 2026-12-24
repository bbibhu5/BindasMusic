package com.bindasb.music.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket

/**
 * Tiny zero-dependency HTTP Remote Control API on port 8765.
 * Endpoints: GET /status, /play, /pause, /next, /prev
 */
class LocalRemoteServer(
    private val onCommand: (String) -> String
) {
    private var serverSocket: ServerSocket? = null
    private var job: Job? = null

    fun start(scope: CoroutineScope, port: Int = 8765) {
        stop()
        job = scope.launch(Dispatchers.IO) {
            runCatching {
                val ss = ServerSocket(port)
                serverSocket = ss
                while (isActive && !ss.isClosed) {
                    val client = ss.accept()
                    launch(Dispatchers.IO) {
                        runCatching {
                            client.use { sock ->
                                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                                val reqLine = reader.readLine().orEmpty()
                                val path = reqLine.split(" ").getOrNull(1) ?: "/status"
                                val json = onCommand(path)
                                val response = "HTTP/1.1 200 OK\r\n" +
                                    "Content-Type: application/json\r\n" +
                                    "Access-Control-Allow-Origin: *\r\n" +
                                    "Content-Length: ${json.toByteArray().size}\r\n\r\n$json"
                                sock.getOutputStream().write(response.toByteArray())
                                sock.getOutputStream().flush()
                            }
                        }
                    }
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        runCatching { serverSocket?.close() }
        serverSocket = null
    }

    companion object {
        fun getLocalIpAddress(): String {
            runCatching {
                NetworkInterface.getNetworkInterfaces()?.toList()?.forEach { nif ->
                    nif.inetAddresses?.toList()?.forEach { addr ->
                        if (!addr.isLoopbackAddress && addr is Inet4Address) {
                            return addr.hostAddress ?: "127.0.0.1"
                        }
                    }
                }
            }
            return "127.0.0.1"
        }
    }
}
