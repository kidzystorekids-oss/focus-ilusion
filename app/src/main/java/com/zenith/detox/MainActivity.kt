package com.zenith.detox

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.zenith.detox.ui.ZenithViewModel
import com.zenith.detox.ui.screens.BlockerRulesScreen
import com.zenith.detox.ui.screens.HabitsScreen
import com.zenith.detox.ui.screens.LauncherHomeScreen
import com.zenith.detox.ui.screens.SettingsAndPermissionsScreen
import com.zenith.detox.ui.screens.WellnessAndDigestScreen
import com.zenith.detox.ui.theme.ZenithTheme

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.zenith.detox.ui.screens.PaywallScreen

class MainActivity : ComponentActivity() {

    private val vm: ZenithViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val settings by vm.settings.collectAsState()
            val trialStatus by vm.trialStatus.collectAsState()
            var currentTab by remember { mutableIntStateOf(0) }
            var showUpgradeSheet by remember { mutableStateOf(false) }
            var pinVerifiedForBlocker by remember { mutableStateOf(false) }
            var showPinPrompt by remember { mutableStateOf(false) }
            var pinAttempt by remember { mutableStateOf("") }
            var pinError by remember { mutableStateOf(false) }

            // Apply Hide Status Bar (#57)
            LaunchedEffect(settings.hideStatusBar) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (settings.hideStatusBar) {
                    controller.hide(WindowInsetsCompat.Type.statusBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.statusBars())
                }
            }

            ZenithTheme(settings = settings) {
                if (trialStatus.isPaywallRequired) {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        PaywallScreen(vm = vm, isDismissible = false)
                    }
                } else if (showUpgradeSheet) {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        PaywallScreen(vm = vm, isDismissible = true, onDismiss = { showUpgradeSheet = false })
                    }
                } else {
                    Scaffold(
                        bottomBar = {
                            NavigationBar {
                                NavigationBarItem(
                                    selected = currentTab == 0,
                                    onClick = { currentTab = 0 },
                                    icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                                    label = { Text("Home") }
                                )
                                NavigationBarItem(
                                    selected = currentTab == 1,
                                    onClick = {
                                        if (settings.pinHash.isNotBlank() && !pinVerifiedForBlocker) {
                                            showPinPrompt = true
                                        } else {
                                            currentTab = 1
                                        }
                                    },
                                    icon = { Icon(Icons.Default.Shield, contentDescription = "Blocker") },
                                    label = { Text("Blocker") }
                                )
                                NavigationBarItem(
                                    selected = currentTab == 2,
                                    onClick = { currentTab = 2 },
                                    icon = { Icon(Icons.Default.CheckCircle, contentDescription = "Habits") },
                                    label = { Text("Habits") }
                                )
                                NavigationBarItem(
                                    selected = currentTab == 3,
                                    onClick = { currentTab = 3 },
                                    icon = { Icon(Icons.Default.Insights, contentDescription = "Wellness") },
                                    label = { Text("Score") }
                                )
                                NavigationBarItem(
                                    selected = currentTab == 4,
                                    onClick = { currentTab = 4 },
                                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                                    label = { Text("Setup") }
                                )
                            }
                        }
                    ) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (!trialStatus.isProUnlocked) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 4.dp)
                                        .clickable { showUpgradeSheet = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            trialStatus.remainingLabel,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            "Yearly \$1 / Lifetime \$3 →",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                when (currentTab) {
                                    0 -> LauncherHomeScreen(vm)
                                    1 -> BlockerRulesScreen(vm)
                                    2 -> HabitsScreen(vm)
                                    3 -> WellnessAndDigestScreen(vm)
                                    4 -> SettingsAndPermissionsScreen(vm)
                                }
                            }
                        }
                    }
                }

                if (showPinPrompt) {
                    AlertDialog(
                        onDismissRequest = {
                            showPinPrompt = false
                            pinAttempt = ""
                            pinError = false
                        },
                        title = { Text("Enter Anti-Bypass PIN") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(
                                    value = pinAttempt,
                                    onValueChange = {
                                        pinAttempt = it
                                        pinError = false
                                    },
                                    label = { Text("PIN") },
                                    singleLine = true,
                                    isError = pinError
                                )
                                if (pinError) Text("Wrong PIN")
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                if (vm.prefs.verifyPin(pinAttempt, settings.pinHash)) {
                                    pinVerifiedForBlocker = true
                                    showPinPrompt = false
                                    pinAttempt = ""
                                    currentTab = 1
                                } else {
                                    pinError = true
                                }
                            }) { Text("Unlock") }
                        },
                        dismissButton = {
                            TextButton(onClick = {
                                showPinPrompt = false
                                pinAttempt = ""
                                pinError = false
                            }) { Text("Cancel") }
                        }
                    )
                }
            }
        }
    }
}
