package com.zenith.detox.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.detox.data.db.NotificationBucket
import com.zenith.detox.data.prefs.FlipPanelId
import com.zenith.detox.data.prefs.FlipTransitionStyle
import com.zenith.detox.ui.ZenithViewModel

/**
 * Left Flip Page (Swipe Right from Zen Detox Home):
 * Holds ALL extra features (Blocker + 7s/5s Reel Gate, Habits, Wellness Score,
 * Notification Digest, Setup/Themes) plus the Flip Manager to reorder, hide/show,
 * and customize flip animations & behavior.
 */
@Composable
fun LeftFlipScreen(
    vm: ZenithViewModel,
    onFlipHome: () -> Unit,
    onOpenPaywall: () -> Unit
) {
    val settings by vm.settings.collectAsState()
    val trialStatus by vm.trialStatus.collectAsState()
    val habits by vm.habits.collectAsState()
    val completedToday by vm.todayCompletedHabitIds.collectAsState()
    val wellness by vm.recentWellness.collectAsState()
    val notifications by vm.capturedNotifications.collectAsState()

    var activeSection by remember { mutableStateOf<FlipPanelId?>(null) }
    var showFlipManager by remember { mutableStateOf(false) }

    // PIN verification gate for Blocker panel if PIN is configured
    var pinVerifiedForBlocker by remember { mutableStateOf(false) }
    var showPinPrompt by remember { mutableStateOf(false) }
    var pinAttempt by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    if (showFlipManager) {
        FlipManagerSubScreen(
            vm = vm,
            onBack = { showFlipManager = false }
        )
        return
    }

    if (activeSection != null) {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { activeSection = null }) {
                        Text("← Left Flip")
                    }
                    Text(activeSection!!.title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    TextButton(onClick = {
                        activeSection = null
                        onFlipHome()
                    }) {
                        Text("Home →")
                    }
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                when (activeSection!!) {
                    FlipPanelId.REEL_GATE_AND_BLOCKER -> BlockerRulesScreen(vm)
                    FlipPanelId.HABITS -> HabitsScreen(vm)
                    FlipPanelId.WELLNESS_SCORE -> WellnessAndDigestScreen(vm)
                    FlipPanelId.NOTIFICATION_DIGEST -> WellnessAndDigestScreen(vm)
                    FlipPanelId.SETUP_AND_THEMES -> SettingsAndPermissionsScreen(vm)
                }
            }
        }
        return
    }

    val visiblePanels = settings.leftFlipPanelOrder.filter { it !in settings.hiddenFlipPanels }
    val todayWellness = wellness.firstOrNull()
    val digestCount = notifications.count { it.bucket == NotificationBucket.DIGEST_SUMMARY }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Left Flip", fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text("Saare tools & detox controls", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { showFlipManager = true }) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.padding(end = 4.dp))
                        Text("Manage Flips", fontSize = 12.sp)
                    }
                    TextButton(onClick = onFlipHome) {
                        Text("Home →")
                    }
                }
            }
        }

        if (!trialStatus.isProUnlocked) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenPaywall() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(trialStatus.remainingLabel, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        Text("Yearly \$1 / Lifetime \$3 →", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        if (visiblePanels.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Saare Left Flip panels hidden hain.")
                        Button(onClick = { showFlipManager = true }) { Text("Open Flip Manager") }
                    }
                }
            }
        }

        items(visiblePanels, key = { it.name }) { panelId ->
            val liveSummary = when (panelId) {
                FlipPanelId.REEL_GATE_AND_BLOCKER -> {
                    val gate = if (settings.reelGateEnabled) "${settings.reelPauseSeconds}s/${settings.reelAutoCloseSeconds}s Gate ON" else "Gate OFF"
                    val mode = if (settings.isHardModeCurrentlyLocked) "Hard Mode LOCKED" else if (settings.allowOnlyModeActive) "Allow-Only ON" else "Normal Mode"
                    "$gate • $mode"
                }
                FlipPanelId.HABITS -> "${completedToday.size}/${habits.size} habits done today"
                FlipPanelId.WELLNESS_SCORE -> "Score ${todayWellness?.totalScore ?: 80}/100 • 💎 ${settings.totalFocusGems} Gems"
                FlipPanelId.NOTIFICATION_DIGEST -> "$digestCount summary notifications • ${if (settings.notificationDigestEnabled) "Filter ON" else "Filter OFF"}"
                FlipPanelId.SETUP_AND_THEMES -> "Theme: ${settings.themeMode.name.replace("_", " ")} • Flip: ${settings.flipTransitionStyle.name.replace("_", " ")}"
            }

            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (panelId == FlipPanelId.REEL_GATE_AND_BLOCKER && settings.pinHash.isNotBlank() && !pinVerifiedForBlocker) {
                            showPinPrompt = true
                        } else {
                            activeSection = panelId
                        }
                    }
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(panelId.title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        if (panelId == FlipPanelId.REEL_GATE_AND_BLOCKER && settings.pinHash.isNotBlank() && !pinVerifiedForBlocker) {
                            Icon(Icons.Default.Lock, contentDescription = "PIN locked", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text(panelId.subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(liveSummary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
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
                        activeSection = FlipPanelId.REEL_GATE_AND_BLOCKER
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

@Composable
private fun FlipManagerSubScreen(
    vm: ZenithViewModel,
    onBack: () -> Unit
) {
    val settings by vm.settings.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBack) { Text("← Back") }
                Text("Flip Manager", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.padding(horizontal = 24.dp))
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Flip Pages & Gestures", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    FlipToggleRow("Left Flip (Tools Hub)", settings.leftFlipEnabled) {
                        vm.updateFlipConfig(leftEnabled = it)
                    }
                    FlipToggleRow("Right Flip (All Apps Drawer)", settings.rightFlipEnabled) {
                        vm.updateFlipConfig(rightEnabled = it)
                    }
                    FlipToggleRow("Wave Alphabet Bar in Right Flip", settings.showWaveBarInRightFlip) {
                        vm.updateFlipConfig(showWaveInRight = it)
                    }
                    FlipToggleRow("Show Usage Info on Zen Home", settings.showUsageBadgesOnHome) {
                        vm.updateFlipConfig(showUsageHome = it)
                    }

                    Text("Flip Transition Style", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FlipTransitionStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.flipTransitionStyle == style,
                                onClick = { vm.updateFlipConfig(style = style) },
                                label = {
                                    Text(
                                        when (style) {
                                            FlipTransitionStyle.BOOK_3D_FLIP -> "3D Book Flip"
                                            FlipTransitionStyle.SMOOTH_SLIDE -> "Smooth Slide"
                                            FlipTransitionStyle.DEPTH_FADE -> "Depth Fade"
                                        },
                                        fontSize = 11.sp
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        item {
            Text("Reorder & Show/Hide Left Flip Panels", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }

        items(settings.leftFlipPanelOrder, key = { it.name }) { panel ->
            val isVisible = panel !in settings.hiddenFlipPanels
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(panel.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(panel.subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { vm.moveFlipPanel(panel, -1) }) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up")
                    }
                    IconButton(onClick = { vm.moveFlipPanel(panel, 1) }) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down")
                    }
                    Switch(checked = isVisible, onCheckedChange = { vm.toggleFlipPanelVisibility(panel) })
                }
            }
        }
    }
}

@Composable
private fun FlipToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 14.sp)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
