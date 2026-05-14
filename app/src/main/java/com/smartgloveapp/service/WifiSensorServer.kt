package com.smartgloveapp.service

import android.util.Log
import com.smartgloveapp.data.model.SensorData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException

private const val TAG = "WifiSensorServer"

/**
 * TCP Server yang menerima data JSON dari ESP32 Master via hotspot HP.
 *
 * Format JSON aktual dari GloveMaster.ino (dual-glove):
 *  "aL":[ax,ay,az], "aR":[ax,ay,az],   <- float g (raw/16384)
 *  "gL":[gx,gy,gz], "gR":[gx,gy,gz],   <- float deg/s (raw/131)
 *  "bL":rawAdc, "bR":rawAdc, "ts":millis}
 *
 * Port: 8080
 */
class WifiSensorServer(
    private val port: Int = 8080,
    private val onFrame: (SensorData) -> Unit,
    private val onClientConnected: (String) -> Unit = {},
    private val onClientDisconnected: () -> Unit = {},
    private val onServerStatus: (Boolean) -> Unit = {},
    private val onError: (String) -> Unit = {}
) {
    private var serverSocket: ServerSocket? = null

    @Volatile private var isRunning = false
    @Volatile private var clientConnected = false

    fun start(scope: CoroutineScope) {
        if (isRunning) return
        isRunning = true
        scope.launch(Dispatchers.IO) {
            runCatching {
                serverSocket = ServerSocket(port).apply {
                    reuseAddress = true
                    soTimeout    = 0
                }
                onServerStatus(true)
                Log.i(TAG, "TCP Server listening on port $port")
                while (isRunning) {
                    val clientSocket = runCatching { serverSocket?.accept() }.getOrNull() ?: break
                    clientConnected = true
                    val ip = clientSocket.inetAddress.hostAddress ?: "unknown"
                    Log.i(TAG, "Client connected: $ip")
                    onClientConnected(ip)
                    scope.launch(Dispatchers.IO) { handleClient(clientSocket) }
                }
            }.onFailure { e ->
                if (isRunning) onError("Server error: ${e.message}")
                Log.e(TAG, "Server error", e)
            }
            onServerStatus(false)
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { sock ->
            runCatching {
                val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                while (isRunning && !sock.isClosed) {
                    val line = runCatching { reader.readLine() }.getOrNull() ?: break
                    if (line.isBlank()) continue
                    val parsed = parseJson(line)
                    if (parsed != null) {
                        onFrame(parsed)
                    } else {
                        Log.w(TAG, "Failed to parse: ${line.take(100)}")
                    }
                }
            }.onFailure { e ->
                if (e !is SocketException) onError("Client error: ${e.message}")
                Log.w(TAG, "Client disconnected/error: ${e.message}")
            }
        }
        clientConnected = false
        onClientDisconnected()
    }

    /**
     * Parse JSON dari ESP32 ke SensorData.
     *
     * Format baru (dual-glove):
     *   {"fL":[...5], "fR":[...5],
     *    "aL":[ax,ay,az], "aR":[ax,ay,az],   <- float dalam g
     *    "gL":[gx,gy,gz], "gR":[gx,gy,gz],   <- float dalam deg/s
     *    "bL":int, "bR":int, "ts":long}
     *
     * Format lama (single-glove, backward compat):
     *   {"flex":[...5], "accel":[...3], "gyro":[...3], "battery":float, "timestamp":long}
     */
    private fun parseJson(json: String): SensorData? {
        return runCatching {
            val obj = JSONObject(json)

            if (obj.has("fR") || obj.has("fL")) {
                // ── Format BARU: dual-glove ─────────────────────────────────
                val fR = obj.optJSONArray("fR")
                val fL = obj.optJSONArray("fL")

                // Flex kanan (index 0-4) — flex kiri (index 5-9)
                val flexAll = IntArray(10)
                if (fR != null) for (i in 0 until minOf(5, fR.length())) flexAll[i]     = fR.getInt(i)
                if (fL != null) for (i in 0 until minOf(5, fL.length())) flexAll[i + 5] = fL.getInt(i)

                // Accel kanan (aR) — sudah dalam g, float
                val aR = obj.optJSONArray("aR")
                val accelF = FloatArray(3)
                if (aR != null) for (i in 0 until minOf(3, aR.length())) accelF[i] = aR.getDouble(i).toFloat()

                // Accel kiri (aL) — sudah dalam g, float
                val aL = obj.optJSONArray("aL")
                val accelFL = FloatArray(3)
                if (aL != null) for (i in 0 until minOf(3, aL.length())) accelFL[i] = aL.getDouble(i).toFloat()

                // Gyro kanan (gR) — sudah dalam deg/s, float
                val gR = obj.optJSONArray("gR")
                val gyroF = FloatArray(3)
                if (gR != null) for (i in 0 until minOf(3, gR.length())) gyroF[i] = gR.getDouble(i).toFloat()

                // Gyro kiri (gL) — sudah dalam deg/s, float
                val gL = obj.optJSONArray("gL")
                val gyroFL = FloatArray(3)
                if (gL != null) for (i in 0 until minOf(3, gL.length())) gyroFL[i] = gL.getDouble(i).toFloat()

                // Battery kanan: raw ADC → volt: (raw/4095)*3.3*2.0
                val batRawR = obj.optInt("bR", 0)
                val batRawL = obj.optInt("bL", 0)
                val batVolt = (batRawR / 4095f) * 3.3f * 2.0f

                SensorData(
                    flexRaw       = flexAll,
                    accelFloats   = accelF,
                    gyroFloats    = gyroF,
                    accelFloatsL  = accelFL,
                    gyroFloatsL   = gyroFL,
                    // Juga isi accelRaw & gyroRaw (backward compat untuk toFrame22)
                    accelRaw      = IntArray(3) { (accelF[it] * 16384f).toInt() },
                    gyroRaw       = IntArray(3) { (gyroF[it] * 131f).toInt() },
                    battery       = batVolt,
                    batteryRawR   = batRawR,
                    batteryRawL   = batRawL,
                    timestamp     = obj.optLong("ts", System.currentTimeMillis())
                )
            } else if (obj.has("flex")) {
                // ── Format LAMA: single-glove (backward compat) ─────────────
                val flexArr = obj.getJSONArray("flex")
                val flex = IntArray(10)
                for (i in 0 until minOf(5, flexArr.length())) flex[i] = flexArr.getInt(i)

                val accelArr = obj.optJSONArray("accel")
                val accel = IntArray(3)
                if (accelArr != null) for (i in 0 until minOf(3, accelArr.length())) accel[i] = accelArr.getInt(i)

                val gyroArr = obj.optJSONArray("gyro")
                val gyro = IntArray(3)
                if (gyroArr != null) for (i in 0 until minOf(3, gyroArr.length())) gyro[i] = gyroArr.getInt(i)

                SensorData(
                    flexRaw      = flex,
                    accelRaw     = accel,
                    gyroRaw      = gyro,
                    accelFloats  = FloatArray(3) { accel[it] / 16384f },
                    gyroFloats   = FloatArray(3) { gyro[it] / 131f },
                    battery      = obj.optDouble("battery", 0.0).toFloat(),
                    timestamp    = obj.optLong("timestamp", System.currentTimeMillis())
                )
            } else {
                Log.w(TAG, "Unknown JSON format — missing fR/fL/flex key")
                null
            }
        }.getOrElse { e ->
            Log.e(TAG, "JSON parse error: ${e.message} | input: ${json.take(120)}")
            null
        }
    }

    fun stop() {
        isRunning = false
        runCatching { serverSocket?.close() }
        serverSocket    = null
        clientConnected = false
        onServerStatus(false)
    }

    fun isClientConnected(): Boolean = clientConnected
}
