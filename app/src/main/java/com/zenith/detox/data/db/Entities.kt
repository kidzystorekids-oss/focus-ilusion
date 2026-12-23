package com.zenith.detox.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class ProfileTag { ALL, WORK, PERSONAL }

enum class RuleType { SCHEDULE, ALLOW_ONLY, STRICT_LOCK }

enum class HabitReminderFrequency { DAILY, INTERVAL_2H, WEEKLY, MONTHLY, NONE }

enum class NotificationBucket { ESSENTIAL, DIGEST_SUMMARY, BLOCKED }

@Entity(tableName = "managed_apps")
data class ManagedAppEntity(
    @PrimaryKey val packageName: String,
    val originalName: String,
    val customName: String = "",
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val profileTag: ProfileTag = ProfileTag.ALL,
    val dailyLimitMinutes: Int = 0,          // 0 = unlimited
    val dailyOpenLimit: Int = 0,           // 0 = unlimited
    val opensToday: Int = 0,
    val lastOpenCountDay: Long = 0L,
    val allowDuringAllowOnly: Boolean = false,
    val enableBreatheDelay: Boolean = false,
    val enableUsageBreaker: Boolean = false,
    val strictReelsBlock: Boolean = false,
    val enableReelEndGate: Boolean = false, // 7s pause + 5s auto-close on YT/IG/FB reels
    val askEntryTimePrompt: Boolean = false,// Zen Detox App Entry Time Prompt
    val cooldownMinutes: Int = 0,           // Cooldown after session time ends
    val priorityOrder: Int = 0
) {
    val displayName: String
        get() = customName.ifBlank { originalName }
}

@Entity(tableName = "focus_rules")
data class FocusRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val ruleType: RuleType = RuleType.SCHEDULE,
    val startMinuteOfDay: Int = 9 * 60,     // 09:00
    val endMinuteOfDay: Int = 17 * 60,      // 17:00
    val daysMask: Int = 0b1111111,          // Mon..Sun bitmask
    val targetPackagesCsv: String = "",
    val isHardMode: Boolean = true,         // #38 No Way Out
    val blockNotifications: Boolean = true, // #19
    val isEnabled: Boolean = true,
    val lockedUntilEpochMs: Long = 0L
)

@Entity(tableName = "blocked_domains")
data class BlockedDomainEntity(
    @PrimaryKey val domain: String,
    val category: String = "CUSTOM", // ADULT, SOCIAL, CUSTOM
    val isEnabled: Boolean = true
)

@Entity(tableName = "habit_goals")
data class HabitGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val colorHex: Long = 0xFF6EE7B7,
    val iconKey: String = "target"
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long? = null,
    val title: String,
    val isBadHabit: Boolean = false,        // true = break bad habit, false = build good habit
    val iconKey: String = "check",
    val colorHex: Long = 0xFF6EE7B7,
    val ringStyle: String = "SOLID",        // SOLID, SEGMENTED, GLOW
    val reminderFrequency: HabitReminderFrequency = HabitReminderFrequency.DAILY,
    val reminderHour: Int = 8,
    val reminderMinute: Int = 0,
    val smartSuppress: Boolean = true,      // #23 stop reminding once done today
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "habit_completions",
    foreignKeys = [
        ForeignKey(
            entity = HabitEntity::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("habitId"), Index("dateEpochDay")]
)
data class HabitCompletionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val dateEpochDay: Long,
    val completedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_wellness")
data class DailyWellnessEntity(
    @PrimaryKey val dateEpochDay: Long,
    val focusScore: Int = 80,
    val sleepScore: Int = 80,
    val restScore: Int = 80,
    val totalScore: Int = 80,
    val totalScreenTimeMs: Long = 0L,
    val reelsWatchedCount: Int = 0,
    val reelsAutoClosedCount: Int = 0,
    val lastNightPickupEpochMs: Long = 0L,
    val focusGemsEarned: Int = 0
)

@Entity(tableName = "captured_notifications")
data class CapturedNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val appName: String,
    val title: String,
    val text: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val bucket: NotificationBucket = NotificationBucket.DIGEST_SUMMARY,
    val isRead: Boolean = false
)
