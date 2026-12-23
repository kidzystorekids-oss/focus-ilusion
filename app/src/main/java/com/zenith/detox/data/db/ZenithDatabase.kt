package com.zenith.detox.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ZenithConverters {
    @TypeConverter fun fromProfileTag(v: ProfileTag): String = v.name
    @TypeConverter fun toProfileTag(v: String): ProfileTag = runCatching { ProfileTag.valueOf(v) }.getOrDefault(ProfileTag.ALL)

    @TypeConverter fun fromRuleType(v: RuleType): String = v.name
    @TypeConverter fun toRuleType(v: String): RuleType = runCatching { RuleType.valueOf(v) }.getOrDefault(RuleType.SCHEDULE)

    @TypeConverter fun fromReminderFreq(v: HabitReminderFrequency): String = v.name
    @TypeConverter fun toReminderFreq(v: String): HabitReminderFrequency = runCatching { HabitReminderFrequency.valueOf(v) }.getOrDefault(HabitReminderFrequency.DAILY)

    @TypeConverter fun fromNotifBucket(v: NotificationBucket): String = v.name
    @TypeConverter fun toNotifBucket(v: String): NotificationBucket = runCatching { NotificationBucket.valueOf(v) }.getOrDefault(NotificationBucket.DIGEST_SUMMARY)
}

@Database(
    entities = [
        ManagedAppEntity::class,
        FocusRuleEntity::class,
        BlockedDomainEntity::class,
        HabitGoalEntity::class,
        HabitEntity::class,
        HabitCompletionEntity::class,
        DailyWellnessEntity::class,
        CapturedNotificationEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(ZenithConverters::class)
abstract class ZenithDatabase : RoomDatabase() {
    abstract fun managedAppDao(): ManagedAppDao
    abstract fun focusRuleDao(): FocusRuleDao
    abstract fun blockedDomainDao(): BlockedDomainDao
    abstract fun habitGoalDao(): HabitGoalDao
    abstract fun habitDao(): HabitDao
    abstract fun habitCompletionDao(): HabitCompletionDao
    abstract fun dailyWellnessDao(): DailyWellnessDao
    abstract fun capturedNotificationDao(): CapturedNotificationDao

    companion object {
        @Volatile
        private var INSTANCE: ZenithDatabase? = null

        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE managed_apps ADD COLUMN askEntryTimePrompt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE managed_apps ADD COLUMN cooldownMinutes INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): ZenithDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ZenithDatabase::class.java,
                    "zenith_detox.db"
                ).addMigrations(MIGRATION_1_2).build().also { db ->
                    INSTANCE = db
                    CoroutineScope(Dispatchers.IO).launch {
                        seedDefaultsIfEmpty(db)
                    }
                }
            }
        }

        private suspend fun seedDefaultsIfEmpty(db: ZenithDatabase) {
            if (db.blockedDomainDao().getEnabledDomainsSync().isEmpty()) {
                val defaults = listOf(
                    BlockedDomainEntity("pornhub.com", "ADULT", true),
                    BlockedDomainEntity("xvideos.com", "ADULT", true),
                    BlockedDomainEntity("xnxx.com", "ADULT", true),
                    BlockedDomainEntity("xhamster.com", "ADULT", true),
                    BlockedDomainEntity("redtube.com", "ADULT", true),
                    BlockedDomainEntity("youporn.com", "ADULT", true),
                    BlockedDomainEntity("onlyfans.com", "ADULT", true),
                    BlockedDomainEntity("tiktok.com", "SOCIAL", false),
                    BlockedDomainEntity("instagram.com", "SOCIAL", false),
                    BlockedDomainEntity("facebook.com", "SOCIAL", false),
                    BlockedDomainEntity("reddit.com", "SOCIAL", false)
                )
                db.blockedDomainDao().insertIgnoreAll(defaults)
            }
            if (db.habitDao().getAllSync().isEmpty()) {
                val goalId = db.habitGoalDao().upsert(
                    HabitGoalEntity(title = "Digital Balance & Health", colorHex = 0xFF6EE7B7, iconKey = "fitness")
                )
                db.habitDao().upsert(
                    HabitEntity(
                        goalId = goalId,
                        title = "No Reels Before Noon",
                        isBadHabit = true,
                        iconKey = "block",
                        colorHex = 0xFFF87171,
                        ringStyle = "SOLID",
                        reminderFrequency = HabitReminderFrequency.DAILY,
                        reminderHour = 9,
                        reminderMinute = 0,
                        smartSuppress = true
                    )
                )
                db.habitDao().upsert(
                    HabitEntity(
                        goalId = goalId,
                        title = "20 Min Deep Reading",
                        isBadHabit = false,
                        iconKey = "book",
                        colorHex = 0xFF60A5FA,
                        ringStyle = "SEGMENTED",
                        reminderFrequency = HabitReminderFrequency.DAILY,
                        reminderHour = 20,
                        reminderMinute = 0,
                        smartSuppress = true
                    )
                )
                db.habitDao().upsert(
                    HabitEntity(
                        goalId = goalId,
                        title = "Drink Water (2L)",
                        isBadHabit = false,
                        iconKey = "water",
                        colorHex = 0xFF34D399,
                        ringStyle = "GLOW",
                        reminderFrequency = HabitReminderFrequency.INTERVAL_2H,
                        reminderHour = 10,
                        reminderMinute = 0,
                        smartSuppress = true
                    )
                )
            }
            if (db.focusRuleDao().getEnabledSync().isEmpty()) {
                db.focusRuleDao().upsert(
                    FocusRuleEntity(
                        name = "Night Wind-Down Lock",
                        ruleType = RuleType.SCHEDULE,
                        startMinuteOfDay = 23 * 60,
                        endMinuteOfDay = 7 * 60,
                        targetPackagesCsv = "com.instagram.android,com.google.android.youtube,com.facebook.katana,com.snapchat.android",
                        isHardMode = true,
                        blockNotifications = true,
                        isEnabled = false
                    )
                )
            }
        }
    }
}
