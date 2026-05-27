package com.example.bluetooth

import android.annotation.SuppressLint
import android.bluetooth.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Base64
import android.util.Log
import com.example.data.CryptoHelper
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream
import java.util.*

@SuppressLint("MissingPermission")
class BluetoothChatManager(private val context: Context) {

    private val TAG = "BluetoothChatManager"
    private val APP_UUID = UUID.fromString("fa87c0d0-afac-11de-8a39-0800200c9a66")
    private val NAME = "CalcVaultBluetoothSecure"

    private val bluetoothManager: BluetoothManager? = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    // State indicators
    private val _connectionState = MutableStateFlow("Disconnected")
    val connectionState: StateFlow<String> = _connectionState

    private val _discoveredDevices = MutableStateFlow<List<BluetoothDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<BluetoothDevice>> = _discoveredDevices

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering

    private val _isVirtualPeerEnabled = MutableStateFlow(false)
    val isVirtualPeerEnabled: StateFlow<Boolean> = _isVirtualPeerEnabled

    // Active sockets
    private var serverThread: ServerAcceptThread? = null
    private var clientConnectThread: ClientConnectThread? = null
    private var transmissionThread: TransmissionThread? = null

    // Callback when a packet arrives
    var onMessageReceived: ((type: String, sender: String, encryptedPayload: String, fileBytes: ByteArray?, fileName: String?, deleteSec: Int) -> Unit)? = null

    // Message transmission listener
    var onConnectionEstablished: ((deviceName: String) -> Unit)? = null
    var onDisconnected: (() -> Unit)? = null

    // Broadcast receiver for bluetooth discovery
    private val discoveryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val device: BluetoothDevice? = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    if (device != null) {
                        val currentList = _discoveredDevices.value
                        if (!currentList.any { it.address == device.address }) {
                            _discoveredDevices.value = currentList + device
                        }
                    }
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    _isDiscovering.value = false
                }
            }
        }
    }

    init {
        // Register for discovery broadcasts
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        context.registerReceiver(discoveryReceiver, filter)
    }

    fun isBluetoothSupported(): Boolean = bluetoothAdapter != null

    fun isBluetoothEnabled(): Boolean = bluetoothAdapter?.isEnabled ?: false

    // Start discovery
    fun startDiscovery() {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) return
        _discoveredDevices.value = emptyList()
        _isDiscovering.value = true
        if (bluetoothAdapter.isDiscovering) {
            bluetoothAdapter.cancelDiscovery()
        }
        bluetoothAdapter.startDiscovery()
    }

    fun stopDiscovery() {
        if (bluetoothAdapter != null && bluetoothAdapter.isDiscovering) {
            bluetoothAdapter.cancelDiscovery()
        }
        _isDiscovering.value = false
    }

    // Toggle Virtual Simulation (ShadowPeer)
    fun setVirtualPeer(enabled: Boolean) {
        _isVirtualPeerEnabled.value = enabled
        if (enabled) {
            _connectionState.value = "Connected to ShadowPeer (Encrypted)"
            onConnectionEstablished?.invoke("ShadowPeer (Secure)")
            // Cancel real connections if active
            cancelAllThreads()
        } else {
            _connectionState.value = "Disconnected"
            onDisconnected?.invoke()
        }
    }

    // Start listening as a Server
    fun startServer() {
        if (_isVirtualPeerEnabled.value) return
        cancelAllThreads()
        _connectionState.value = "Listening..."
        serverThread = ServerAcceptThread()
        serverThread?.start()
    }

    // Connect to a device
    fun connectToDevice(device: BluetoothDevice) {
        if (_isVirtualPeerEnabled.value) return
        cancelAllThreads()
        _connectionState.value = "Connecting to ${device.name ?: device.address}..."
        clientConnectThread = ClientConnectThread(device)
        clientConnectThread?.start()
    }

    fun disconnect() {
        if (_isVirtualPeerEnabled.value) {
            setVirtualPeer(false)
            return
        }
        cancelAllThreads()
        _connectionState.value = "Disconnected"
        onDisconnected?.invoke()
    }

    private fun cancelAllThreads() {
        serverThread?.cancel()
        serverThread = null
        clientConnectThread?.cancel()
        clientConnectThread = null
        transmissionThread?.cancel()
        transmissionThread = null
    }

    // Send text/file packet
    fun sendPacket(
        type: String, // "TEXT" or "FILE"
        sender: String,
        encryptedText: String,
        fileBytes: ByteArray? = null,
        fileName: String? = null,
        deleteSec: Int = 0
    ) {
        if (_isVirtualPeerEnabled.value) {
            // ShadowPeer Simulator - local automatic loopback reply
            CoroutineScope(Dispatchers.Main).launch {
                delay(300) // Small dynamic wait
                // Trigger peer automatic secure responses depending on input
                val decrypted = CryptoHelper.decrypt(encryptedText)
                
                // Set up reply
                val (replyPlain, replyDelay) = getVirtualPeerResponse(decrypted, deleteSec)
                val encReply = CryptoHelper.encrypt(replyPlain)
                
                delay(2000) // Delay to simulate real human/network typing
                onMessageReceived?.invoke(
                    "TEXT",
                    "ShadowPeer 👤",
                    encReply,
                    null,
                    null,
                    replyDelay
                )
            }
            return
        }

        // Real Bluetooth Transmission
        transmissionThread?.let { thread ->
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val json = JSONObject()
                    json.put("type", type)
                    json.put("sender", sender)
                    json.put("encryptedText", encryptedText)
                    json.put("deleteSec", deleteSec)
                    
                    if (fileBytes != null && fileName != null) {
                        json.put("fileName", fileName)
                        val encodedFile = Base64.encodeToString(fileBytes, Base64.DEFAULT)
                        json.put("fileBytesBase64", encodedFile)
                    }

                    val jsonStr = json.toString() + "\n" // New line acts as message separator
                    thread.write(jsonStr.toByteArray(Charsets.UTF_8))
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to send packet over Bluetooth", e)
                }
            }
        } ?: run {
            _connectionState.value = "Cannot send (No peer connected)"
        }
    }

    private fun getVirtualPeerResponse(userMsg: String, userDeleteSec: Int): Pair<String, Int> {
        val lower = userMsg.lowercase(Locale.ROOT).trim()
        return when {
            lower.contains("hello") || lower.contains("hi") || lower.contains("hy") || lower.contains("કેમ") -> {
                Pair("હલો! કન્ફર્મ છે આપણી ચેટ AES-256 થી ફુલ ઇન્ક્રિપ્ટેડ છે. આ સિક્રેટ રૂમ છે. 🔒", userDeleteSec)
            }
            lower.contains("how are you") || lower.contains("કેમ છો") -> {
                Pair("હું મજામાં છું! તારો સિક્રેટ પાસકોડ કોઈને પણ શેર ના કરતો. 👍", userDeleteSec)
            }
            lower.contains("calculator") || lower.contains("કેલ્ક્યુલેટર") -> {
                Pair("હા, આ એપ ઉપરથી નોર્મલ કેલ્ક્યુલેટર છે પણ પાછળ પાવરફુલ પ્રાઈવેટ વોલ્ટ છે. 🧮", userDeleteSec)
            }
            lower.contains("self-delete") || lower.contains("ગાયબ") || lower.contains("delete") -> {
                Pair("હા! સેલ્ફ-ડીલીટ ટાઈમર સેટ કર્યા પછી દરેક મેસેજ સમય પૂરો થતાં જ કાયમ માટે ગાયબ (Delete) થઈ જાય છે! ⏳", userDeleteSec)
            }
            lower.contains("file") || lower.contains("શેર") || lower.contains("share") -> {
                Pair("તું કોઈપણ ઇન્ક્રિપ્ટેડ ફાઈલ કે ફોટો પણ અટેચમેન્ટ આઈકોન દબાવીને શેર કરી શકે છે. 📁🔒", userDeleteSec)
            }
            else -> {
                Pair("નોંધાયેલું છે. આપણી ચેટ સુરક્ષિત કનેક્શન પર ચાલે છે. જે પણ લખવું હોય એ લખ, સેલ્ફ-ડીલીટ ચાલુ હોય તો ઓટોમેટીક ગાયબ થઇ જશે. 😉", userDeleteSec)
            }
        }
    }

    // Cleans up receiver
    fun onDestroy() {
        try {
            context.unregisterReceiver(discoveryReceiver)
        } catch (e: Exception) {
            // Ignored
        }
        cancelAllThreads()
    }

    // INTERNAL THREADS
    private inner class ServerAcceptThread : Thread() {
        private val serverSocket: BluetoothServerSocket? = try {
            bluetoothAdapter?.listenUsingRfcommWithServiceRecord(NAME, APP_UUID)
        } catch (e: Exception) {
            Log.e(TAG, "Server socket listen failed", e)
            null
        }

        override fun run() {
            var socket: BluetoothSocket? = null
            while (_connectionState.value == "Listening...") {
                try {
                    socket = serverSocket?.accept()
                } catch (e: Exception) {
                    Log.e(TAG, "Server socket accept failed", e)
                    break
                }

                if (socket != null) {
                    synchronized(this@BluetoothChatManager) {
                        manageConnectedSocket(socket)
                    }
                    try {
                        serverSocket?.close()
                    } catch (e: Exception) {}
                    break
                }
            }
        }

        fun cancel() {
            try {
                serverSocket?.close()
            } catch (e: Exception) {
                Log.e(TAG, "Server socket close failed", e)
            }
        }
    }

    private inner class ClientConnectThread(private val device: BluetoothDevice) : Thread() {
        private val socket: BluetoothSocket? = try {
            device.createRfcommSocketToServiceRecord(APP_UUID)
        } catch (e: Exception) {
            Log.e(TAG, "Client socket creation failed", e)
            null
        }

        override fun run() {
            bluetoothAdapter?.cancelDiscovery() // Always cancel discovery before connecting
            try {
                socket?.connect()
            } catch (e: Exception) {
                try {
                    socket?.close()
                } catch (e2: Exception) {}
                _connectionState.value = "Connection Failed"
                onDisconnected?.invoke()
                return
            }

            synchronized(this@BluetoothChatManager) {
                socket?.let { manageConnectedSocket(it) }
            }
        }

        fun cancel() {
            try {
                socket?.close()
            } catch (e: Exception) {
                Log.e(TAG, "Client socket close failed", e)
            }
        }
    }

    private fun manageConnectedSocket(socket: BluetoothSocket) {
        cancelAllThreads()
        _connectionState.value = "Connected to ${socket.remoteDevice.name ?: socket.remoteDevice.address} (Secured)"
        onConnectionEstablished?.invoke(socket.remoteDevice.name ?: "Peer Device")
        transmissionThread = TransmissionThread(socket).apply { start() }
    }

    private inner class TransmissionThread(private val socket: BluetoothSocket) : Thread() {
        private val inputStream: InputStream? = try { socket.inputStream } catch (e: Exception) { null }
        private val outputStream: OutputStream? = try { socket.outputStream } catch (e: Exception) { null }

        override fun run() {
            val reader = inputStream?.bufferedReader(Charsets.UTF_8)
            while (true) {
                try {
                    val line = reader?.readLine() ?: break
                    val json = JSONObject(line)
                    val type = json.optString("type", "TEXT")
                    val sender = json.optString("sender", "Peer")
                    val encryptedText = json.optString("encryptedText", "")
                    val deleteSec = json.optInt("deleteSec", 0)
                    val fileName = json.optString("fileName", null)
                    val fileBytesBase64 = json.optString("fileBytesBase64", null)

                    val fileBytes = if (fileBytesBase64 != null) {
                        try {
                            Base64.decode(fileBytesBase64, Base64.DEFAULT)
                        } catch (e: Exception) {
                            null
                        }
                    } else null

                    CoroutineScope(Dispatchers.Main).launch {
                        onMessageReceived?.invoke(type, sender, encryptedText, fileBytes, fileName, deleteSec)
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Transmission read error", e)
                    break
                }
            }

            _connectionState.value = "Disconnected"
            onDisconnected?.invoke()
        }

        fun write(buffer: ByteArray) {
            try {
                outputStream?.write(buffer)
                outputStream?.flush()
            } catch (e: Exception) {
                Log.e(TAG, "Transmission write failed", e)
            }
        }

        fun cancel() {
            try {
                socket.close()
            } catch (e: Exception) {}
        }
    }
}
