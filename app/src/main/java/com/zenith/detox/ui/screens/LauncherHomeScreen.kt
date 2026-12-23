package com.zenith.detox.ui.screens

import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.zenith.detox.data.db.ManagedAppEntity
import com.zenith.detox.data.db.ProfileTag
import com.zenith.detox.data.prefs.AppSortOrder
import com.zenith.detox.data.prefs.ClockStyle
import com.zenith.detox.data.prefs.DetoxSettings
import com.zenith.detox.data.prefs.HomeAlignment
import com.zenith.detox.data.prefs.HomeAppDisplayMode
import com.zenith.detox.data.prefs.LauncherThemeMode
import com.zenith.detox.data.prefs.ZenWallpaperStyle
import com.zenith.detox.domain.UsageStatsHelper
import com.zenith.detox.ui.ZenithViewModel
import com.zenith.detox.ui.components.WaveAlphabetBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
private fun adaptiveHomeInk(settings: DetoxSettings): Pair<Color, Color> {
    val lightBg = when (settings.wallpaperStyle) {
        ZenWallpaperStyle.INK_CRANE -> true
        ZenWallpaperStyle.SOLID -> settings.themeMode in setOf(
            LauncherThemeMode.E_INK_PAPER,
            LauncherThemeMode.SEPIA_ZEN,
            LauncherThemeMode.MATERIAL_LIGHT
        )
        else -> false
    }
    return if (lightBg) {
        Color(0xFF15181C) to Color(0xFF4B5563)
    } else {
        Color.White to Color.White.copy(alpha = 0.72f)
    }
}

/**
 * Center Home Screen matching Screenshot 1 (Zen Detox Phone):
 * Centered Clock + Date + Battery icon, calm text-first pinned apps,
 * bottom "Today's Usage: Xh Ym" + 3 circular Phone / Camera / Search buttons.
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
    val wellness by vm.recentWellness.collectAsState()

    var selectedAppForManage by remember { mutableStateOf<ManagedAppEntity?>(null) }
    var pendingEntryPromptApp by remember { mutableStateOf<ManagedAppEntity?>(null) }
    var cooldownWarningApp by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    var verticalDragSum by remember { mutableFloatStateOf(0f) }

    fun handleAppTap(app: ManagedAppEntity) {
        val remCd = vm.getCooldownRemainingMinutes(app.packageName)
        if (remCd > 0) {
            cooldownWarningApp = app.displayName to remCd
        } else if (vm.shouldAskEntryTime(app)) {
            pendingEntryPromptApp = app
        } else {
            vm.launchApp(app.packageName)
        }
    }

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
        if (favs.isNotEmpty()) favs.take(8) else profileFiltered.take(5)
    }

    val (primaryInk, secondaryInk) = adaptiveHomeInk(settings)
    val todayTotalMs = wellness.firstOrNull()?.totalScreenTimeMs
        ?: usageMap.values.sumOf { it.todayMinutes * 60_000L }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(settings.doubleTapToSleepEnabled) {
                detectTapGestures(onDoubleTap = { vm.triggerDoubleTapSleep() })
            }
            .pointerInput(settings.rightFlipEnabled) {
                detectVerticalDragGestures(
                    onDragStart = { verticalDragSum = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        verticalDragSum += dragAmount
                        if (verticalDragSum < -110f && settings.rightFlipEnabled) {
                            verticalDragSum = 0f
                            onFlipToRight()
                        }
                    }
                )
            }
            .padding(horizontal = 24.dp, vertical = 22.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(14.dp))

            // Centered Clock + Date + Battery Bar (Screenshot 1)
            if (settings.showClockOnHome) {
                ClockHeader(
                    now = now,
                    style = settings.clockStyle,
                    use24h = settings.use24HourClock,
                    primaryColor = primaryInk
                )
            }

            if (settings.showDateAndBatteryOnHome) {
                Spacer(Modifier.height(4.dp))
                val dateTxt = formatZenDate(now)
                Text(
                    text = dateTxt,
                    fontSize = 14.sp,
                    color = secondaryInk,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                BatteryBarIcon(percent = batteryPct, color = primaryInk)
            }

            if (settings.isHardModeCurrentlyLocked) {
                Spacer(Modifier.height(8.dp))
                StrictBadge()
            } else if (!trialStatus.isProUnlocked) {
                TextButton(onClick = onOpenPaywall) {
                    Text(trialStatus.remainingLabel, fontSize = 11.sp, color = secondaryInk)
                }
            }

            if (settings.showProfileToggleOnHome) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileTag.entries.forEach { tag ->
                        val selected = settings.activeProfile == tag
                        TextButton(onClick = { vm.setActiveProfile(tag) }) {
                            Text(
                                text = tag.name.lowercase().replaceFirstChar { it.uppercase() },
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) primaryInk else secondaryInk
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(26.dp))

            // Pinned Favorite Apps (left or center aligned per settings)
            val appAlign = if (settings.homeAlignment == HomeAlignment.CENTER) Alignment.CenterHorizontally else Alignment.Start
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = appAlign,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(homeApps, key = { it.packageName }) { app ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { handleAppTap(app) },
                                onLongClick = { selectedAppForManage = app }
                            )
                            .padding(vertical = 8.dp),
                        horizontalArrangement = if (settings.homeAlignment == HomeAlignment.CENTER) {
                            Arrangement.Center
                        } else {
                            Arrangement.Start
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (settings.homeAppDisplayMode == HomeAppDisplayMode.MINIMAL_DOTS) {
                            Surface(
                                shape = CircleShape,
                                color = primaryInk.copy(alpha = 0.7f),
                                modifier = Modifier.size(7.dp)
                            ) {}
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            text = app.displayName,
                            fontSize = settings.homeAppFontSizeSp.sp,
                            fontWeight = FontWeight.Normal,
                            color = primaryInk
                        )
                    }
                }
            }

            // Bottom "Today's Usage: Xh Ym" + 3 Circular Buttons (Screenshot 1)
            if (settings.showUsageBadgesOnHome) {
                Text(
                    text = "Today's Usage: ${UsageStatsHelper.formatDurationShort(todayTotalMs)}",
                    fontSize = 13.sp,
                    color = secondaryInk
                )
                Spacer(Modifier.height(14.dp))
            }

            if (settings.showBottomShortcutsOnHome) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(26.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BottomCircleAction(
                        icon = { Icon(Icons.Default.Call, contentDescription = "Phone", tint = Color.White, modifier = Modifier.size(20.dp)) },
                        onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }
                    )
                    BottomCircleAction(
                        icon = { Icon(Icons.Default.CameraAlt, contentDescription = "Camera", tint = Color.White, modifier = Modifier.size(20.dp)) },
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    )
                    BottomCircleAction(
                        icon = {
                            Text(
                                "G",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        },
                        onClick = {
                            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            runCatching { context.startActivity(webIntent) }.onFailure { onFlipToRight() }
                        }
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }

    pendingEntryPromptApp?.let { app ->
        AppEntryTimeDialog(
            appName = app.displayName,
            onDismiss = { pendingEntryPromptApp = null },
            onOpenManage = {
                pendingEntryPromptApp = null
                selectedAppForManage = app
            },
            onSelectMinutes = { mins ->
                pendingEntryPromptApp = null
                vm.grantEntryAndLaunch(app.packageName, mins)
            }
        )
    }

    cooldownWarningApp?.let { (name, remMin) ->
        AlertDialog(
            onDismissRequest = { cooldownWarningApp = null },
            title = { Text("$name Cooldown Active") },
            text = { Text("Abhi cooldown chal raha hai. $remMin min baad dubara open kar sakte hain.") },
            confirmButton = { TextButton(onClick = { cooldownWarningApp = null }) { Text("OK") } }
        )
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
private fun BottomCircleAction(
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = Color(0xAA0C101D),
        modifier = Modifier
            .size(46.dp)
            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            icon()
        }
    }
}

@Composable
private fun BatteryBarIcon(percent: Int, color: Color) {
    Canvas(modifier = Modifier.size(width = 42.dp, height = 16.dp)) {
        val bodyW = size.width - 5.dp.toPx()
        val bodyH = size.height
        val stroke = 1.6.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset.Zero,
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            style = Stroke(width = stroke)
        )
        val fillFrac = (percent.coerceIn(5, 100)) / 100f
        val innerPad = 3.dp.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(innerPad, innerPad),
            size = Size(((bodyW - innerPad * 2) * fillFrac).coerceAtLeast(2f), bodyH - innerPad * 2),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
        // Battery tip nub
        drawRoundRect(
            color = color,
            topLeft = Offset(bodyW + 1.5.dp.toPx(), bodyH * 0.28f),
            size = Size(3.dp.toPx(), bodyH * 0.44f),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
        )
    }
}

private fun formatZenDate(now: LocalDateTime): String {
    val day = now.dayOfMonth
    val suffix = when {
        day in 11..13 -> "th"
        day % 10 == 1 -> "st"
        day % 10 == 2 -> "nd"
        day % 10 == 3 -> "rd"
        else -> "th"
    }
    val dow = now.format(DateTimeFormatter.ofPattern("EEEE"))
    val month = now.format(DateTimeFormatter.ofPattern("MMMM"))
    return "$dow, $day$suffix $month"
}

@Composable
private fun StrictBadge() {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.20f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(4.dp))
            Text("STRICT", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
        }
    }
}

/**
 * Right Flip App Drawer matching Screenshot 5 (Zen Detox Phone):
 * Rounded pill "Search apps" + Silent Notifications bell-off + Settings gear,
 * "New Installs" section with divider, A-Z app list, and right-edge A-Z Scroller.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AllAppsFlipScreen(
    vm: ZenithViewModel,
    onFlipHome: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val settings by vm.settings.collectAsState()
    val apps by vm.managedApps.collectAsState()
    val usageMap by vm.usageMap.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var showHiddenApps by remember { mutableStateOf(false) }
    var selectedAppForManage by remember { mutableStateOf<ManagedAppEntity?>(null) }
    var pendingEntryPromptApp by remember { mutableStateOf<ManagedAppEntity?>(null) }
    var cooldownWarningApp by remember { mutableStateOf<Pair<String, Int>?>(null) }

    fun handleAppTap(app: ManagedAppEntity) {
        val remCd = vm.getCooldownRemainingMinutes(app.packageName)
        if (remCd > 0) {
            cooldownWarningApp = app.displayName to remCd
        } else if (vm.shouldAskEntryTime(app)) {
            pendingEntryPromptApp = app
        } else {
            vm.launchApp(app.packageName)
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val (primaryInk, secondaryInk) = adaptiveHomeInk(settings)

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

    val newInstalls = remember(filteredApps) {
        filteredApps.filter { it.isFavorite }.take(2)
    }

    val letterIndexMap = remember(filteredApps, newInstalls) {
        val offset = if (newInstalls.isNotEmpty() && searchQuery.isBlank()) 2 else 0
        val map = linkedMapOf<Char, Int>()
        filteredApps.forEachIndexed { idx, app ->
            val first = app.displayName.firstOrNull()?.uppercaseChar() ?: '#'
            val key = if (first in 'A'..'Z') first else '#'
            map.putIfAbsent(key, idx + offset)
        }
        map
    }

    Row(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(start = 20.dp, end = 6.dp, top = 14.dp)
        ) {
            // Top Bar matching Screenshot 5: Pill Search + Bell-Off + Settings Gear
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search apps", fontSize = 14.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color(0x55121829),
                        unfocusedContainerColor = Color(0x55121829),
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedTextColor = primaryInk,
                        unfocusedTextColor = primaryInk
                    ),
                    modifier = Modifier.weight(1f)
                )

                IconButton(onClick = onOpenNotifications) {
                    Icon(
                        Icons.Default.NotificationsOff,
                        contentDescription = "Silent Notifications",
                        tint = primaryInk
                    )
                }

                IconButton(onClick = onOpenSettings) {
                    Icon(
                        Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = primaryInk
                    )
                }
            }

            // Optional quick row: Home link + Hidden toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onFlipHome) {
                    Text("← Home", fontSize = 12.sp, color = secondaryInk)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProfileTag.entries.forEach { tag ->
                        FilterChip(
                            selected = settings.activeProfile == tag,
                            onClick = { vm.setActiveProfile(tag) },
                            label = { Text(tag.name.lowercase().replaceFirstChar { it.uppercase() }, fontSize = 10.sp) }
                        )
                    }
                    FilterChip(
                        selected = showHiddenApps,
                        onClick = { showHiddenApps = !showHiddenApps },
                        label = { Icon(Icons.Default.VisibilityOff, contentDescription = "Hidden", modifier = Modifier.size(14.dp)) }
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (newInstalls.isNotEmpty() && searchQuery.isBlank()) {
                    item {
                        Text(
                            text = "New Installs",
                            fontSize = 14.sp,
                            color = secondaryInk,
                            modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                        )
                    }
                    item {
                        Column {
                            newInstalls.forEach { app ->
                                Text(
                                    text = app.displayName,
                                    fontSize = 19.sp,
                                    color = primaryInk,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = { handleAppTap(app) },
                                            onLongClick = { selectedAppForManage = app }
                                        )
                                        .padding(start = 14.dp, top = 8.dp, bottom = 10.dp)
                                )
                            }
                            HorizontalDivider(color = primaryInk.copy(alpha = 0.25f))
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }

                items(filteredApps.size, key = { filteredApps[it].packageName }) { index ->
                    val app = filteredApps[index]
                    val todayMin = usageMap[app.packageName]?.todayMinutes ?: 0
                    LauncherAppRow(
                        app = app,
                        todayMinutes = todayMin,
                        showDots = settings.homeAppDisplayMode == HomeAppDisplayMode.MINIMAL_DOTS,
                        primaryInk = primaryInk,
                        secondaryInk = secondaryInk,
                        onClick = { handleAppTap(app) },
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

    pendingEntryPromptApp?.let { app ->
        AppEntryTimeDialog(
            appName = app.displayName,
            onDismiss = { pendingEntryPromptApp = null },
            onOpenManage = {
                pendingEntryPromptApp = null
                selectedAppForManage = app
            },
            onSelectMinutes = { mins ->
                pendingEntryPromptApp = null
                vm.grantEntryAndLaunch(app.packageName, mins)
            }
        )
    }

    cooldownWarningApp?.let { (name, remMin) ->
        AlertDialog(
            onDismissRequest = { cooldownWarningApp = null },
            title = { Text("$name Cooldown Active") },
            text = { Text("Abhi cooldown chal raha hai. $remMin min baad dubara open kar sakte hain.") },
            confirmButton = { TextButton(onClick = { cooldownWarningApp = null }) { Text("OK") } }
        )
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
private fun ClockHeader(now: LocalDateTime, style: ClockStyle, use24h: Boolean, primaryColor: Color) {
    val pattern = if (use24h) "h:mm a" else "h:mm a"
    val finalPattern = if (use24h) "HH:mm" else pattern
    val timeText = now.format(DateTimeFormatter.ofPattern(finalPattern))
    when (style) {
        ClockStyle.MINIMAL -> Text(timeText, fontSize = 44.sp, fontWeight = FontWeight.Normal, color = primaryColor)
        ClockStyle.EDITORIAL -> Text(timeText, fontSize = 48.sp, fontWeight = FontWeight.Bold, color = primaryColor)
        ClockStyle.STACKED -> Row(verticalAlignment = Alignment.Bottom) {
            Text(now.format(DateTimeFormatter.ofPattern(if (use24h) "HH" else "hh")), fontSize = 46.sp, fontWeight = FontWeight.Bold, color = primaryColor)
            Text(":${now.format(DateTimeFormatter.ofPattern("mm"))}", fontSize = 46.sp, fontWeight = FontWeight.Light, color = primaryColor.copy(alpha = 0.85f))
        }
        ClockStyle.COMPACT -> Text(timeText, fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = primaryColor)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LauncherAppRow(
    app: ManagedAppEntity,
    todayMinutes: Int,
    showDots: Boolean,
    primaryInk: Color,
    secondaryInk: Color,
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
        if (showDots) {
            Surface(
                shape = CircleShape,
                color = primaryInk.copy(alpha = 0.55f),
                modifier = Modifier.size(7.dp)
            ) {}
            Spacer(Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = app.displayName,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Normal,
                    color = if (app.isHidden) secondaryInk else primaryInk
                )
                if (app.isFavorite) {
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.Default.Star, contentDescription = null, tint = primaryInk.copy(alpha = 0.7f), modifier = Modifier.size(13.dp))
                }
            }
            val tags = buildList {
                if (todayMinutes > 0) add("${todayMinutes}m today")
                if (app.dailyLimitMinutes > 0) add("Limit ${app.dailyLimitMinutes}m")
                if (app.enableReelEndGate && app.packageName in UsageStatsHelper.DEFAULT_REEL_PACKAGES) add("7s Reel Gate")
                if (app.strictReelsBlock) add("Reels Blocked")
            }
            if (tags.isNotEmpty()) {
                Text(text = tags.joinToString(" • "), fontSize = 11.sp, color = secondaryInk)
            }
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
    val context = LocalContext.current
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
    var askEntryTime by remember { mutableStateOf(app.askEntryTimePrompt) }
    var cooldownMin by remember { mutableStateOf(app.cooldownMinutes.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage ${app.originalName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                    OutlinedTextField(
                        value = cooldownMin,
                        onValueChange = { if (it.all(Char::isDigit)) cooldownMin = it },
                        label = { Text("Cool Min") },
                        singleLine = true,
                        enabled = !isHardModeLocked,
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider()
                ToggleRow("Pin to Zen Home", isFavorite) { isFavorite = it }
                ToggleRow("Hide from Home & Drawer (#61)", isHidden) { isHidden = it }
                ToggleRow("Ask Entry Time (Zen Detox)", askEntryTime) { if (!isHardModeLocked) askEntryTime = it }
                ToggleRow("Allow in Allow-Only (#39)", allowOnlyWhitelist) { allowOnlyWhitelist = it }
                ToggleRow("Breathe Delay (#63)", breatheDelay) { if (!isHardModeLocked) breatheDelay = it }
                ToggleRow("7s Reel-End Gate", reelEndGate) { reelEndGate = it }
                ToggleRow("Strict Block Reels (#4+15)", strictReelsBlock) { strictReelsBlock = it }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.parse("package:${app.packageName}")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(intent) }
                    }) { Text("App Info", fontSize = 12.sp) }

                    TextButton(onClick = {
                        val intent = Intent(Intent.ACTION_DELETE).apply {
                            data = Uri.parse("package:${app.packageName}")
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(intent) }
                    }) { Text("Uninstall", fontSize = 12.sp, color = MaterialTheme.colorScheme.error) }
                }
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
                        cooldownMinutes = cooldownMin.toIntOrNull() ?: 0,
                        askEntryTimePrompt = askEntryTime,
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

/**
 * Exact Zen Detox Step-Slider Popup matching Screenshot 4 (135813):
 * Centered App Name + Settings/Tune + Close icon,
 * "Select the time that you intend to spend on this app."
 * Discrete Slider: 0 -> 1 min -> 5 min -> 10 min, plus expandable "more options v".
 */
@Composable
private fun AppEntryTimeDialog(
    appName: String,
    onDismiss: () -> Unit,
    onOpenManage: () -> Unit,
    onSelectMinutes: (Int) -> Unit
) {
    var stepIndex by remember { mutableIntStateOf(0) }
    var showMoreOptions by remember { mutableStateOf(false) }
    var customMin by remember { mutableStateOf("") }
    var selectedReason by remember { mutableStateOf("Quick Reply") }

    val stops = listOf(0, 1, 5, 10)
    val chosenMinutes = stops.getOrElse(stepIndex) { 0 }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF0E1528),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFF33415C), RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header: App Name + Tune + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(Modifier.size(32.dp))
                    Text(
                        text = appName,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onOpenManage, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Tune, contentDescription = "App rules", tint = Color(0xFFCBD5E1), modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFFCBD5E1), modifier = Modifier.size(18.dp))
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = Color(0xFF28344E)
                )

                Text(
                    text = "Select the time that you intend to spend\non this app.",
                    color = Color(0xFFE2E8F0),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 6.dp)
                )

                Spacer(Modifier.height(10.dp))

                // Step-slider (0 -> 1m -> 5m -> 10m)
                Slider(
                    value = stepIndex.toFloat(),
                    onValueChange = { stepIndex = it.roundToInt().coerceIn(0, 3) },
                    valueRange = 0f..3f,
                    steps = 2,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color(0xFFCBD5E1),
                        inactiveTrackColor = Color(0xFF475569),
                        activeTickColor = Color.White,
                        inactiveTickColor = Color(0xFF94A3B8)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Spacer(Modifier.width(24.dp))
                    listOf(1 to "1 min", 2 to "5 min", 3 to "10 min").forEach { (idx, label) ->
                        Text(
                            text = label,
                            color = if (stepIndex == idx) Color(0xFF6EE7B7) else Color.White,
                            fontSize = 13.sp,
                            fontWeight = if (stepIndex == idx) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onSelectMinutes(stops[idx]) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }

                if (chosenMinutes > 0) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onSelectMinutes(chosenMinutes) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6EE7B7), contentColor = Color(0xFF0A0E17)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open $appName for $chosenMinutes min", fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .align(Alignment.End)
                        .clickable { showMoreOptions = !showMoreOptions }
                        .padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("more options", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                    Icon(
                        if (showMoreOptions) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Color(0xFFCBD5E1),
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (showMoreOptions) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Quick Reply", "Work/Study", "Break").forEach { reason ->
                                FilterChip(
                                    selected = selectedReason == reason,
                                    onClick = { selectedReason = reason },
                                    label = { Text(reason, fontSize = 10.sp) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf(15, 30).forEach { mins ->
                                FilterChip(
                                    selected = false,
                                    onClick = { onSelectMinutes(mins) },
                                    label = { Text("${mins}m", fontSize = 12.sp) }
                                )
                            }
                            OutlinedTextField(
                                value = customMin,
                                onValueChange = { if (it.length <= 3 && it.all(Char::isDigit)) customMin = it },
                                label = { Text("Custom", fontSize = 11.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            val parsed = customMin.toIntOrNull()
                            if (parsed != null && parsed > 0) {
                                TextButton(onClick = { onSelectMinutes(parsed) }) { Text("Go") }
                            }
                        }
                    }
                }
            }
        }
    }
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
