package com.zenith.detox.ui.screens

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import com.zenith.detox.data.prefs.AppLanguage
import com.zenith.detox.data.prefs.AppSortOrder
import com.zenith.detox.data.prefs.ClockStyle
import com.zenith.detox.data.prefs.FontChoice
import com.zenith.detox.data.prefs.HomeAlignment
import com.zenith.detox.data.prefs.HomeAppDisplayMode
import com.zenith.detox.data.prefs.LauncherThemeMode
import com.zenith.detox.data.prefs.ZenWallpaperStyle
import com.zenith.detox.domain.UsageStatsHelper
import com.zenith.detox.service.DetoxAccessibilityService
import com.zenith.detox.service.DetoxDeviceAdminReceiver
import com.zenith.detox.ui.ZenithViewModel
import com.zenith.detox.ui.components.ZenWallpaperPreviewCanvas

@Composable
fun SettingsAndPermissionsScreen(
    vm: ZenithViewModel,
    onOpenPaywall: () -> Unit = {},
    onOpenSilentNotifications: () -> Unit = {},
    onOpenTimeReminders: () -> Unit = {},
    onOpenFlipManager: () -> Unit = {}
) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()

    val a11yEnabled = DetoxAccessibilityService.instance != null
    val usageEnabled = UsageStatsHelper.hasUsageStatsPermission(context)
    val overlayEnabled = Settings.canDrawOverlays(context)
    val notifListenerEnabled = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    val adminActive = dpm.isAdminActive(ComponentName(context, DetoxDeviceAdminReceiver::class.java))

    var expandFontsThemes by remember { mutableStateOf(true) }
    var expandHomeScreen by remember { mutableStateOf(false) }
    var expandApps by remember { mutableStateOf(false) }
    var expandPermissions by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            vm.updateWallpaperConfig(style = ZenWallpaperStyle.CUSTOM_PHOTO, customUri = uri.toString())
        }
    }

    val accentPalette = listOf(0xFF6EE7B7L, 0xFF60A5FAL, 0xFFFBBF24L, 0xFFF472B6L, 0xFFA78BFAL)
    val dividerColor = Color(0xFF28344E)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF0C1223)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Top High-Accuracy Banner matching Screenshot 3
            if (!usageEnabled || !a11yEnabled) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(14.dp))
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Turn on the High Accuracy mode to more accurately track the time spent on addictive apps",
                                color = Color.White,
                                fontSize = 15.sp,
                                lineHeight = 21.sp
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Color(0xFF94A3B8), RoundedCornerShape(10.dp))
                                    .clickable {
                                        val target = if (!usageEnabled) {
                                            Settings.ACTION_USAGE_ACCESS_SETTINGS
                                        } else {
                                            Settings.ACTION_ACCESSIBILITY_SETTINGS
                                        }
                                        context.startActivity(Intent(target))
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Ok", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }

            // Get Premium Access & Restore Purchases (Screenshot 3)
            item {
                ZenSettingsRow(
                    title = "Get Premium Access",
                    subtitle = null,
                    onClick = onOpenPaywall
                )
                HorizontalDivider(color = dividerColor)
            }
            item {
                ZenSettingsRow(
                    title = "Restore Purchases",
                    subtitle = null,
                    onClick = { vm.billingManager.restorePurchases() }
                )
                HorizontalDivider(color = dividerColor)
            }

            // Expandable: Fonts and Themes + 3-column Wallpaper Grid (Screenshots 3 & 11)
            item {
                ZenAccordionHeader(
                    title = "Fonts and Themes",
                    subtitle = "Fonts, text size and colors",
                    expanded = expandFontsThemes,
                    onClick = { expandFontsThemes = !expandFontsThemes }
                )
                if (expandFontsThemes) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Wallpapers (Tap to apply)", color = Color(0xFFCBD5E1), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)

                        // 3-Column Wallpaper Grid matching Screenshot 11
                        val presetWallpapers = listOf(
                            ZenWallpaperStyle.NIGHT_CITY,
                            ZenWallpaperStyle.SAGE_TREE,
                            ZenWallpaperStyle.STAR_COMET,
                            ZenWallpaperStyle.INK_CRANE,
                            ZenWallpaperStyle.SUNSET_OCEAN
                        )
                        val rows = presetWallpapers.chunked(3)
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { style ->
                                    val selected = settings.wallpaperStyle == style
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(0.62f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) Color(0xFF6EE7B7) else Color(0xFF28344E),
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable { vm.updateWallpaperConfig(style = style) }
                                    ) {
                                        ZenWallpaperPreviewCanvas(style = style, modifier = Modifier.fillMaxSize())
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .background(Color.Black.copy(alpha = 0.45f))
                                                .padding(vertical = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(style.label, color = Color.White, fontSize = 10.sp)
                                        }
                                    }
                                }
                                // Put "My photos" tile in the last slot of row 2 (just like Screenshot 11)
                                if (rowItems.size < 3) {
                                    val isCustom = settings.wallpaperStyle == ZenWallpaperStyle.CUSTOM_PHOTO
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(0.62f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF0A0D16))
                                            .border(
                                                width = if (isCustom) 2.5.dp else 1.dp,
                                                color = if (isCustom) Color(0xFF6EE7B7) else Color(0xFF28344E),
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable { photoPicker.launch(arrayOf("image/*")) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(Icons.Default.PhotoLibrary, contentDescription = "My photos", tint = Color.White)
                                            Spacer(Modifier.height(6.dp))
                                            Text("My photos", color = Color.White, fontSize = 11.sp)
                                        }
                                    }
                                    repeat(2 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }

                        // REMOVE WALLPAPER button matching Screenshot 11
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                                .clickable { vm.updateWallpaperConfig(style = ZenWallpaperStyle.SOLID) }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "REMOVE WALLPAPER",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.8.sp
                            )
                        }

                        Text("Wallpaper Brightness: ${(settings.wallpaperIntensity * 100).toInt()}%", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                        Slider(
                            value = settings.wallpaperIntensity,
                            onValueChange = { vm.updateWallpaperConfig(intensity = it) },
                            valueRange = 0.15f..1.0f
                        )

                        Text("Theme Palette", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LauncherThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { vm.setThemeMode(mode) },
                                    label = { Text(mode.label, fontSize = 11.sp) }
                                )
                            }
                        }

                        Text("Font Family & Accent Color", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FontChoice.entries.forEach { f ->
                                FilterChip(
                                    selected = settings.fontChoice == f,
                                    onClick = { vm.setFontChoice(f) },
                                    label = { Text(f.name, fontSize = 10.sp) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            accentPalette.forEach { hex ->
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                        .border(if (settings.accentColorHex == hex) 2.dp else 0.dp, Color.White, CircleShape)
                                        .clickable { vm.setAccentColor(hex) }
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = dividerColor)
            }

            // Expandable: Home Screen (Screenshot 3)
            item {
                ZenAccordionHeader(
                    title = "Home Screen",
                    subtitle = "Shortcuts, date & time formats",
                    expanded = expandHomeScreen,
                    onClick = { expandHomeScreen = !expandHomeScreen }
                )
                if (expandHomeScreen) {
                    Column(modifier = Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingToggle("Show Clock on Home", settings.showClockOnHome) { vm.updateHomeScreenConfig(showClock = it) }
                        SettingToggle("24-Hour Clock Format", settings.use24HourClock) { vm.updateHomeScreenConfig(use24h = it) }
                        SettingToggle("Show Date & Battery", settings.showDateAndBatteryOnHome) { vm.updateHomeScreenConfig(showDateBattery = it) }
                        SettingToggle("Show Bottom Phone / Camera / G Shortcuts", settings.showBottomShortcutsOnHome) { vm.updateHomeScreenConfig(showBottomShortcuts = it) }
                        SettingToggle("Show Today's Usage on Home", settings.showUsageBadgesOnHome) { vm.updateFlipConfig(showUsageHome = it) }
                        SettingToggle("Show Work/Personal Toggle on Home", settings.showProfileToggleOnHome) { vm.updateHomeScreenConfig(showProfileToggle = it) }
                        SettingToggle("Hide Status Bar (#57)", settings.hideStatusBar) { vm.setHideStatusBar(it) }
                        SettingToggle("Double-Tap Empty Area to Sleep (#58)", settings.doubleTapToSleepEnabled) { vm.setDoubleTapSleep(it) }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HomeAlignment.entries.forEach { align ->
                                FilterChip(
                                    selected = settings.homeAlignment == align,
                                    onClick = { vm.updateHomeScreenConfig(alignment = align) },
                                    label = { Text("Align ${align.label}", fontSize = 11.sp) }
                                )
                            }
                            HomeAppDisplayMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.homeAppDisplayMode == mode,
                                    onClick = { vm.updateHomeScreenConfig(displayMode = mode) },
                                    label = { Text(mode.label, fontSize = 11.sp) }
                                )
                            }
                        }

                        Text("Home App Font Size: ${settings.homeAppFontSizeSp}sp", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                        Slider(
                            value = settings.homeAppFontSizeSp.toFloat(),
                            onValueChange = { vm.updateHomeScreenConfig(appFontSp = it.toInt()) },
                            valueRange = 16f..30f
                        )

                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ClockStyle.entries.forEach { st ->
                                FilterChip(
                                    selected = settings.clockStyle == st,
                                    onClick = { vm.setClockStyle(st) },
                                    label = { Text("Clock: ${st.name}", fontSize = 10.sp) }
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = dividerColor)
            }

            // Expandable: Apps (Screenshot 3)
            item {
                ZenAccordionHeader(
                    title = "Apps",
                    subtitle = "Hidden apps, keyboard options",
                    expanded = expandApps,
                    onClick = { expandApps = !expandApps }
                )
                if (expandApps) {
                    Column(modifier = Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Drawer App Sorting", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppSortOrder.entries.forEach { order ->
                                FilterChip(
                                    selected = settings.appSortOrder == order,
                                    onClick = { vm.setSortOrder(order) },
                                    label = { Text(order.name.replace("_", " "), fontSize = 10.sp) }
                                )
                            }
                        }
                        Text("Language", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = settings.language == lang,
                                    onClick = { vm.setLanguage(lang) },
                                    label = { Text(lang.label, fontSize = 11.sp) }
                                )
                            }
                        }
                        OutlinedButton(onClick = { vm.refreshInstalledAppsAndUsage() }, modifier = Modifier.fillMaxWidth()) {
                            Text("Refresh Installed Apps & Usage Stats")
                        }
                    }
                }
                HorizontalDivider(color = dividerColor)
            }

            // Silent Notifications (Screenshot 3)
            item {
                ZenSettingsRow(
                    title = "Silent Notifications",
                    subtitle = "Notification Bin settings",
                    onClick = onOpenSilentNotifications
                )
                HorizontalDivider(color = dividerColor)
            }

            // Time Reminders (Screenshot 3)
            item {
                ZenSettingsRow(
                    title = "Time Reminders",
                    subtitle = "Configure and control reminders",
                    onClick = onOpenTimeReminders
                )
                HorizontalDivider(color = dividerColor)
            }

            // Mode: HOME SCREEN MODE / Flip Manager (Screenshot 3)
            item {
                ZenSettingsRow(
                    title = "Mode: HOME SCREEN MODE",
                    subtitle = "Edit the detox mode & Flip Manager",
                    onClick = onOpenFlipManager
                )
                HorizontalDivider(color = dividerColor)
            }

            // Share with Friends (Screenshot 3)
            item {
                ZenSettingsRow(
                    title = "Share with Friends",
                    subtitle = "Recommend this app to your friends",
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Check out Focus Illusion (Zenith Detox) — Minimalist Detox Launcher + 7s Reel Gate: https://github.com/kidzystorekids-oss/focus-ilusion"
                            )
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share Focus Illusion")) }
                    }
                )
                HorizontalDivider(color = dividerColor)
            }

            // Phone Settings & Permissions Checklist (Screenshot 3)
            item {
                ZenAccordionHeader(
                    title = "Phone Settings",
                    subtitle = "Android OS settings & permissions",
                    expanded = expandPermissions,
                    onClick = { expandPermissions = !expandPermissions }
                )
                if (expandPermissions) {
                    Column(modifier = Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PermissionRow("Accessibility Service (Reel 7s Gate + Strict Block)", a11yEnabled) {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                        PermissionRow("Usage Access (Today & Weekly Screen Time)", usageEnabled) {
                            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        }
                        PermissionRow("Display Over Other Apps", overlayEnabled) {
                            context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))
                        }
                        PermissionRow("Notification Listener (Silent Bin)", notifListenerEnabled) {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        }
                        PermissionRow("Device Admin (Uninstall Guard)", adminActive) {
                            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, ComponentName(context, DetoxDeviceAdminReceiver::class.java))
                                putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Prevents bypassing Strict Mode uninstall lock.")
                            }
                            context.startActivity(intent)
                        }
                        OutlinedButton(
                            onClick = { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Set as Default Home Launcher") }
                        OutlinedButton(
                            onClick = { context.startActivity(Intent(Settings.ACTION_SETTINGS)) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Open Android OS Settings") }
                    }
                }
                HorizontalDivider(color = dividerColor)
            }
        }
    }
}

@Composable
private fun ZenSettingsRow(
    title: String,
    subtitle: String?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 15.dp)
    ) {
        Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Normal)
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = Color(0xFF94A3B8), fontSize = 12.sp)
        }
    }
}

@Composable
private fun ZenAccordionHeader(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 15.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Normal)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = Color(0xFF94A3B8), fontSize = 12.sp)
        }
        Icon(
            imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = Color.White
        )
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, color = Color(0xFFE2E8F0))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionRow(label: String, granted: Boolean, onFix: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${if (granted) "✅" else "⚠️"} $label",
            fontSize = 12.sp,
            color = Color(0xFFE2E8F0),
            modifier = Modifier.weight(1f)
        )
        if (!granted) {
            OutlinedButton(onClick = onFix) { Text("Enable", fontSize = 11.sp) }
        } else {
            Text("Active", fontSize = 11.sp, color = Color(0xFF6EE7B7), fontWeight = FontWeight.Bold)
        }
    }
}
