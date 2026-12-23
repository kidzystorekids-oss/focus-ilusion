package com.zenith.detox.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.detox.data.db.NotificationBucket
import com.zenith.detox.data.prefs.FlipPanelId
import com.zenith.detox.data.prefs.FlipTransitionStyle
import com.zenith.detox.ui.ZenithViewModel

/**
 * Colorful Left Flip Hub ("left slide kolourfull rakhna other tools"):
 * Vibrant gradient cards for all non-home tools + Flip Manager + deep-linking support
 * from the App Drawer's Notification / Settings icons.
 */
@Composable
fun LeftFlipScreen(
    vm: ZenithViewModel,
    requestedSection: FlipPanelId? = null,
    onClearRequestedSection: () -> Unit = {},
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

    LaunchedEffect(requestedSection) {
        if (requestedSection != null) {
            activeSection = requestedSection
            showFlipManager = false
            onClearRequestedSection()
        }
    }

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
            Surface(color = Color(0xFF0C1223)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { activeSection = null }) {
                        Text("← Tools", color = Color(0xFF6EE7B7))
                    }
                    Text(activeSection!!.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                    TextButton(onClick = {
                        activeSection = null
                        onFlipHome()
                    }) {
                        Text("Home →", color = Color(0xFF93C5FD))
                    }
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                when (activeSection!!) {
                    FlipPanelId.REEL_GATE_AND_BLOCKER -> BlockerRulesScreen(vm)
                    FlipPanelId.HABITS -> HabitsScreen(vm)
                    FlipPanelId.WELLNESS_SCORE -> WellnessAndDigestScreen(vm)
                    FlipPanelId.NOTIFICATION_DIGEST -> WellnessAndDigestScreen(vm)
                    FlipPanelId.SETUP_AND_THEMES -> SettingsAndPermissionsScreen(
                        vm = vm,
                        onOpenPaywall = onOpenPaywall,
                        onOpenSilentNotifications = { activeSection = FlipPanelId.NOTIFICATION_DIGEST },
                        onOpenTimeReminders = { activeSection = FlipPanelId.REEL_GATE_AND_BLOCKER },
                        onOpenFlipManager = {
                            activeSection = null
                            showFlipManager = true
                        }
                    )
                }
            }
        }
        return
    }

    val visiblePanels = settings.leftFlipPanelOrder.filter { it !in settings.hiddenFlipPanels }
    val todayWellness = wellness.firstOrNull()
    val digestCount = notifications.count { it.bucket == NotificationBucket.DIGEST_SUMMARY }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0B1020), Color(0xFF12182D), Color(0xFF090D18))
                )
            )
    ) {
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
                        Text("Focus Tools", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Colorful Left Flip • All Rules & Features", fontSize = 12.sp, color = Color(0xFFA5B4FC))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = { showFlipManager = true }) {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.padding(end = 4.dp), tint = Color(0xFF38BDF8))
                            Text("Flips", fontSize = 12.sp, color = Color(0xFF38BDF8))
                        }
                        TextButton(onClick = onFlipHome) {
                            Text("Home →", color = Color(0xFF6EE7B7))
                        }
                    }
                }
            }

            if (!trialStatus.isProUnlocked) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.horizontalGradient(listOf(Color(0xFF6366F1), Color(0xFFEC4899)))
                            )
                            .clickable { onOpenPaywall() }
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(trialStatus.remainingLabel, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("Yearly \$1 / Lifetime \$3 →", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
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
                val style = panelColorfulStyle(panelId)
                val liveSummary = when (panelId) {
                    FlipPanelId.REEL_GATE_AND_BLOCKER -> {
                        val gate = if (settings.reelGateEnabled) "${settings.reelPauseSeconds}s/${settings.reelAutoCloseSeconds}s Reel Gate ON" else "Reel Gate OFF"
                        val entry = if (settings.entryTimePromptEnabled) "Entry Prompt ON" else "Entry Prompt OFF"
                        val mode = if (settings.isHardModeCurrentlyLocked) "Hard Mode LOCKED" else if (settings.allowOnlyModeActive) "Allow-Only ON" else "Normal"
                        "$gate • $entry • $mode"
                    }
                    FlipPanelId.HABITS -> "${completedToday.size}/${habits.size} habits done today • Smart suppression"
                    FlipPanelId.WELLNESS_SCORE -> "Score ${todayWellness?.totalScore ?: 80}/100 • 💎 ${settings.totalFocusGems} Gems"
                    FlipPanelId.NOTIFICATION_DIGEST -> "$digestCount summary notifications • ${if (settings.notificationDigestEnabled) "Filter ON" else "Filter OFF"}"
                    FlipPanelId.SETUP_AND_THEMES -> "${settings.wallpaperStyle.label} • ${settings.flipTransitionStyle.name.replace("_", " ")}"
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Brush.linearGradient(style.gradient))
                        .clickable {
                            if (panelId == FlipPanelId.REEL_GATE_AND_BLOCKER && settings.pinHash.isNotBlank() && !pinVerifiedForBlocker) {
                                showPinPrompt = true
                            } else {
                                activeSection = panelId
                            }
                        }
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(style.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(panelId.title, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)
                                if (panelId == FlipPanelId.REEL_GATE_AND_BLOCKER && settings.pinHash.isNotBlank() && !pinVerifiedForBlocker) {
                                    Icon(Icons.Default.Lock, contentDescription = "PIN locked", tint = Color.White, modifier = Modifier.size(16.dp))
                                }
                            }
                            Text(panelId.subtitle, fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f))
                            Spacer(Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Black.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = liveSummary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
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

private data class ColorfulPanelStyle(
    val gradient: List<Color>,
    val icon: ImageVector
)

private fun panelColorfulStyle(id: FlipPanelId): ColorfulPanelStyle = when (id) {
    FlipPanelId.REEL_GATE_AND_BLOCKER -> ColorfulPanelStyle(
        gradient = listOf(Color(0xFFE11D48), Color(0xFFF97316)),
        icon = Icons.Default.Shield
    )
    FlipPanelId.HABITS -> ColorfulPanelStyle(
        gradient = listOf(Color(0xFF059669), Color(0xFF14B8A6)),
        icon = Icons.Default.CheckCircle
    )
    FlipPanelId.WELLNESS_SCORE -> ColorfulPanelStyle(
        gradient = listOf(Color(0xFF2563EB), Color(0xFF7C3AED)),
        icon = Icons.Default.Insights
    )
    FlipPanelId.NOTIFICATION_DIGEST -> ColorfulPanelStyle(
        gradient = listOf(Color(0xFFD97706), Color(0xFFEAB308)),
        icon = Icons.Default.NotificationsOff
    )
    FlipPanelId.SETUP_AND_THEMES -> ColorfulPanelStyle(
        gradient = listOf(Color(0xFF0284C7), Color(0xFF06B6D4)),
        icon = Icons.Default.Palette
    )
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
                    FlipToggleRow("Left Flip (Colorful Tools Hub)", settings.leftFlipEnabled) {
                        vm.updateFlipConfig(leftEnabled = it)
                    }
                    FlipToggleRow("Right Flip (All Apps Drawer)", settings.rightFlipEnabled) {
                        vm.updateFlipConfig(rightEnabled = it)
                    }
                    FlipToggleRow("Wave Alphabet Bar in Right Flip", settings.showWaveBarInRightFlip) {
                        vm.updateFlipConfig(showWaveInRight = it)
                    }
                    FlipToggleRow("Show Today's Usage on Zen Home", settings.showUsageBadgesOnHome) {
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
