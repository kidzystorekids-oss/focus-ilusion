package com.zenith.detox.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.detox.data.db.FocusRuleEntity
import com.zenith.detox.data.db.RuleType
import com.zenith.detox.domain.RuleEngine
import com.zenith.detox.domain.UsageStatsHelper
import com.zenith.detox.service.LocalDnsVpnService
import com.zenith.detox.ui.ZenithViewModel

@Composable
fun BlockerRulesScreen(vm: ZenithViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val rules by vm.focusRules.collectAsState()
    val domains by vm.blockedDomains.collectAsState()
    val apps by vm.managedApps.collectAsState()
    val usageMap by vm.usageMap.collectAsState()

    var showNewRuleDialog by remember { mutableStateOf(false) }
    var newDomainInput by remember { mutableStateOf("") }
    var pinInput by remember { mutableStateOf("") }
    var showPinDialog by remember { mutableStateOf(false) }

    val vpnLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            context.startForegroundService(Intent(context, LocalDnsVpnService::class.java))
            vm.setVpnBlocker(true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Blocker & Strict Rules", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text(
                "Hardest enforcement + Reel-End 7s/5s Gate (No standalone timer)",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 1. Custom Reel-End 7s/5s Pause Gate Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("YT / FB / IG Reel-End 7s Gate", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(
                                "Har reel ke baad ${settings.reelPauseSeconds}s pause + stats, phir ${settings.reelAutoCloseSeconds}s mein close na karne par app auto-close!",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.reelGateEnabled,
                            onCheckedChange = { vm.setReelGateEnabled(it) }
                        )
                    }

                    Text("Pause Duration: ${settings.reelPauseSeconds}s", fontSize = 12.sp)
                    Slider(
                        value = settings.reelPauseSeconds.toFloat(),
                        onValueChange = { vm.setReelTimings(it.toInt(), settings.reelAutoCloseSeconds, settings.reelFallbackDetectSeconds) },
                        valueRange = 3f..15f
                    )

                    Text("Auto-Close Window: ${settings.reelAutoCloseSeconds}s", fontSize = 12.sp)
                    Slider(
                        value = settings.reelAutoCloseSeconds.toFloat(),
                        onValueChange = { vm.setReelTimings(settings.reelPauseSeconds, it.toInt(), settings.reelFallbackDetectSeconds) },
                        valueRange = 3f..10f
                    )

                    Button(
                        onClick = { vm.testReelEndOverlaySimulator() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Text("  Test 7s + 5s Reel Overlay Now")
                    }
                }
            }
        }

        // 1b. App Entry Time Prompt & Post-Session Cooldown
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("App Entry Time Prompt (Zen Detox)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(
                                "App kholne se pehle time puchhega (1m/5m/10m/15m) aur time khatam hone par lock + cooldown lagayega.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.entryTimePromptEnabled,
                            onCheckedChange = { vm.setEntryTimeConfig(it, settings.defaultCooldownMinutes) }
                        )
                    }
                    Text("Default Post-Session Cooldown: ${settings.defaultCooldownMinutes} min", fontSize = 12.sp)
                    Slider(
                        value = settings.defaultCooldownMinutes.toFloat(),
                        onValueChange = { vm.setEntryTimeConfig(settings.entryTimePromptEnabled, it.toInt()) },
                        valueRange = 0f..30f
                    )
                }
            }
        }

        // 2. Hard Mode (#38) + Allow-Only (#39) + Anti-Bypass PIN (#41)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text("  Hard Mode & Allow-Only (#38, #39, #41)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    if (settings.isHardModeCurrentlyLocked) {
                        val remMin = ((settings.hardModeActiveUntilMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1)
                        Text(
                            "LOCKED (No Way Out) — $remMin min remaining. Rules & Uninstall blocked.",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { vm.activateHardModeForMinutes(60) },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.weight(1f)
                            ) { Text("Lock 1 Hr") }
                            Button(
                                onClick = { vm.activateHardModeForMinutes(180) },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier.weight(1f)
                            ) { Text("Lock 3 Hr") }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Allow-Only (Whitelist) Mode (#39)", fontWeight = FontWeight.Medium)
                            Text("Sirf whitelisted essential apps allow", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.allowOnlyModeActive,
                            onCheckedChange = {
                                if (!settings.isHardModeCurrentlyLocked) vm.setAllowOnlyActive(it)
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Uninstall Protection (#41)", fontSize = 14.sp)
                        Switch(
                            checked = settings.uninstallProtectionEnabled,
                            onCheckedChange = {
                                if (!settings.isHardModeCurrentlyLocked) vm.setUninstallProtection(it)
                            }
                        )
                    }

                    OutlinedButton(
                        onClick = { showPinDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (settings.pinHash.isBlank()) "Set Anti-Bypass PIN (#41)" else "Change Anti-Bypass PIN")
                    }
                }
            }
        }

        // 3. Smart Suggested Limits (#64)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Smart Limit Suggestions (#64)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    val topDistracting = apps.filter { it.packageName in UsageStatsHelper.DEFAULT_DISTRACTING_PACKAGES }.take(4)
                    topDistracting.forEach { app ->
                        val weekAvg = (usageMap[app.packageName]?.weeklyMinutes ?: 210) / 7
                        val recommended = RuleEngine.recommendSmartDailyLimitMinutes(weekAvg)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(app.displayName, fontWeight = FontWeight.Medium)
                                Text("Suggested cap: ${recommended}m/day", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = {
                                vm.updateAppConfig(app.copy(dailyLimitMinutes = recommended, enableBreatheDelay = true))
                            }) {
                                Text(if (app.dailyLimitMinutes == recommended) "Applied" else "Apply")
                            }
                        }
                    }
                }
            }
        }

        // 4. Unlimited Focus Schedules (#16, #37)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Unlimited Schedules (#16, #37)", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Button(onClick = { showNewRuleDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(" Add")
                }
            }
        }

        items(rules, key = { it.id }) { rule ->
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(rule.name, fontWeight = FontWeight.SemiBold)
                        val startStr = "%02d:%02d".format(rule.startMinuteOfDay / 60, rule.startMinuteOfDay % 60)
                        val endStr = "%02d:%02d".format(rule.endMinuteOfDay / 60, rule.endMinuteOfDay % 60)
                        Text(
                            "$startStr – $endStr • ${if (rule.isHardMode) "Hard Mode" else "Normal"}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = rule.isEnabled,
                        onCheckedChange = {
                            if (!settings.isHardModeCurrentlyLocked) {
                                vm.addOrUpdateRule(rule.copy(isEnabled = it))
                            }
                        }
                    )
                    IconButton(onClick = { vm.deleteRule(rule) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete rule")
                    }
                }
            }
        }

        // 5. Website & Adult Blocker (#7+15)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("  Website & Adult Blocker (#7+15)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                        Switch(
                            checked = settings.vpnBlockerEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    val prepare = VpnService.prepare(context)
                                    if (prepare != null) {
                                        vpnLauncher.launch(prepare)
                                    } else {
                                        context.startForegroundService(Intent(context, LocalDnsVpnService::class.java))
                                        vm.setVpnBlocker(true)
                                    }
                                } else if (!settings.isHardModeCurrentlyLocked) {
                                    context.startService(
                                        Intent(context, LocalDnsVpnService::class.java).setAction(LocalDnsVpnService.ACTION_STOP)
                                    )
                                    vm.setVpnBlocker(false)
                                }
                            }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newDomainInput,
                            onValueChange = { newDomainInput = it },
                            label = { Text("Add domain (e.g. reddit.com)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            vm.addBlockedDomain(newDomainInput)
                            newDomainInput = ""
                        }) { Text("Block") }
                    }

                    domains.take(12).forEach { dom ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${dom.domain} (${dom.category})", fontSize = 13.sp)
                            Switch(checked = dom.isEnabled, onCheckedChange = { vm.toggleDomain(dom) })
                        }
                    }
                }
            }
        }
    }

    if (showNewRuleDialog) {
        NewRuleDialog(
            onDismiss = { showNewRuleDialog = false },
            onCreate = { rule ->
                vm.addOrUpdateRule(rule)
                showNewRuleDialog = false
            }
        )
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set Anti-Bypass PIN") },
            text = {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it },
                    label = { Text("4-6 digit PIN (blank to clear)") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setPin(pinInput)
                    pinInput = ""
                    showPinDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun NewRuleDialog(
    onDismiss: () -> Unit,
    onCreate: (FocusRuleEntity) -> Unit
) {
    var name by remember { mutableStateOf("Deep Work Block") }
    var startHr by remember { mutableStateOf("9") }
    var endHr by remember { mutableStateOf("17") }
    var isHard by remember { mutableStateOf(true) }
    var blockNotif by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Focus Schedule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Rule Name") })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startHr,
                        onValueChange = { if (it.all(Char::isDigit)) startHr = it },
                        label = { Text("Start Hr (0-23)") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endHr,
                        onValueChange = { if (it.all(Char::isDigit)) endHr = it },
                        label = { Text("End Hr (0-23)") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Hard Mode (No Cancel)")
                    Switch(checked = isHard, onCheckedChange = { isHard = it })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Block Notifications (#19)")
                    Switch(checked = blockNotif, onCheckedChange = { blockNotif = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val sh = (startHr.toIntOrNull() ?: 9).coerceIn(0, 23)
                val eh = (endHr.toIntOrNull() ?: 17).coerceIn(0, 23)
                onCreate(
                    FocusRuleEntity(
                        name = name.ifBlank { "Focus Schedule" },
                        ruleType = RuleType.SCHEDULE,
                        startMinuteOfDay = sh * 60,
                        endMinuteOfDay = eh * 60,
                        targetPackagesCsv = UsageStatsHelper.DEFAULT_DISTRACTING_PACKAGES.joinToString(","),
                        isHardMode = isHard,
                        blockNotifications = blockNotif,
                        isEnabled = true
                    )
                )
            }) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
