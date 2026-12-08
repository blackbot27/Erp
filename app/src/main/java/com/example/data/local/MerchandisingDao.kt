package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MerchandisingDao {
    @Query("SELECT * FROM buyers WHERE factoryId = :factoryId ORDER BY name ASC")
    fun observeBuyers(factoryId: Long): Flow<List<BuyerEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBuyer(buyer: BuyerEntity): Long

    @Query("DELETE FROM buyers WHERE id = :id AND factoryId = :factoryId")
    suspend fun deleteBuyer(id: Long, factoryId: Long)

    @Query("SELECT * FROM suppliers WHERE factoryId = :factoryId ORDER BY name ASC")
    fun observeSuppliers(factoryId: Long): Flow<List<SupplierEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupplier(supplier: SupplierEntity): Long

    @Query("DELETE FROM suppliers WHERE id = :id AND factoryId = :factoryId")
    suspend fun deleteSupplier(id: Long, factoryId: Long)

    @Query("SELECT * FROM orders WHERE factoryId = :factoryId ORDER BY createdAt DESC")
    fun observeOrders(factoryId: Long): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders WHERE factoryId = :factoryId")
    suspend fun getOrdersList(factoryId: Long): List<OrderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: OrderEntity): Long

    @Update
    suspend fun updateOrder(order: OrderEntity)

    @Query("DELETE FROM orders WHERE id = :id AND factoryId = :factoryId")
    suspend fun deleteOrder(id: Long, factoryId: Long)

    @Query("SELECT * FROM tna_milestones WHERE factoryId = :factoryId ORDER BY dueDateEpochMs ASC")
    fun observeTnaMilestones(factoryId: Long): Flow<List<TnaMilestoneEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTnaMilestone(milestone: TnaMilestoneEntity): Long

    @Update
    suspend fun updateTnaMilestone(milestone: TnaMilestoneEntity)

    @Query("DELETE FROM tna_milestones WHERE orderId = :orderId AND factoryId = :factoryId")
    suspend fun deleteTnaForOrder(orderId: Long, factoryId: Long)

    @Query("SELECT * FROM costings WHERE factoryId = :factoryId ORDER BY updatedAt DESC")
    fun observeCostings(factoryId: Long): Flow<List<CostingEntity>>

    @Query("SELECT * FROM costings WHERE factoryId = :factoryId")
    suspend fun getCostingsList(factoryId: Long): List<CostingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCosting(costing: CostingEntity): Long

    @Query("DELETE FROM costings WHERE id = :id AND factoryId = :factoryId")
    suspend fun deleteCosting(id: Long, factoryId: Long)

    @Query("SELECT * FROM fabric_consumptions WHERE factoryId = :factoryId ORDER BY updatedAt DESC")
    fun observeFabricConsumptions(factoryId: Long): Flow<List<FabricConsumptionEntity>>

    @Query("SELECT * FROM fabric_consumptions WHERE factoryId = :factoryId")
    suspend fun getFabricConsumptionsList(factoryId: Long): List<FabricConsumptionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFabricConsumption(item: FabricConsumptionEntity): Long

    @Query("DELETE FROM fabric_consumptions WHERE id = :id AND factoryId = :factoryId")
    suspend fun deleteFabricConsumption(id: Long, factoryId: Long)
}
