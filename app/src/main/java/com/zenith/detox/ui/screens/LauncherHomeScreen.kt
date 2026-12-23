package com.zenith.detox.ui.screens

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.provider.MediaStore
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.detox.data.db.ManagedAppEntity
import com.zenith.detox.data.db.ProfileTag
import com.zenith.detox.data.prefs.AppSortOrder
import com.zenith.detox.data.prefs.ClockStyle
import com.zenith.detox.data.prefs.LauncherThemeMode
import com.zenith.detox.domain.UsageStatsHelper
import com.zenith.detox.ui.ZenithViewModel
import com.zenith.detox.ui.components.WaveAlphabetBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Pure Zen Detox Phone Main Home Screen (Center Page).
 * Text-first distraction-free UI: Clock, Work/Personal switch, one-handed Pinned Apps,
 * minimal Phone/Camera bottom shortcuts, and flip hints for Left Flip (Tools) & Right Flip (All Apps).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ZenDetoxHomeScreen(
    vm: ZenithViewModel,
    onFlipToLeft: () -> Unit,
    onFlipToRight: () -> Unit,
    onOpenPaywall: () -> Unit
) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val trialStatus by vm.trialStatus.collectAsState()
    val apps by vm.managedApps.collectAsState()
    val usageMap by vm.usageMap.collectAsState()

    var selectedAppForManage by remember { mutableStateOf<ManagedAppEntity?>(null) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }

    val batteryPct = remember(now) {
        val bm = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = bm?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = bm?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        if (level >= 0 && scale > 0) (level * 100) / scale else 100
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(15_000L)
        }
    }

    val homeApps = remember(apps, settings.activeProfile) {
        val profileFiltered = apps.filter { app ->
            !app.isHidden && when (settings.activeProfile) {
                ProfileTag.ALL -> true
                ProfileTag.WORK -> app.profileTag == ProfileTag.WORK || app.profileTag == ProfileTag.ALL
                ProfileTag.PERSONAL -> app.profileTag == ProfileTag.PERSONAL || app.profileTag == ProfileTag.ALL
            }
        }
        val favs = profileFiltered.filter { it.isFavorite }
        if (favs.isNotEmpty()) favs.take(8) else profileFiltered.take(7)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(settings.doubleTapToSleepEnabled) {
                detectTapGestures(onDoubleTap = { vm.triggerDoubleTapSleep() })
            }
            .padding(horizontal = 26.dp, vertical = 20.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top: Zen Detox Minimal Clock + Date + Battery + Status Badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    ClockHeader(now = now, style = settings.clockStyle)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Battery $batteryPct% • ${settings.activeProfile.name.lowercase().replaceFirstChar { it.uppercase() }}",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    if (settings.isHardModeCurrentlyLocked) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "STRICT",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    } else if (!trialStatus.isProUnlocked) {
                        TextButton(onClick = onOpenPaywall) {
                            Text(trialStatus.remainingLabel, fontSize = 11.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Work-Life Balance Minimal Switcher (#66)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ProfileTag.entries.forEach { tag ->
                    val selected = settings.activeProfile == tag
                    TextButton(onClick = { vm.setActiveProfile(tag) }) {
                        Text(
                            text = when (tag) {
                                ProfileTag.ALL -> "All"
                                ProfileTag.WORK -> "Work"
                                ProfileTag.PERSONAL -> "Personal"
                            },
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Push Pinned Apps to lower-half for Zen Detox one-hand reachability
            Spacer(Modifier.weight(1f))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(homeApps, key = { it.packageName }) { app ->
                    val todayMin = usageMap[app.packageName]?.todayMinutes ?: 0
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { vm.launchApp(app.packageName) },
                                onLongClick = { selectedAppForManage = app }
                            )
                            .padding(vertical = 8.dp)
                    ) {
                        Text(
                            text = app.displayName,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (settings.showUsageBadgesOnHome && (todayMin > 0 || app.dailyLimitMinutes > 0)) {
                            val info = buildList {
                                if (todayMin > 0) add("${todayMin}m")
                                if (app.dailyLimitMinutes > 0) add("cap ${app.dailyLimitMinutes}m")
                            }.joinToString(" / ")
                            Text(
                                text = info,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            // Zen Detox Minimal Bottom Bar: Dialer + Flip Hints + Camera
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }) {
                    Icon(
                        Icons.Default.Call,
                        contentDescription = "Phone",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (settings.leftFlipEnabled) {
                        TextButton(onClick = onFlipToLeft) {
                            Text("← Tools", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (settings.rightFlipEnabled) {
                        TextButton(onClick = onFlipToRight) {
                            Text("Apps →", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                IconButton(onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }) {
                    Icon(
                        Icons.Default.CameraAlt,
                        contentDescription = "Camera",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    selectedAppForManage?.let { app ->
        AppManageDialog(
            app = app,
            isHardModeLocked = settings.isHardModeCurrentlyLocked,
            onDismiss = { selectedAppForManage = null },
            onSave = { updated ->
                vm.updateAppConfig(updated)
                selectedAppForManage = null
            }
        )
    }
}

/**
 * Right Flip Page (Swipe Left from Home): Full App Drawer with Search,
 * Work/Personal filter, App Hide/Rename/Limit, and optional Wave Alphabet Scroller.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AllAppsFlipScreen(
    vm: ZenithViewModel,
    onFlipHome: () -> Unit
) {
    val settings by vm.settings.collectAsState()
    val apps by vm.managedApps.collectAsState()
    val usageMap by vm.usageMap.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var showHiddenApps by remember { mutableStateOf(false) }
    var selectedAppForManage by remember { mutableStateOf<ManagedAppEntity?>(null) }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    val filteredApps = remember(apps, settings.activeProfile, settings.appSortOrder, searchQuery, showHiddenApps, usageMap) {
        val base = apps.filter { app ->
            val profileOk = when (settings.activeProfile) {
                ProfileTag.ALL -> true
                ProfileTag.WORK -> app.profileTag == ProfileTag.WORK || app.profileTag == ProfileTag.ALL
                ProfileTag.PERSONAL -> app.profileTag == ProfileTag.PERSONAL || app.profileTag == ProfileTag.ALL
            }
            val hiddenOk = if (showHiddenApps) true else !app.isHidden
            val searchOk = if (searchQuery.isBlank()) true else {
                app.displayName.contains(searchQuery, ignoreCase = true) ||
                    app.originalName.contains(searchQuery, ignoreCase = true)
            }
            profileOk && hiddenOk && searchOk
        }
        when (settings.appSortOrder) {
            AppSortOrder.ALPHABETICAL -> base.sortedBy { it.displayName.lowercase() }
            AppSortOrder.PRIORITY_PINNED -> base.sortedWith(
                compareByDescending<ManagedAppEntity> { it.isFavorite }
                    .thenByDescending { it.priorityOrder }
                    .thenBy { it.displayName.lowercase() }
            )
            AppSortOrder.MOST_USED -> base.sortedByDescending { usageMap[it.packageName]?.todayMinutes ?: 0 }
        }
    }

    val letterIndexMap = remember(filteredApps) {
        val map = linkedMapOf<Char, Int>()
        filteredApps.forEachIndexed { idx, app ->
            val first = app.displayName.firstOrNull()?.uppercaseChar() ?: '#'
            val key = if (first in 'A'..'Z') first else '#'
            map.putIfAbsent(key, idx)
        }
        map
    }

    val isMono = settings.themeMode == LauncherThemeMode.MONOCHROME_DETOX

    Row(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(start = 20.dp, end = 6.dp, top = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onFlipHome) {
                    Text("← Home", fontSize = 13.sp)
                }
                Text("All Apps", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                FilterChip(
                    selected = showHiddenApps,
                    onClick = { showHiddenApps = !showHiddenApps },
                    label = { Icon(Icons.Default.VisibilityOff, contentDescription = "Hidden", modifier = Modifier.size(16.dp)) }
                )
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search apps... (long-press to manage)") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    val todayMin = usageMap[app.packageName]?.todayMinutes ?: 0
                    LauncherAppRow(
                        app = app,
                        todayMinutes = todayMin,
                        isMonochrome = isMono,
                        onClick = { vm.launchApp(app.packageName) },
                        onLongClick = { selectedAppForManage = app }
                    )
                }
            }
        }

        if (settings.showWaveBarInRightFlip) {
            WaveAlphabetBar(
                letters = letterIndexMap.keys.toList(),
                onLetterSelected = { ch ->
                    val targetIdx = letterIndexMap[ch] ?: return@WaveAlphabetBar
                    scope.launch { listState.scrollToItem(targetIdx) }
                },
                onDoubleTapSleep = { vm.triggerDoubleTapSleep() }
            )
        }
    }

    selectedAppForManage?.let { app ->
        AppManageDialog(
            app = app,
            isHardModeLocked = settings.isHardModeCurrentlyLocked,
            onDismiss = { selectedAppForManage = null },
            onSave = { updated ->
                vm.updateAppConfig(updated)
                selectedAppForManage = null
            }
        )
    }
}

@Composable
private fun ClockHeader(now: LocalDateTime, style: ClockStyle) {
    val timeText = now.format(DateTimeFormatter.ofPattern("HH:mm"))
    val dateText = now.format(DateTimeFormatter.ofPattern("EEE, d MMM"))
    when (style) {
        ClockStyle.MINIMAL -> Column {
            Text(timeText, fontSize = 52.sp, fontWeight = FontWeight.Light, color = MaterialTheme.colorScheme.onBackground)
            Text(dateText, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ClockStyle.EDITORIAL -> Column {
            Text(dateText.uppercase(), fontSize = 12.sp, letterSpacing = 2.sp, color = MaterialTheme.colorScheme.primary)
            Text(timeText, fontSize = 54.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        }
        ClockStyle.STACKED -> Row(verticalAlignment = Alignment.Bottom) {
            Text(now.format(DateTimeFormatter.ofPattern("HH")), fontSize = 48.sp, fontWeight = FontWeight.Bold)
            Text(":${now.format(DateTimeFormatter.ofPattern("mm"))}", fontSize = 48.sp, fontWeight = FontWeight.Light, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text(dateText, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 10.dp))
        }
        ClockStyle.COMPACT -> Text(
            "$timeText • $dateText",
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LauncherAppRow(
    app: ManagedAppEntity,
    todayMinutes: Int,
    isMonochrome: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 11.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!isMonochrome) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                modifier = Modifier.size(10.dp)
            ) {}
            Spacer(Modifier.width(14.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = app.displayName,
                    fontSize = 18.sp,
                    fontWeight = if (app.isFavorite) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (app.isHidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground
                )
                if (app.isFavorite) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            val tags = buildList {
                if (todayMinutes > 0) add("${todayMinutes}m today")
                if (app.dailyLimitMinutes > 0) add("Limit ${app.dailyLimitMinutes}m")
                if (app.enableReelEndGate && app.packageName in UsageStatsHelper.DEFAULT_REEL_PACKAGES) add("7s Reel Gate")
                if (app.strictReelsBlock) add("Reels Blocked")
            }
            if (tags.isNotEmpty()) {
                Text(
                    text = tags.joinToString(" • "),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (app.profileTag != ProfileTag.ALL) {
            Text(
                text = app.profileTag.name,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AppManageDialog(
    app: ManagedAppEntity,
    isHardModeLocked: Boolean,
    onDismiss: () -> Unit,
    onSave: (ManagedAppEntity) -> Unit
) {
    var customName by remember { mutableStateOf(app.customName) }
    var isFavorite by remember { mutableStateOf(app.isFavorite) }
    var isHidden by remember { mutableStateOf(app.isHidden) }
    var profileTag by remember { mutableStateOf(app.profileTag) }
    var dailyLimit by remember { mutableStateOf(app.dailyLimitMinutes.toString()) }
    var openLimit by remember { mutableStateOf(app.dailyOpenLimit.toString()) }
    var breatheDelay by remember { mutableStateOf(app.enableBreatheDelay) }
    var allowOnlyWhitelist by remember { mutableStateOf(app.allowDuringAllowOnly) }
    var strictReelsBlock by remember { mutableStateOf(app.strictReelsBlock) }
    var reelEndGate by remember { mutableStateOf(app.enableReelEndGate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage ${app.originalName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text("Rename App (#61)") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProfileTag.entries.forEach { tag ->
                        FilterChip(
                            selected = profileTag == tag,
                            onClick = { profileTag = tag },
                            label = { Text(tag.name, fontSize = 11.sp) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dailyLimit,
                        onValueChange = { if (it.all(Char::isDigit)) dailyLimit = it },
                        label = { Text("Daily Min") },
                        singleLine = true,
                        enabled = !isHardModeLocked,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = openLimit,
                        onValueChange = { if (it.all(Char::isDigit)) openLimit = it },
                        label = { Text("Max Opens") },
                        singleLine = true,
                        enabled = !isHardModeLocked,
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider()
                ToggleRow("Pin to Zen Home", isFavorite) { isFavorite = it }
                ToggleRow("Hide from Home & List (#61)", isHidden) { isHidden = it }
                ToggleRow("Allow in Allow-Only (#39)", allowOnlyWhitelist) { allowOnlyWhitelist = it }
                ToggleRow("Breathe Delay (#63)", breatheDelay) { if (!isHardModeLocked) breatheDelay = it }
                ToggleRow("7s Reel-End Gate", reelEndGate) { reelEndGate = it }
                ToggleRow("Strict Block Reels (#4+15)", strictReelsBlock) { strictReelsBlock = it }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    app.copy(
                        customName = customName.trim(),
                        isFavorite = isFavorite,
                        isHidden = isHidden,
                        profileTag = profileTag,
                        dailyLimitMinutes = dailyLimit.toIntOrNull() ?: 0,
                        dailyOpenLimit = openLimit.toIntOrNull() ?: 0,
                        allowDuringAllowOnly = allowOnlyWhitelist,
                        enableBreatheDelay = breatheDelay,
                        enableReelEndGate = reelEndGate,
                        strictReelsBlock = strictReelsBlock
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
