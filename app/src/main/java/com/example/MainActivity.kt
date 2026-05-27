package com.example

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.ui.CalculatorScreen
import com.example.ui.ChatDetailScreen
import com.example.ui.MainVaultScreen
import com.example.ui.VaultViewModel
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {

    private val viewModel: VaultViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                // AUTOMATE DYNAMIC BLUETOOTH RUNTIME PERMISSION MANAGER
                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { /* Permissions results can be logged here if needed */ }

                LaunchedEffect(Unit) {
                    val requiredPermissions = mutableListOf(
                        android.Manifest.permission.ACCESS_FINE_LOCATION,
                        android.Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                    
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        requiredPermissions.add(android.Manifest.permission.BLUETOOTH_SCAN)
                        requiredPermissions.add(android.Manifest.permission.BLUETOOTH_CONNECT)
                        requiredPermissions.add(android.Manifest.permission.BLUETOOTH_ADVERTISE)
                    }
                    
                    permissionLauncher.launch(requiredPermissions.toTypedArray())
                }

                // SECURE REACTIVE ROUTING ENGINE
                val vaultUnlocked by viewModel.vaultUnlocked.collectAsState()
                val activeChatId by viewModel.activeChatId.collectAsState()

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    when {
                        !vaultUnlocked -> {
                            CalculatorScreen(
                                viewModel = viewModel,
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                        activeChatId != null -> {
                            ChatDetailScreen(
                                viewModel = viewModel,
                                onNavigateBack = { viewModel.selectChat(-1) }, // Resets selection back to dashboard
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                        else -> {
                            MainVaultScreen(
                                viewModel = viewModel,
                                onNavigateToChat = { chatId -> viewModel.selectChat(chatId) },
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // HIGH SECURITY PANIC LOCK ON BACKGROUNDING
        // If user minimizes the app, locks phone, or takes a call, immediately snap back to Calculator
        viewModel.lockVault()
    }
}
