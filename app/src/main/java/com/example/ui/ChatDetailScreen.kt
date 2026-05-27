package com.example.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CryptoHelper
import com.example.data.SecretMessage
import kotlinx.coroutines.delay
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    viewModel: VaultViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeChat by viewModel.activeChat.collectAsState()
    val messages by viewModel.activeMessages.collectAsState(emptyList())
    val listState = rememberLazyListState()
    val context = LocalContext.current

    var messageText by remember { mutableStateOf("") }
    var showTimerDropdown by remember { mutableStateOf(false) }

    // REAL TIME COUNTDOWN RECOMPOSITION TICKER
    var tickerState by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            tickerState++
        }
    }

    // Scroll to bottom on new messages
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    // FILE ATTACH_SELECTION CONTRACT
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val cr = context.contentResolver
                val inputStream = cr.openInputStream(uri)
                val bytes = inputStream?.readBytes()
                
                // Get display filename
                var fileName = "secure_attachment"
                cr.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && cursor.moveToFirst()) {
                        fileName = cursor.getString(nameIdx)
                    }
                }

                if (bytes != null) {
                    // Send file with blank text
                    viewModel.sendDirectMessage("", bytes, fileName)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    if (activeChat == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = "ચેટ લોડ થઈ રહી છે...", color = Color.White)
        }
        return
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = activeChat!!.name.firstOrNull()?.toString()?.uppercase() ?: "?",
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = activeChat!!.name,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (activeChat!!.peerAddress.contains("local")) "લોકલ વોલ્ટ" else "લાઇવ સુરક્ષિત",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "પાછળ જાઓ",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                actions = {
                    // TIMER CONFIG ACCELERATOR
                    Box {
                        IconButton(onClick = { showTimerDropdown = true }) {
                            Icon(
                                imageVector = if (activeChat!!.selfDeleteDelaySec > 0) Icons.Default.HourglassFull else Icons.Default.HourglassEmpty,
                                contentDescription = "સેલ્ફ ડીલીટ ટાઈમર સેટ કરો",
                                tint = if (activeChat!!.selfDeleteDelaySec > 0) Color(0xFFFF8A80) else MaterialTheme.colorScheme.onBackground
                            )
                        }

                        DropdownMenu(
                            expanded = showTimerDropdown,
                            onDismissRequest = { showTimerDropdown = false },
                            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            val timerOptions = listOf(
                                0 to "બંધ (ખોવાશે નહીં)",
                                5 to "૫ સેકન્ડ ⏳",
                                10 to "૧૦ સેકન્ડ ⏳",
                                30 to "૩૦ સેકન્ડ ⏳",
                                60 to "૧ મિનિટ ⏳",
                                300 to "૫ મિનિટ ⏳"
                            )

                            timerOptions.forEach { (sec, label) ->
                                DropdownMenuItem(
                                    text = { Text(text = label, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp) },
                                    onClick = {
                                        viewModel.updateChatSelfDeleteSetting(sec)
                                        showTimerDropdown = false
                                    }
                                )
                            }
                        }
                    }

                    // DELETE ENTIRE CONVERSATION
                    IconButton(onClick = {
                        viewModel.deleteCurrentChat()
                        onNavigateBack()
                    }) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = "ચેટ ડિલીટ કરો", tint = MaterialTheme.colorScheme.onBackground)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            // MESSAGE FLOW VIEWPORT
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                items(messages) { message ->
                    val isMe = message.sender == "Me" || message.sender == "Vault Host" || message.sender == "Decoy User"
                    val isSystem = message.sender == "System"

                    if (isSystem) {
                        SystemMessageRow(text = CryptoHelper.decrypt(message.encryptedText))
                    } else {
                        // Calculate real expiration countdown in seconds
                        val now = System.currentTimeMillis()
                        val secondsLeft = if (message.expiryTimestamp > 0L) {
                            maxOf(0L, (message.expiryTimestamp - now) / 1000L).toInt()
                        } else {
                            -1
                        }

                        // Do not render bubbles that are completely expired but haven't been purged by the background daemon yet
                        if (message.expiryTimestamp == 0L || secondsLeft > 0) {
                            MessageBubble(
                                message = message,
                                isMe = isMe,
                                secondsLeft = secondsLeft,
                                ticker = tickerState
                            )
                        }
                    }
                }
            }

            // BOTTOM MESSAGE INPUT BAR
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 12.dp)
                        .padding(bottom = 8.dp), // Safe gesture padding
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // ATTACHMENT ACTION BUTTON
                    IconButton(
                        onClick = { filePickerLauncher.launch("*/*") },
                        modifier = Modifier.testTag("attach_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AttachFile,
                            contentDescription = "ફાઈલ જોડો",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    // INPUT FIELD
                    TextField(
                        value = messageText,
                        onValueChange = { messageText = it },
                        placeholder = { Text("મેસેજ લખો...", color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)) },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.background,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_input_text_field"),
                        maxLines = 4
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    // SEND MESSAGE ACTION BUTTON
                    IconButton(
                        onClick = {
                            if (messageText.trim().isNotEmpty()) {
                                viewModel.sendDirectMessage(messageText.trim())
                                messageText = ""
                            }
                        },
                        enabled = messageText.trim().isNotEmpty(),
                        modifier = Modifier
                            .background(
                                color = if (messageText.trim().isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
                                shape = CircleShape
                            )
                            .testTag("send_message_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Send,
                            contentDescription = "મેસેજ મોકલો",
                            tint = if (messageText.trim().isNotEmpty()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SystemMessageRow(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = text,
                color = MaterialTheme.colorScheme.primary,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun MessageBubble(
    message: SecretMessage,
    isMe: Boolean,
    secondsLeft: Int,
    ticker: Int // unused, but acts as dynamic recomposition trigger parameter
) {
    val displayedText = remember(message.encryptedText) {
        CryptoHelper.decrypt(message.encryptedText)
    }

    val alignment = if (isMe) Alignment.End else Alignment.Start
    val bubbleColor = if (isMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val cornerShape = if (isMe) {
        RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)
    } else {
        RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalAlignment = alignment
    ) {
        Surface(
            color = bubbleColor,
            shape = cornerShape,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                // SENDER NAME
                if (!isMe) {
                    Text(
                        text = message.sender,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                // FILE DISPLAY MODULE IN CHEVRONS
                if (message.filePath != null) {
                    SecureFileCard(
                        fileName = message.fileName ?: "સેક્યુર_ફાઇલ",
                        filePath = message.filePath
                    )
                    if (displayedText.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }

                // TEXT PAYLOAD DISPLAY
                if (displayedText.isNotEmpty()) {
                    Text(
                        text = displayedText,
                        color = if (isMe) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        lineHeight = 18.sp
                    )
                }

                // SECURITY EXPIRED COUNTDOWN MARKS
                if (secondsLeft > 0) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.HourglassEmpty,
                            contentDescription = "ગાયબ સમય",
                            tint = Color(0xFFFF8A80),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "${secondsLeft}s માં ગાયબ થશે ⏳",
                            color = Color(0xFFFF8A80),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SecureFileCard(
    fileName: String,
    filePath: String
) {
    val isImage = fileName.endsWith(".png", true) || 
                  fileName.endsWith(".jpg", true) || 
                  fileName.endsWith(".jpeg", true) || 
                  fileName.endsWith(".webp", true)

    var bitmapRendered by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    
    // Attempt local image decode asynchronously to prevent thread clamping
    LaunchedEffect(filePath) {
        if (isImage) {
            try {
                val file = File(filePath)
                if (file.exists()) {
                    val decoded = BitmapFactory.decodeFile(file.absolutePath)
                    bitmapRendered = decoded
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (isImage && bitmapRendered != null) {
            Column {
                Image(
                    bitmap = bitmapRendered!!.asImageBitmap(),
                    contentDescription = "સિક્રેટ ફોટોગ્રાફ 🔒",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(12.dp, 12.dp, 0.dp, 0.dp)),
                    contentScale = ContentScale.Crop
                )
                Text(
                    text = fileName,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(8.dp),
                    maxLines = 1
                )
            }
        } else {
            // Document description cards
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.InsertDriveFile,
                    contentDescription = "ફાઇલ લોડર",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = fileName,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = "એન્ક્રિપ્ટેડ ફાઈલ 🔒",
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}
