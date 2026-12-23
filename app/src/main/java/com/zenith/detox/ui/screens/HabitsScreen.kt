package com.zenith.detox.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.WaterDrop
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenith.detox.data.db.HabitEntity
import com.zenith.detox.data.db.HabitReminderFrequency
import com.zenith.detox.ui.ZenithViewModel
import com.zenith.detox.ui.components.ConfettiBurst
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HabitsScreen(vm: ZenithViewModel) {
    val habits by vm.habits.collectAsState()
    val goals by vm.habitGoals.collectAsState()
    val completions by vm.recentCompletions.collectAsState()
    val completedToday by vm.todayCompletedHabitIds.collectAsState()
    val confettiKey by vm.confettiCounter.collectAsState()

    var showAddHabit by remember { mutableStateOf(false) }
    var showAddGoal by remember { mutableStateOf(false) }
    var inspectedDate by remember { mutableStateOf<LocalDate?>(null) }

    val today = LocalDate.now()
    val currentMonth = YearMonth.from(today)

    // Insights (#25)
    val perfectDays = remember(completions, habits) {
        if (habits.isEmpty()) 0 else completions.groupBy { it.dateEpochDay }.count { it.value.size >= habits.size }
    }
    val completionRateWeek = remember(completions, habits) {
        if (habits.isEmpty()) 0 else {
            val from = today.toEpochDay() - 6
            val done = completions.count { it.dateEpochDay >= from }
            ((done * 100) / (habits.size * 7)).coerceIn(0, 100)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Habits & Goals", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("Build good, break bad • Smart suppression active", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { showAddGoal = true }) { Text("+ Goal") }
                        Button(onClick = { showAddHabit = true }) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Text(" Habit")
                        }
                    }
                }
            }

            // Deep Habit Insights (#25)
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    InsightMiniCard("Done Today", "${completedToday.size}/${habits.size}", Modifier.weight(1f))
                    InsightMiniCard("Perfect Days", "$perfectDays", Modifier.weight(1f))
                    InsightMiniCard("7-Day Rate", "$completionRateWeek%", Modifier.weight(1f))
                }
            }

            // Goal Groups (#21) + Habit List (#20, #26, #27, #28)
            val grouped = habits.groupBy { it.goalId }
            grouped.forEach { (goalId, groupHabits) ->
                val goalTitle = goals.find { it.id == goalId }?.title ?: "General Habits"
                item {
                    Text(
                        text = goalTitle.uppercase(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                items(groupHabits, key = { it.id }) { habit ->
                    HabitRowCard(
                        habit = habit,
                        isDoneToday = habit.id in completedToday,
                        onToggle = { vm.toggleHabitToday(habit) },
                        onDelete = { vm.deleteHabit(habit) }
                    )
                }
            }

            // Calendar History Heatmap (#24) — Long press any day to inspect
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "${currentMonth.month.name} ${currentMonth.year} • Long-press day",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        val daysInMonth = currentMonth.lengthOfMonth()
                        val rows = (1..daysInMonth).chunked(7)
                        rows.forEach { week ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                week.forEach { dayNum ->
                                    val date = currentMonth.atDay(dayNum)
                                    val count = completions.count { it.dateEpochDay == date.toEpochDay() }
                                    val intensity = if (habits.isEmpty()) 0f else (count.toFloat() / habits.size).coerceIn(0f, 1f)
                                    val boxColor = if (count == 0) {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f + 0.75f * intensity)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(boxColor)
                                            .combinedClickable(
                                                onClick = { inspectedDate = date },
                                                onLongClick = { inspectedDate = date }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("$dayNum", fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                                repeat(7 - week.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Celebration ONLY Confetti (#28 — no shareable badge cards)
        ConfettiBurst(triggerKey = confettiKey)
    }

    inspectedDate?.let { date ->
        val dayCompletions = completions.filter { it.dateEpochDay == date.toEpochDay() }.map { it.habitId }.toSet()
        val doneNames = habits.filter { it.id in dayCompletions }.map { it.title }
        AlertDialog(
            onDismissRequest = { inspectedDate = null },
            title = { Text("Habits on $date") },
            text = {
                if (doneNames.isEmpty()) {
                    Text("Is din koi habit complete log nahi hui.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        doneNames.forEach { Text("✓ $it") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { inspectedDate = null }) { Text("Close") } }
        )
    }

    if (showAddGoal) {
        var goalTitle by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddGoal = false },
            title = { Text("New Habit Goal (#21)") },
            text = {
                OutlinedTextField(
                    value = goalTitle,
                    onValueChange = { goalTitle = it },
                    label = { Text("Goal (e.g. Exam Prep, Fitness)") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.addGoal(goalTitle, 0xFF6EE7B7)
                    showAddGoal = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showAddGoal = false }) { Text("Cancel") } }
        )
    }

    if (showAddHabit) {
        AddHabitDialog(
            goals = goals.map { it.id to it.title },
            onDismiss = { showAddHabit = false },
            onCreate = { title, goalId, isBad, icon, color, ring, freq, hr, smartSuppress ->
                vm.addHabit(title, goalId, isBad, icon, color, ring, freq, hr, 0, smartSuppress)
                showAddHabit = false
            }
        )
    }
}

@Composable
private fun InsightMiniCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun HabitRowCard(
    habit: HabitEntity,
    isDoneToday: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = Color(habit.colorHex)
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle() }
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(if (isDoneToday) accent else Color.Transparent)
                    .border(2.dp, accent, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isDoneToday) Icons.Default.Check else habitIconForKey(habit.iconKey),
                    contentDescription = null,
                    tint = if (isDoneToday) Color(0xFF0A0C10) else accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.size(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    habit.title,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
                Text(
                    "${if (habit.isBadHabit) "Break Bad" else "Build Good"} • Streak ${habit.currentStreak}d (Best ${habit.bestStreak}d) • ${habit.reminderFrequency.name}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete habit", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

private fun habitIconForKey(key: String): ImageVector = when (key) {
    "water" -> Icons.Default.WaterDrop
    "book" -> Icons.Default.MenuBook
    "fitness" -> Icons.Default.DirectionsRun
    "mind" -> Icons.Default.SelfImprovement
    "block" -> Icons.Default.Block
    else -> Icons.Default.Check
}

@Composable
private fun AddHabitDialog(
    goals: List<Pair<Long, String>>,
    onDismiss: () -> Unit,
    onCreate: (String, Long?, Boolean, String, Long, String, HabitReminderFrequency, Int, Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedGoalId by remember { mutableStateOf(goals.firstOrNull()?.first) }
    var isBadHabit by remember { mutableStateOf(false) }
    var selectedIcon by remember { mutableStateOf("check") }
    var selectedColor by remember { mutableStateOf(0xFF6EE7B7L) }
    var selectedRing by remember { mutableStateOf("SOLID") }
    var freq by remember { mutableStateOf(HabitReminderFrequency.DAILY) }
    var smartSuppress by remember { mutableStateOf(true) }

    val icons = listOf("check", "water", "book", "fitness", "mind", "block")
    val colors = listOf(0xFF6EE7B7L, 0xFF60A5FAL, 0xFFFBBF24L, 0xFFF472B6L, 0xFFF87171L)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Habit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Habit Name") })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Bad Habit to Break (#20)")
                    Switch(checked = isBadHabit, onCheckedChange = { isBadHabit = it })
                }
                if (goals.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        goals.take(3).forEach { (id, name) ->
                            FilterChip(
                                selected = selectedGoalId == id,
                                onClick = { selectedGoalId = id },
                                label = { Text(name.take(12), fontSize = 11.sp) }
                            )
                        }
                    }
                }
                Text("Icon (#27) & Color (#26)", fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    icons.forEach { key ->
                        FilterChip(
                            selected = selectedIcon == key,
                            onClick = { selectedIcon = key },
                            label = { Icon(habitIconForKey(key), contentDescription = key, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    colors.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(if (selectedColor == hex) 2.dp else 0.dp, Color.White, CircleShape)
                                .clickable { selectedColor = hex }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(HabitReminderFrequency.DAILY, HabitReminderFrequency.INTERVAL_2H, HabitReminderFrequency.WEEKLY).forEach { f ->
                        FilterChip(
                            selected = freq == f,
                            onClick = { freq = f },
                            label = { Text(f.name.replace("_", " "), fontSize = 10.sp) }
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Smart Suppress (#23)", fontSize = 12.sp)
                    Switch(checked = smartSuppress, onCheckedChange = { smartSuppress = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onCreate(title, selectedGoalId, isBadHabit, selectedIcon, selectedColor, selectedRing, freq, 9, smartSuppress)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
