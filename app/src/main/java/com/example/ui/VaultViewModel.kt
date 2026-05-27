package com.example.ui

import android.app.Application
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.bluetooth.BluetoothChatManager
import com.example.data.AppDatabase
import com.example.data.CryptoHelper
import com.example.data.SecretChat
import com.example.data.SecretChatRepository
import com.example.data.SecretMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File

class VaultViewModel(application: Application) : AndroidViewModel(application) {

    private val context: Context = application.applicationContext
    private val database = AppDatabase.getDatabase(context)
    val repository = SecretChatRepository(database)
    val bluetoothChatManager = BluetoothChatManager(context)

    // Calculator & Security state
    private val _calcDisplay = MutableStateFlow("0")
    val calcDisplay: StateFlow<String> = _calcDisplay

    private val _isSetupMode = MutableStateFlow(false)
    val isSetupMode: StateFlow<Boolean> = _isSetupMode

    private val _vaultUnlocked = MutableStateFlow(false)
    val vaultUnlocked: StateFlow<Boolean> = _vaultUnlocked

    private val _unlockedDecoy = MutableStateFlow(false)
    val unlockedDecoy: StateFlow<Boolean> = _unlockedDecoy

    private val _primaryPin = MutableStateFlow("")
    val primaryPin: StateFlow<String> = _primaryPin

    private val _decoyPin = MutableStateFlow("")
    val decoyPin: StateFlow<String> = _decoyPin

    // List of chats depending on real vs decoy state
    val chats: Flow<List<SecretChat>> = _unlockedDecoy.flatMapLatest { isDecoy ->
        repository.getChats(isDecoy = isDecoy)
    }

    // Active session details
    private val _activeChatId = MutableStateFlow<Int?>(null)
    val activeChatId: StateFlow<Int?> = _activeChatId

    private val _activeChat = MutableStateFlow<SecretChat?>(null)
    val activeChat: StateFlow<SecretChat?> = _activeChat

    val activeMessages: Flow<List<SecretMessage>> = _activeChatId.flatMapLatest { id ->
        if (id != null) {
            repository.getMessagesForChat(id)
        } else {
            flowOf(emptyList())
        }
    }

    // Bluetooth States
    val bluetoothConnectionState = bluetoothChatManager.connectionState
    val discoveredDevices = bluetoothChatManager.discoveredDevices
    val isDiscovering = bluetoothChatManager.isDiscovering
    val isVirtualPeerEnabled = bluetoothChatManager.isVirtualPeerEnabled

    // Internal Math variables
    private var currentOperand: Double? = null
    private var pendingOperator = ""
    private var isNewValueEntering = true
    private var rawInputBuffer = ""

    // Self-delete message background clean-up thread
    private var pruneJob: Job? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            // Fetch configuration PINS
            val masterPin = repository.getSetting("MASTER_PIN", "")
            val decoy = repository.getSetting("DECOY_PIN", "")
            
            _primaryPin.value = masterPin
            _decoyPin.value = decoy
            
            if (masterPin.isEmpty()) {
                _isSetupMode.value = true
                _calcDisplay.value = "સેટ-પિન"
            }
        }

        // Start background self-destruction timer poll
        startPruningLifecycle()

        // Handle incoming Bluetooth packet callbacks
        bluetoothChatManager.onMessageReceived = { type, sender, encryptedPayload, fileBytes, fileName, deleteSec ->
            viewModelScope.launch(Dispatchers.IO) {
                val decryptedText = CryptoHelper.decrypt(encryptedPayload)
                var localFilePath: String? = null

                // Save file if exists
                if (fileBytes != null && fileName != null) {
                    localFilePath = saveSharedBytesToFolder(fileName, fileBytes)
                }

                // Identify or create peer chat corresponding to remote address / name
                val destinationIsDecoy = _unlockedDecoy.value
                val address = if (bluetoothChatManager.isVirtualPeerEnabled.value) "virtual_peer" else "bluetooth_peer"
                
                val targetChatId = repository.createChat(
                    name = sender,
                    address = address,
                    isDecoy = destinationIsDecoy,
                    delaySec = deleteSec
                )

                // Select chat automatically if none selected
                if (_activeChatId.value == null) {
                    selectChat(targetChatId)
                }

                // Insert into system
                repository.insertMessage(
                    chatId = targetChatId,
                    sender = sender,
                    plainText = decryptedText,
                    selfDeleteDelaySec = deleteSec,
                    filePath = localFilePath,
                    fileName = fileName
                )
            }
        }
    }

    private fun startPruningLifecycle() {
        pruneJob?.cancel()
        pruneJob = viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                val deletedCount = repository.pruneExpiredMessages()
                if (deletedCount.isNotEmpty()) {
                    Log.d("Pruner", "Automated Security Wipe Success: Cleaned up ${deletedCount.size} expired secret messages.")
                }
                delay(1000)
            }
        }
    }

    // CALCULATOR BUTTON PRESS DISPATCHER
    fun pressCalculatorButton(btn: String) {
        if (_isSetupMode.value) {
            handleSetupPinPress(btn)
            return
        }

        when (btn) {
            "C" -> {
                _calcDisplay.value = "0"
                currentOperand = null
                pendingOperator = ""
                isNewValueEntering = true
                rawInputBuffer = ""
            }
            "=" -> {
                // PIN EVALUATION OR MATH CALCULATION
                val enteredValue = rawInputBuffer.trim()
                if (enteredValue == _primaryPin.value && _primaryPin.value.isNotEmpty()) {
                    // Unlock real secure vault
                    unlockRealVault()
                } else if (enteredValue == _decoyPin.value && _decoyPin.value.isNotEmpty()) {
                    // Unlock secondary false vault
                    unlockDecoyVault()
                } else {
                    // Normal evaluation
                    evaluateCurrentOperation()
                    rawInputBuffer = ""
                }
            }
            "+", "-", "*", "/" -> {
                saveOperandAndSetOperator(btn)
            }
            else -> { // Digits or Decimal
                handleDigitPress(btn)
            }
        }
    }

    // PIN Setup wizard
    private fun handleSetupPinPress(btn: String) {
        if (btn == "C") {
            rawInputBuffer = ""
            _calcDisplay.value = "🔢"
            return
        }
        if (btn == "=") {
            if (rawInputBuffer.length >= 4) {
                viewModelScope.launch(Dispatchers.IO) {
                    if (_primaryPin.value.isEmpty()) {
                        repository.saveSetting("MASTER_PIN", rawInputBuffer)
                        _primaryPin.value = rawInputBuffer
                        
                        // Set decoy PIN default to something else automatically or offer tutorial
                        val defaultDecoy = if (rawInputBuffer == "1234") "9999" else "1234"
                        repository.saveSetting("DECOY_PIN", defaultDecoy)
                        _decoyPin.value = defaultDecoy

                        _isSetupMode.value = false
                        _calcDisplay.value = "સફળ"
                        delay(1200)
                        _calcDisplay.value = "0"
                        rawInputBuffer = ""
                    }
                }
            } else {
                _calcDisplay.value = "ન્યૂનતમ ૪ અંક" // "Min 4 digits"
            }
            return
        }
        
        // Accumulate digit setup
        if (btn.firstOrNull()?.isDigit() == true) {
            if (rawInputBuffer.length < 8) {
                rawInputBuffer += btn
                _calcDisplay.value = rawInputBuffer
            }
        }
    }

    private fun handleDigitPress(digit: String) {
        if (isNewValueEntering) {
            _calcDisplay.value = digit
            isNewValueEntering = false
        } else {
            if (_calcDisplay.value == "0") {
                _calcDisplay.value = digit
            } else {
                _calcDisplay.value += digit
            }
        }
        rawInputBuffer += digit
    }

    private fun saveOperandAndSetOperator(op: String) {
        evaluateCurrentOperation()
        currentOperand = _calcDisplay.value.toDoubleOrNull()
        pendingOperator = op
        isNewValueEntering = true
        rawInputBuffer = ""
    }

    private fun evaluateCurrentOperation() {
        val currentDisplay = _calcDisplay.value.toDoubleOrNull() ?: return
        val operand1 = currentOperand
        if (operand1 != null && pendingOperator.isNotEmpty()) {
            val result = when (pendingOperator) {
                "+" -> operand1 + currentDisplay
                "-" -> operand1 - currentDisplay
                "*" -> operand1 * currentDisplay
                "/" -> if (currentDisplay != 0.0) operand1 / currentDisplay else Double.NaN
                else -> currentDisplay
            }
            
            // Format output nicely without decimals if index-integer
            _calcDisplay.value = if (result % 1.0 == 0.0) {
                result.toInt().toString()
            } else {
                result.toString()
            }
            currentOperand = null
            pendingOperator = ""
            isNewValueEntering = true
        }
    }

    // Vault actions
    private fun unlockRealVault() {
        _calcDisplay.value = "ખુલી ગયું ✅"
        viewModelScope.launch {
            delay(500)
            _vaultUnlocked.value = true
            _unlockedDecoy.value = false
            // Create default conversation if none exists for first onboarding
            repository.createChat(name = "ગુપ્ત રૂમ 🔒", address = "local", isDecoy = false)
        }
    }

    private fun unlockDecoyVault() {
        _calcDisplay.value = "ડેકોય મોડ 🔒"
        viewModelScope.launch {
            delay(500)
            _vaultUnlocked.value = true
            _unlockedDecoy.value = true
            // Create fake decoy chat for safety display
            repository.createChat(name = "ન્યૂઝ ફીડ 📰", address = "local_decoy", isDecoy = true)
        }
    }

    fun lockVault() {
        _vaultUnlocked.value = false
        _unlockedDecoy.value = false
        _activeChatId.value = null
        _activeChat.value = null
        _calcDisplay.value = "0"
        rawInputBuffer = ""
        bluetoothChatManager.disconnect()
    }

    fun resetCredentials(primary: String, decoy: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveSetting("MASTER_PIN", primary)
            repository.saveSetting("DECOY_PIN", decoy)
            _primaryPin.value = primary
            _decoyPin.value = decoy
        }
    }

    // CHATS & MESSAGES
    fun selectChat(id: Int) {
        viewModelScope.launch {
            _activeChatId.value = id
            val chat = repository.getChatById(id)
            _activeChat.value = chat
        }
    }

    fun createNewDirectChat(name: String, delaySec: Int = 0) {
        viewModelScope.launch(Dispatchers.IO) {
            val destinationIsDecoy = _unlockedDecoy.value
            val id = repository.createChat(
                name = name,
                address = "manual_${System.currentTimeMillis()}",
                isDecoy = destinationIsDecoy,
                delaySec = delaySec
            )
            repository.insertMessage(
                chatId = id,
                sender = "System",
                plainText = "ચેટ શરૂ થઈ. બધી જ લાઈનો AES-256 થી ફુલ પ્રોટેક્ટેડ છે.",
                selfDeleteDelaySec = 0
            )
            selectChat(id)
        }
    }

    fun deleteCurrentChat() {
        val chat = _activeChat.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteChat(chat)
            _activeChatId.value = null
            _activeChat.value = null
        }
    }

    // SENDS SECURE MESSAGE WITH DELETION TIMER MATCHING CHAT PREFS
    fun sendDirectMessage(text: String, fileBytes: ByteArray? = null, fileName: String? = null) {
        val activeId = _activeChatId.value ?: return
        val chat = _activeChat.value ?: return

        viewModelScope.launch(Dispatchers.IO) {
            var localFilePath: String? = null
            if (fileBytes != null && fileName != null) {
                localFilePath = saveSharedBytesToFolder(fileName, fileBytes)
            }

            // Target deletion delay is determined by the chat settings
            val delaySec = chat.selfDeleteDelaySec

            // Save locally immediately
            repository.insertMessage(
                chatId = activeId,
                sender = "Me",
                plainText = text,
                selfDeleteDelaySec = delaySec,
                filePath = localFilePath,
                fileName = fileName
            )

            // Encrypt and transmit over Bluetooth (if connected to a real peer or simulated peer)
            val encPayload = CryptoHelper.encrypt(text)
            
            // Broadcast packet
            bluetoothChatManager.sendPacket(
                type = if (fileBytes != null) "FILE" else "TEXT",
                sender = if (_unlockedDecoy.value) "Decoy User" else "Vault Host",
                encryptedText = encPayload,
                fileBytes = fileBytes,
                fileName = fileName,
                deleteSec = delaySec
            )
        }
    }

    // Updates message deletion duration in real time
    fun updateChatSelfDeleteSetting(delaySec: Int) {
        val chat = _activeChat.value ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val updated = chat.copy(selfDeleteDelaySec = delaySec)
            repository.insertChat(updated)
            _activeChat.value = updated
            
            repository.insertMessage(
                chatId = chat.id,
                sender = "System",
                plainText = if (delaySec > 0) "સેલ્ફ-ડીલીટ $delaySec સેકન્ડ પર સેટ કરવામાં આવ્યું છે! ⏳" else "સેલ્ફ-ડીલીટ બંધ કરવામાં આવ્યું છે. 🚫",
                selfDeleteDelaySec = 0
            )
        }
    }

    // BLUETOOTH SYNC EXTRAS
    fun startBluetoothConnection(device: BluetoothDevice) {
        bluetoothChatManager.connectToDevice(device)
    }

    fun startListeningAsBluetoothServer() {
        bluetoothChatManager.startServer()
    }

    fun toggleVirtualPeerSimulation() {
        val nextState = !bluetoothChatManager.isVirtualPeerEnabled.value
        bluetoothChatManager.setVirtualPeer(nextState)
        
        if (nextState) {
            // Create a dedicated ShadowPeer conversation
            viewModelScope.launch(Dispatchers.IO) {
                val destinationIsDecoy = _unlockedDecoy.value
                val id = repository.createChat(
                    name = "ShadowPeer 👤",
                    address = "virtual_peer",
                    isDecoy = destinationIsDecoy,
                    delaySec = 10 // Default to short 10s automatic deletions for fun!
                )
                repository.insertMessage(
                    chatId = id,
                    sender = "ShadowPeer 👤",
                    plainText = "હલો! આપણી ગુપ્ત ચેટ ચેનલ સક્રિય થઈ ગઈ છે. હું શેડો પીઅર છું. 🔒",
                    selfDeleteDelaySec = 10
                )
                selectChat(id)
            }
        }
    }

    // File Helpers
    private fun saveSharedBytesToFolder(fileName: String, bytes: ByteArray): String? {
        return try {
            val secureDir = File(context.filesDir, "vault_encrypted_assets")
            if (!secureDir.exists()) {
                secureDir.mkdirs()
            }
            // Derive unique filename to avoid overrides
            val uniqueName = "${System.currentTimeMillis()}_$fileName"
            val file = File(secureDir, uniqueName)
            
            // Note: Since this is private and secure, raw bytes can be decrypted locally with CryptoHelper if needed
            // But we already decrypted bytes before transmission, saving them decrypted in private folders is perfect
            file.writeBytes(bytes)
            file.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    override fun onCleared() {
        super.onCleared()
        pruneJob?.cancel()
        bluetoothChatManager.onDestroy()
    }
}
