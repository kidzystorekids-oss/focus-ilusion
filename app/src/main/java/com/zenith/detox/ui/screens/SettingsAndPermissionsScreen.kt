package com.zenith.detox.ui.screens

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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

@Composable
fun SettingsAndPermissionsScreen(vm: ZenithViewModel) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()

    val a11yEnabled = DetoxAccessibilityService.instance != null
    val usageEnabled = UsageStatsHelper.hasUsageStatsPermission(context)
    val overlayEnabled = Settings.canDrawOverlays(context)
    val notifListenerEnabled = NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    val adminActive = dpm.isAdminActive(ComponentName(context, DetoxDeviceAdminReceiver::class.java))

    val accentPalette = listOf(0xFF6EE7B7L, 0xFF60A5FAL, 0xFFFBBF24L, 0xFFF472B6L, 0xFFA78BFAL)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Zen Theme, Home & Setup", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Detox Wallpapers, Home Screen Settings, Rules & Permissions", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // 1. Zen Detox Themes & Wallpapers
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Zen Detox Themes & Wallpapers", fontWeight = FontWeight.Bold, fontSize = 16.sp)

                    Text("Detox Theme Palette", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

                    Text("Minimalist Wallpaper Style", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ZenWallpaperStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.wallpaperStyle == style,
                                onClick = { vm.updateWallpaperConfig(style = style) },
                                label = { Text(style.label, fontSize = 11.sp) }
                            )
                        }
                    }

                    Text("Wallpaper Subtlety: ${(settings.wallpaperIntensity * 100).toInt()}%", fontSize = 12.sp)
                    Slider(
                        value = settings.wallpaperIntensity,
                        onValueChange = { vm.updateWallpaperConfig(intensity = it) },
                        valueRange = 0.05f..0.7f
                    )

                    Text("Accent Color (#26)", fontSize = 12.sp)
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
        }

        // 2. Zen Detox Home Screen Settings
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Home Screen Settings (Zen Detox)", fontWeight = FontWeight.Bold, fontSize = 16.sp)

                    SettingToggle("Show Clock on Home", settings.showClockOnHome) {
                        vm.updateHomeScreenConfig(showClock = it)
                    }
                    SettingToggle("24-Hour Clock Format", settings.use24HourClock) {
                        vm.updateHomeScreenConfig(use24h = it)
                    }
                    SettingToggle("Show Date & Battery", settings.showDateAndBatteryOnHome) {
                        vm.updateHomeScreenConfig(showDateBattery = it)
                    }
                    SettingToggle("Show Work/Personal Toggle on Home", settings.showProfileToggleOnHome) {
                        vm.updateHomeScreenConfig(showProfileToggle = it)
                    }
                    SettingToggle("Show Bottom Phone/Camera Shortcuts", settings.showBottomShortcutsOnHome) {
                        vm.updateHomeScreenConfig(showBottomShortcuts = it)
                    }
                    SettingToggle("Show App Usage Time on Home", settings.showUsageBadgesOnHome) {
                        vm.updateFlipConfig(showUsageHome = it)
                    }
                    SettingToggle("Hide Status Bar (#57)", settings.hideStatusBar) {
                        vm.setHideStatusBar(it)
                    }
                    SettingToggle("Double-Tap Empty Area to Lock (#58)", settings.doubleTapToSleepEnabled) {
                        vm.setDoubleTapSleep(it)
                    }

                    Text("Home Text Alignment", fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HomeAlignment.entries.forEach { align ->
                            FilterChip(
                                selected = settings.homeAlignment == align,
                                onClick = { vm.updateHomeScreenConfig(alignment = align) },
                                label = { Text(align.label, fontSize = 11.sp) }
                            )
                        }
                    }

                    Text("Home App Display Mode", fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HomeAppDisplayMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.homeAppDisplayMode == mode,
                                onClick = { vm.updateHomeScreenConfig(displayMode = mode) },
                                label = { Text(mode.label, fontSize = 11.sp) }
                            )
                        }
                    }

                    Text("Home App Font Size: ${settings.homeAppFontSizeSp}sp", fontSize = 12.sp)
                    Slider(
                        value = settings.homeAppFontSizeSp.toFloat(),
                        onValueChange = { vm.updateHomeScreenConfig(appFontSp = it.toInt()) },
                        valueRange = 16f..30f
                    )

                    Text("Clock Style (#57)", fontSize = 12.sp)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ClockStyle.entries.forEach { st ->
                            FilterChip(
                                selected = settings.clockStyle == st,
                                onClick = { vm.setClockStyle(st) },
                                label = { Text(st.name, fontSize = 10.sp) }
                            )
                        }
                    }

                    Text("Font Family (#57)", fontSize = 12.sp)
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

                    Text("Drawer App Sorting (#67)", fontSize = 12.sp)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppSortOrder.entries.forEach { order ->
                            FilterChip(
                                selected = settings.appSortOrder == order,
                                onClick = { vm.setSortOrder(order) },
                                label = { Text(order.name.replace("_", " "), fontSize = 10.sp) }
                            )
                        }
                    }

                    Text("Language (#29)", fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = settings.language == lang,
                                onClick = { vm.setLanguage(lang) },
                                label = { Text(lang.label, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }
        }

        // 3. Android System Permissions Hub
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Android Permissions & Default Launcher", fontWeight = FontWeight.Bold, fontSize = 16.sp)

                    PermissionRow("Accessibility Service (Reel 7s Gate + Strict Block)", a11yEnabled) {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                    PermissionRow("Usage Access (Today & Weekly Screen Time)", usageEnabled) {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    }
                    PermissionRow("Display Over Other Apps (Fallback Overlay)", overlayEnabled) {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                        )
                    }
                    PermissionRow("Notification Listener (Summary & Filter)", notifListenerEnabled) {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }
                    PermissionRow("Device Admin (Uninstall Guard #41)", adminActive) {
                        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, ComponentName(context, DetoxDeviceAdminReceiver::class.java))
                            putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "Prevents bypassing Strict Mode uninstall lock.")
                        }
                        context.startActivity(intent)
                    }

                    Button(
                        onClick = { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Set Focus Illusion as Default Home Launcher")
                    }
                }
            }
        }

        // 4. Mindful Friction Tunings (#63, #53)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mindful Friction Timings (#63, #53)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Breathe Launch Delay: ${settings.breatheDelaySeconds}s", fontSize = 12.sp)
                    Slider(
                        value = settings.breatheDelaySeconds.toFloat(),
                        onValueChange = { vm.setBreatheDelay(it.toInt()) },
                        valueRange = 3f..15f
                    )
                    Text("Usage Breaker Interval: ${settings.usageBreakerMinutes}m", fontSize = 12.sp)
                    Slider(
                        value = settings.usageBreakerMinutes.toFloat(),
                        onValueChange = { vm.setUsageBreaker(it.toInt()) },
                        valueRange = 5f..45f
                    )
                    OutlinedButton(
                        onClick = { vm.refreshInstalledAppsAndUsage() },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Refresh Installed Apps & Usage Stats") }
                }
            }
        }
    }
}

@Composable
private fun SettingToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp)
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
            modifier = Modifier.weight(1f)
        )
        if (!granted) {
            OutlinedButton(onClick = onFix) { Text("Enable", fontSize = 11.sp) }
        } else {
            Text("Active", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
}
