package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AuthFactoryDao {
    @Query("SELECT * FROM factories ORDER BY createdAt DESC")
    fun observeAllFactories(): Flow<List<FactoryEntity>>

    @Query("SELECT * FROM factories WHERE id = :factoryId LIMIT 1")
    fun observeFactory(factoryId: Long): Flow<FactoryEntity?>

    @Query("SELECT * FROM factories WHERE id = :factoryId LIMIT 1")
    suspend fun getFactoryById(factoryId: Long): FactoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFactory(factory: FactoryEntity): Long

    @Update
    suspend fun updateFactory(factory: FactoryEntity)

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun getUserById(userId: Long): UserEntity?

    @Query("SELECT * FROM users WHERE factoryId = :factoryId ORDER BY createdAt DESC")
    fun observeUsersByFactory(factoryId: Long): Flow<List<UserEntity>>

    @Query("SELECT COUNT(*) FROM users WHERE factoryId = :factoryId")
    suspend fun countUsersInFactory(factoryId: Long): Int

    @Query("SELECT COUNT(*) FROM users")
    fun observeTotalUserCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: UserEntity): Long

    @Update
    suspend fun updateUser(user: UserEntity)

    @Query("DELETE FROM users WHERE id = :userId AND factoryId = :factoryId")
    suspend fun deleteUser(userId: Long, factoryId: Long)

    @Query("SELECT * FROM production_units WHERE factoryId = :factoryId ORDER BY unitName ASC")
    fun observeUnits(factoryId: Long): Flow<List<ProductionUnitEntity>>

    @Query("SELECT COUNT(*) FROM production_units WHERE factoryId = :factoryId")
    suspend fun countUnitsInFactory(factoryId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnit(unit: ProductionUnitEntity): Long

    @Query("DELETE FROM production_units WHERE id = :id AND factoryId = :factoryId")
    suspend fun deleteUnit(id: Long, factoryId: Long)

    @Query("SELECT * FROM departments WHERE factoryId = :factoryId ORDER BY name ASC")
    fun observeDepartments(factoryId: Long): Flow<List<DepartmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDepartment(dept: DepartmentEntity): Long

    @Query("DELETE FROM departments WHERE id = :id AND factoryId = :factoryId")
    suspend fun deleteDepartment(id: Long, factoryId: Long)

    @Query("SELECT * FROM audit_logs WHERE factoryId = :factoryId ORDER BY createdAt DESC LIMIT 150")
    fun observeAuditLogs(factoryId: Long): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY createdAt DESC LIMIT 200")
    fun observeAllAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert
    suspend fun insertAuditLog(log: AuditLogEntity): Long

    @Query("SELECT * FROM notifications WHERE factoryId = :factoryId ORDER BY createdAt DESC LIMIT 60")
    fun observeNotifications(factoryId: Long): Flow<List<NotificationEntity>>

    @Insert
    suspend fun insertNotification(notification: NotificationEntity): Long

    @Query("UPDATE notifications SET isRead = 1 WHERE factoryId = :factoryId")
    suspend fun markAllNotificationsRead(factoryId: Long)

    @Query("SELECT * FROM platform_settings WHERE id = 1 LIMIT 1")
    fun observePlatformSettings(): Flow<PlatformSettingsEntity?>

    @Query("SELECT * FROM platform_settings WHERE id = 1 LIMIT 1")
    suspend fun getPlatformSettings(): PlatformSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlatformSettings(settings: PlatformSettingsEntity)
}
