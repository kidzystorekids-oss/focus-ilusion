package com.zenith.detox.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ManagedAppDao {
    @Query("SELECT * FROM managed_apps ORDER BY priorityOrder DESC, originalName ASC")
    fun observeAll(): Flow<List<ManagedAppEntity>>

    @Query("SELECT * FROM managed_apps")
    suspend fun getAllSync(): List<ManagedAppEntity>

    @Query("SELECT * FROM managed_apps WHERE packageName = :pkg LIMIT 1")
    suspend fun getByPackage(pkg: String): ManagedAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: ManagedAppEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(apps: List<ManagedAppEntity>)

    @Query("DELETE FROM managed_apps WHERE packageName = :pkg")
    suspend fun deleteByPackage(pkg: String)
}

@Dao
interface FocusRuleDao {
    @Query("SELECT * FROM focus_rules ORDER BY id DESC")
    fun observeAll(): Flow<List<FocusRuleEntity>>

    @Query("SELECT * FROM focus_rules WHERE isEnabled = 1")
    suspend fun getEnabledSync(): List<FocusRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: FocusRuleEntity): Long

    @Delete
    suspend fun delete(rule: FocusRuleEntity)
}

@Dao
interface BlockedDomainDao {
    @Query("SELECT * FROM blocked_domains ORDER BY category ASC, domain ASC")
    fun observeAll(): Flow<List<BlockedDomainEntity>>

    @Query("SELECT domain FROM blocked_domains WHERE isEnabled = 1")
    suspend fun getEnabledDomainsSync(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(domain: BlockedDomainEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreAll(domains: List<BlockedDomainEntity>)

    @Delete
    suspend fun delete(domain: BlockedDomainEntity)
}

@Dao
interface HabitGoalDao {
    @Query("SELECT * FROM habit_goals ORDER BY id ASC")
    fun observeAll(): Flow<List<HabitGoalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(goal: HabitGoalEntity): Long

    @Delete
    suspend fun delete(goal: HabitGoalEntity)
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY createdAtEpochMs ASC")
    fun observeAll(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits")
    suspend fun getAllSync(): List<HabitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(habit: HabitEntity): Long

    @Update
    suspend fun update(habit: HabitEntity)

    @Delete
    suspend fun delete(habit: HabitEntity)
}

@Dao
interface HabitCompletionDao {
    @Query("SELECT * FROM habit_completions WHERE dateEpochDay >= :fromDay ORDER BY dateEpochDay DESC")
    fun observeSince(fromDay: Long): Flow<List<HabitCompletionEntity>>

    @Query("SELECT * FROM habit_completions WHERE dateEpochDay = :day")
    suspend fun getForDaySync(day: Long): List<HabitCompletionEntity>

    @Query("SELECT * FROM habit_completions WHERE habitId = :habitId AND dateEpochDay = :day LIMIT 1")
    suspend fun getForHabitAndDay(habitId: Long, day: Long): HabitCompletionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(completion: HabitCompletionEntity)

    @Query("DELETE FROM habit_completions WHERE habitId = :habitId AND dateEpochDay = :day")
    suspend fun deleteForHabitAndDay(habitId: Long, day: Long)
}

@Dao
interface DailyWellnessDao {
    @Query("SELECT * FROM daily_wellness ORDER BY dateEpochDay DESC LIMIT 30")
    fun observeRecent(): Flow<List<DailyWellnessEntity>>

    @Query("SELECT * FROM daily_wellness WHERE dateEpochDay = :day LIMIT 1")
    suspend fun getDaySync(day: Long): DailyWellnessEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(wellness: DailyWellnessEntity)
}

@Dao
interface CapturedNotificationDao {
    @Query("SELECT * FROM captured_notifications ORDER BY timestampMs DESC LIMIT 200")
    fun observeRecent(): Flow<List<CapturedNotificationEntity>>

    @Insert
    suspend fun insert(item: CapturedNotificationEntity)

    @Query("UPDATE captured_notifications SET isRead = 1")
    suspend fun markAllRead()

    @Query("DELETE FROM captured_notifications")
    suspend fun clearAll()
}
