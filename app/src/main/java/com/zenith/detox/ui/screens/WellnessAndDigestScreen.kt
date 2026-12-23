package com.zenith.detox.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.detox.data.db.NotificationBucket
import com.zenith.detox.domain.UsageStatsHelper
import com.zenith.detox.ui.ZenithViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun WellnessAndDigestScreen(vm: ZenithViewModel) {
    val wellnessList by vm.recentWellness.collectAsState()
    val notifications by vm.capturedNotifications.collectAsState()
    val settings by vm.settings.collectAsState()
    val usageMap by vm.usageMap.collectAsState()

    var selectedBucket by remember { mutableStateOf(NotificationBucket.DIGEST_SUMMARY) }

    val today = wellnessList.firstOrNull()
    val lastPickupStr = remember(today?.lastNightPickupEpochMs) {
        val ts = today?.lastNightPickupEpochMs ?: 0L
        if (ts <= 0L) "No late-night pickup" else Instant.ofEpochMilli(ts)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("hh:mm a"))
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Wellness Score & Digest", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Text("Focus + Sleep + Rest Score & Smart Notification Summary", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Today's Opal-style Score (#33) + Focus Gems (#34)
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("TODAY'S WELLNESS SCORE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text("${today?.totalScore ?: 80} / 100", fontSize = 36.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("💎 ${settings.totalFocusGems} Focus Gems", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text("Reels today: ${today?.reelsWatchedCount ?: 0} • Auto-closed: ${today?.reelsAutoClosedCount ?: 0}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    ScoreBar("Focus Score", today?.focusScore ?: 80)
                    ScoreBar("Sleep Score (Last Pickup: $lastPickupStr)", today?.sleepScore ?: 85)
                    ScoreBar("Rest & Habit Score", today?.restScore ?: 80)
                }
            }
        }

        // Weekly Score & Screen Time History (#40)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("7-Day Score History (#40)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    val last7 = wellnessList.take(7).reversed()
                    if (last7.isEmpty()) {
                        Text("Usage data collect ho raha hai...", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(95.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            last7.forEach { day ->
                                val barFraction = (day.totalScore / 100f).coerceIn(0.15f, 1f)
                                val label = LocalDate.ofEpochDay(day.dateEpochDay).dayOfWeek.name.take(3)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    Text("${day.totalScore}", fontSize = 10.sp)
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height((60 * barFraction).dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                    Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    val topApps = usageMap.values.sortedByDescending { it.weeklyMinutes }.take(4)
                    if (topApps.isNotEmpty()) {
                        Text("Top Apps This Week", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                        topApps.forEach { stat ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(stat.packageName.substringAfterLast('.'), fontSize = 12.sp)
                                Text("Today ${stat.todayMinutes}m • Week ${stat.weeklyMinutes}m", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Smart Notification Digest (#54, #65, #19)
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
                            Text("Notification Digest & Filter (#54, #65)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("Noisy notifications silently yahan bundle hoti hain", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.notificationDigestEnabled,
                            onCheckedChange = { vm.setNotifDigest(it) }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        NotificationBucket.entries.forEach { bucket ->
                            FilterChip(
                                selected = selectedBucket == bucket,
                                onClick = { selectedBucket = bucket },
                                label = {
                                    Text(
                                        when (bucket) {
                                            NotificationBucket.DIGEST_SUMMARY -> "Summary"
                                            NotificationBucket.ESSENTIAL -> "Essential"
                                            NotificationBucket.BLOCKED -> "Blocked"
                                        },
                                        fontSize = 11.sp
                                    )
                                }
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { vm.clearNotifications() }) { Text("Clear") }
                    }
                }
            }
        }

        val filteredNotifs = notifications.filter { it.bucket == selectedBucket }
        if (filteredNotifs.isEmpty()) {
            item {
                Text(
                    "Is category mein koi notification nahi hai.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        } else {
            items(filteredNotifs.take(30), key = { it.id }) { item ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.appName, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                            Text(
                                Instant.ofEpochMilli(item.timestampMs).atZone(ZoneId.systemDefault())
                                    .format(DateTimeFormatter.ofPattern("HH:mm")),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (item.title.isNotBlank()) Text(item.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        if (item.text.isNotBlank()) Text(item.text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreBar(label: String, score: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 12.sp)
            Text("$score%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}
