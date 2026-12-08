package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface OperationsDao {
    @Query("SELECT * FROM production_logs WHERE factoryId = :factoryId ORDER BY logDateEpochMs DESC")
    fun observeProductionLogs(factoryId: Long): Flow<List<ProductionLogEntity>>

    @Query("SELECT * FROM production_logs WHERE factoryId = :factoryId ORDER BY logDateEpochMs DESC")
    suspend fun getProductionLogsList(factoryId: Long): List<ProductionLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProductionLog(log: ProductionLogEntity): Long

    @Query("DELETE FROM production_logs WHERE id = :id AND factoryId = :factoryId")
    suspend fun deleteProductionLog(id: Long, factoryId: Long)

    @Query("SELECT * FROM inventory_items WHERE factoryId = :factoryId ORDER BY name ASC")
    fun observeInventory(factoryId: Long): Flow<List<InventoryItemEntity>>

    @Query("SELECT * FROM inventory_items WHERE factoryId = :factoryId")
    suspend fun getInventoryList(factoryId: Long): List<InventoryItemEntity>

    @Query("SELECT * FROM inventory_items WHERE id = :id AND factoryId = :factoryId LIMIT 1")
    suspend fun getInventoryItem(id: Long, factoryId: Long): InventoryItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInventoryItem(item: InventoryItemEntity): Long

    @Update
    suspend fun updateInventoryItem(item: InventoryItemEntity)

    @Query("DELETE FROM inventory_items WHERE id = :id AND factoryId = :factoryId")
    suspend fun deleteInventoryItem(id: Long, factoryId: Long)

    @Query("SELECT * FROM stock_movements WHERE factoryId = :factoryId ORDER BY createdAt DESC LIMIT 100")
    fun observeStockMovements(factoryId: Long): Flow<List<StockMovementEntity>>

    @Insert
    suspend fun insertStockMovement(movement: StockMovementEntity): Long

    @Query("SELECT * FROM ie_bulletins WHERE factoryId = :factoryId ORDER BY createdAt DESC")
    fun observeIeBulletins(factoryId: Long): Flow<List<IeBulletinEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIeBulletin(bulletin: IeBulletinEntity): Long

    @Query("DELETE FROM ie_bulletins WHERE id = :id AND factoryId = :factoryId")
    suspend fun deleteIeBulletin(id: Long, factoryId: Long)

    @Query("SELECT * FROM quality_inspections WHERE factoryId = :factoryId ORDER BY inspectedAt DESC")
    fun observeQualityInspections(factoryId: Long): Flow<List<QualityInspectionEntity>>

    @Query("SELECT * FROM quality_inspections WHERE factoryId = :factoryId")
    suspend fun getQualityInspectionsList(factoryId: Long): List<QualityInspectionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQualityInspection(inspection: QualityInspectionEntity): Long

    @Query("DELETE FROM quality_inspections WHERE id = :id AND factoryId = :factoryId")
    suspend fun deleteQualityInspection(id: Long, factoryId: Long)
}
