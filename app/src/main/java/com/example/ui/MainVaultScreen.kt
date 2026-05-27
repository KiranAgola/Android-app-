package com.example.ui

import android.bluetooth.BluetoothDevice
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.SecretChat
import kotlinx.coroutines.flow.StateFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainVaultScreen(
    viewModel: VaultViewModel,
    onNavigateToChat: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(0) }
    val isDecoyMode by viewModel.unlockedDecoy.collectAsState()
    
    val chatsList by viewModel.chats.collectAsState(emptyList())
    var showCreateChatDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (isDecoyMode) Icons.Default.Info else Icons.Default.Lock,
                            contentDescription = "🔒 Lock State Indicator",
                            tint = if (isDecoyMode) Color(0xFFFFB74D) else MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = if (isDecoyMode) "SecureSpace (Decoy)" else "SecureSpace (Vault)",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (isDecoyMode) "ડેકોય સેફ મોડ ચાલુ" else "AES-256 લોક સુરક્ષિત",
                                fontSize = 11.sp,
                                color = if (isDecoyMode) Color(0xFFFFB74D) else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.lockVault() },
                        modifier = Modifier.testTag("panic_lock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PowerSettingsNew,
                            contentDescription = "સેલ્ફ-લોક (Panic Lock)",
                            tint = Color(0xFFEF5350)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                tonalElevation = 8.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(imageVector = Icons.Default.Chat, contentDescription = "ચેટ્સ") },
                    label = { Text("ચેટ્સ") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(imageVector = Icons.Default.Bluetooth, contentDescription = "કનેક્ટર") },
                    label = { Text("કનેક્ટ") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(imageVector = Icons.Default.Settings, contentDescription = "સેટિંગ્સ") },
                    label = { Text("સેટિંગ્સ") },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                )
            }
        },
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = { showCreateChatDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("create_chat_fab")
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "ચેટ ઉમેરો")
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            when (selectedTab) {
                0 -> ChatsListTab(
                    chats = chatsList,
                    onChatSelected = onNavigateToChat
                )
                1 -> BluetoothSyncTab(viewModel = viewModel)
                2 -> SettingsTab(viewModel = viewModel)
            }
        }
    }

    if (showCreateChatDialog) {
        CreateChatDialog(
            onDismiss = { showCreateChatDialog = false },
            onConfirm = { name, selfDeleteDelay ->
                viewModel.createNewDirectChat(name, selfDeleteDelay)
                showCreateChatDialog = false
            }
        )
    }
}

@Composable
fun ChatsListTab(
    chats: List<SecretChat>,
    onChatSelected: (Int) -> Unit
) {
    if (chats.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.SmsFailed,
                contentDescription = "خالی چٹ",
                modifier = Modifier.size(72.dp),
                tint = Color.White.copy(alpha = 0.3f)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "કોઈ ગુપ્ત ચેટ નથી",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "ઓફલાઇન બ્લૂટૂથ નો ઉપયોગ કરવા માટે 'કનેક્ટ' વિભાગમાં જાઓ અથવા નવી લોકલ ચેટ રૂમ બનાવવા માટે જમણી બાજુ નીચે આપેલું + બટન દબાવો.",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(chats) { chat ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onChatSelected(chat.id) }
                        .testTag("chat_item_${chat.id}"),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chat.name.firstOrNull()?.toString()?.uppercase() ?: "?",
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold,
                                fontSize = 20.sp
                            )
                        }
                        
                        Spacer(modifier = Modifier.width(16.dp))
                        
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = chat.name,
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                
                                if (chat.selfDeleteDelaySec > 0) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.HourglassEmpty,
                                            contentDescription = "સેલ્ફ ડીલીટ મોડ",
                                            tint = Color(0xFFFF8A80),
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "${chat.selfDeleteDelaySec}s",
                                            color = Color(0xFFFF8A80),
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                            
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "કનેક્શન ટાઇપ: ${if (chat.peerAddress == "local") "લોકલ વોલ્ટ" else if (chat.peerAddress == "virtual_peer") "વર્ચ્યુઅલ સેફલાઇન" else "બ્લૂટૂથ પીઅર"}",
                                color = Color.White.copy(alpha = 0.5f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BluetoothSyncTab(
    viewModel: VaultViewModel
) {
    val state by viewModel.bluetoothConnectionState.collectAsState()
    val isVirtualPeer by viewModel.isVirtualPeerEnabled.collectAsState()
    val devices by viewModel.discoveredDevices.collectAsState()
    val scanning by viewModel.isDiscovering.collectAsState()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // BLUETOOTH CONTROL BAR
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "ઓફલાઇન મેસેજિંગ નેટવર્ક 📡",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "સ્થિતિ: $state",
                            color = if (state.contains("Connected")) Color(0xFF81C784) else Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        
                        if (state != "Disconnected") {
                            Button(
                                onClick = { viewModel.bluetoothChatManager.disconnect() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF5350))
                            ) {
                                Text("ડિસ્કનેક્ટ")
                            }
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.1f))

                    // VIRTUAL PEER LOOPBACK SWITCH
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "શેડો-પીઅર સિમ્યુલેશન 👤",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "જો મોટર કે ફોન નજીક ન હોય તો ઓફલાઇન ઇન્ક્રિપ્શન ટેસ્ટિંગ કરવા માટે સેલ્ફ સિમ્યુલેટર ચાલુ કરો.",
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 11.sp,
                                lineHeight = 14.sp
                            )
                        }
                        
                        Switch(
                            checked = isVirtualPeer,
                            onCheckedChange = { viewModel.toggleVirtualPeerSimulation() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF2196F3),
                                checkedTrackColor = Color(0xFF2196F3).copy(alpha = 0.4f)
                            )
                        )
                    }
                }
            }
        }

        // PHYSICAL DISCOVERY CARD
        if (!isVirtualPeer) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1D2E)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .padding(16.dp)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "નજીક ના ડિવાઇસ શોધો (Bluetooth P2P)",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = { viewModel.bluetoothChatManager.startDiscovery() },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                enabled = !scanning
                            ) {
                                Text(if (scanning) "શોધી રહ્યું છે..." else "નજીક ના ફોન શોધો")
                            }

                            Button(
                                onClick = { viewModel.startListeningAsBluetoothServer() },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            ) {
                                Text("કનેક્શન સ્વીકારો")
                            }
                        }
                    }
                }
            }

            // LIST DISCOVERED DEVICES
            item {
                Text(
                    text = "ઉપલબ્ધ ડિવાઇસની યાદી (${devices.size}):",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }

            if (devices.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "કોઈ ફોન મળેલ નથી. 'શોધો' દબાવો અથવા બંને ફોનમાં સેટિંગ્સમાંથી બ્લૂટૂથ ચાલુ રાખી જોડો.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
            } else {
                items(devices) { device ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.startBluetoothConnection(device) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.PhoneAndroid,
                                    contentDescription = "મોબાઇલ",
                                    tint = Color(0xFF64B5F6)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = device.name ?: "અજ્ઞાત ડિવાઇસ",
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = device.address,
                                        color = Color.White.copy(alpha = 0.5f),
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = "કનેક્ટ",
                                tint = Color(0xFF81C784)
                            )
                        }
                    }
                }
            }
        } else {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color(0xFF1E2F1F),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "ઓકે",
                                tint = Color(0xFF81C784)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "શેડો-પીઅર મોડ ઓનલાઈન",
                                color = Color(0xFF81C784),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "તમે સેલ્ફ ડિસ્ટ્રક્ટ, ફોટો ટ્રાન્સફર અને એન્ક્રિપ્ટેડ લાઈનો ટેસ્ટ કરી રહ્યા છો. 'ચેટ્સ' વિભાગમાં જઈને 'ShadowPeer 👤' ચેટ પસંદ કરી તેની સાથે વાતચીત કરી શકો છો.",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsTab(
    viewModel: VaultViewModel
) {
    val primary by viewModel.primaryPin.collectAsState()
    val decoy by viewModel.decoyPin.collectAsState()

    var primaryInp by remember { mutableStateOf(primary) }
    var decoyInp by remember { mutableStateOf(decoy) }
    
    var stateSavedMsg by remember { mutableStateOf("") }

    LaunchedEffect(primary, decoy) {
        primaryInp = primary
        decoyInp = decoy
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "સિક્રેટ વોલ્ટ સિક્યોરિટી 🔑",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                OutlinedTextField(
                    value = primaryInp,
                    onValueChange = { primaryInp = it },
                    label = { Text("માસ્ટર અનલોક પિન (ભેદ કોડ)") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedLabelColor = MaterialTheme.colorScheme.primary,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("primary_pin_input")
                )

                OutlinedTextField(
                    value = decoyInp,
                    onValueChange = { decoyInp = it },
                    label = { Text("ડેકોય ફેક પિન (ખોટી ચેટ્સ પિન)") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedLabelColor = Color(0xFFFFB74D),
                        focusedBorderColor = Color(0xFFFFB74D),
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("decoy_pin_input")
                )

                Button(
                    onClick = {
                        if (primaryInp.length >= 4 && decoyInp.length >= 4) {
                            if (primaryInp != decoyInp) {
                                viewModel.resetCredentials(primaryInp, decoyInp)
                                stateSavedMsg = "બંને પાસકોડ સફળતાપૂર્વક અપડેટ થયા! ✅"
                            } else {
                                stateSavedMsg = "ભૂલ: બંને પિન અલગ રાખવા જ પડશે."
                            }
                        } else {
                            stateSavedMsg = "ન્યૂનતમ ૪ અંક હોવા જરૂરી છે."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("પિન સાચવો")
                }

                if (stateSavedMsg.isNotEmpty()) {
                    Text(
                        text = stateSavedMsg,
                        color = if (stateSavedMsg.contains("સફળ")) Color(0xFF81C784) else Color(0xFFEF5350),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "ડેટા પ્રોટેક્શન & સુરક્ષા માર્ગદર્શિકા 🔒",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                BulletText("કેલ્ક્યુલેટરમાં તમારો 'માસ્ટર પિન' અને '=' દબાવવાથી સાચી સિક્રેટ ચેટ ખુલશે.")
                BulletText("કોઈ બળજબરી કરે તો 'ડેકોય ફેક પિન' લખી દેવાથી સંપૂર્ણ ખાલી/ફેક ચેટ લિસ્ટ ખુલશે.")
                BulletText("શાંતિ થી સિક્યોર કરવા માટે ઉપર જમણી બાજુ લાલ બટન છે જે 'Panic Mode' નું છે, તેને ક્લિક કરતાં જ તરત પાછું સામાન્ય કેલ્ક્યુલેટર ચાલુ થઇ જશે.")
                BulletText("આખો ડેટા પલભરમાં સંપૂર્ણ ડિલીટ કરવા માટે ફોટોના સેટ ટાઈમર કે સેલ્ફ-ડીલીટ ઓટોમેટીક મદદ કરે છે.")
            }
        }
    }
}

@Composable
fun BulletText(txt: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text("• ", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Text(text = txt, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
    }
}

@Composable
fun CreateChatDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, Int) -> Unit
) {
    var chatName by remember { mutableStateOf("") }
    var selfDeleteOption by remember { mutableStateOf(0) } // 0 means disabled, default delay seconds

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "નવી ગુપ્ત ચેટ બનાવો 👤",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                OutlinedTextField(
                    value = chatName,
                    onValueChange = { chatName = it },
                    label = { Text("વપરાશકર્તા નામ (Username)") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedLabelColor = MaterialTheme.colorScheme.primary,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("new_chat_name_input")
                )

                Text(
                    text = "સેલ્ફ-ડીલીટ મેસેજ ડિફોલ્ટ ટાઈમર સેટ કરો:",
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 13.sp
                )

                val options = listOf(
                    0 to "બંધ (ક્યારેય નહીં)",
                    10 to "૧૦ સેકન્ડ ⏳",
                    30 to "૩૦ સેકન્ડ ⏳",
                    60 to "૧ મિનિટ ⏳",
                    300 to "૫ મિનિટ ⏳"
                )

                Column {
                    options.forEach { (sec, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selfDeleteOption = sec }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selfDeleteOption == sec,
                                onClick = { selfDeleteOption = sec },
                                colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = label, color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("رદ કરો", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (chatName.trim().isNotEmpty()) {
                                onConfirm(chatName, selfDeleteOption)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        enabled = chatName.trim().isNotEmpty()
                    ) {
                        Text("બનાવો")
                    }
                }
            }
        }
    }
}
