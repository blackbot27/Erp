package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AdminFinanceDao {
    @Query("SELECT * FROM commercial_docs WHERE factoryId = :factoryId ORDER BY createdAt DESC")
    fun observeCommercialDocs(factoryId: Long): Flow<List<CommercialDocEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCommercialDoc(doc: CommercialDocEntity): Long

    @Update
    suspend fun updateCommercialDoc(doc: CommercialDocEntity)

    @Query("DELETE FROM commercial_docs WHERE id = :id AND factoryId = :factoryId")
    suspend fun deleteCommercialDoc(id: Long, factoryId: Long)

    @Query("SELECT * FROM employees WHERE factoryId = :factoryId ORDER BY fullName ASC")
    fun observeEmployees(factoryId: Long): Flow<List<EmployeeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEmployee(employee: EmployeeEntity): Long

    @Update
    suspend fun updateEmployee(employee: EmployeeEntity)

    @Query("DELETE FROM employees WHERE id = :id AND factoryId = :factoryId")
    suspend fun deleteEmployee(id: Long, factoryId: Long)

    @Query("SELECT * FROM finance_transactions WHERE factoryId = :factoryId ORDER BY txDateEpochMs DESC")
    fun observeFinanceTransactions(factoryId: Long): Flow<List<FinanceTransactionEntity>>

    @Query("SELECT * FROM finance_transactions WHERE factoryId = :factoryId")
    suspend fun getFinanceTransactionsList(factoryId: Long): List<FinanceTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFinanceTransaction(tx: FinanceTransactionEntity): Long

    @Update
    suspend fun updateFinanceTransaction(tx: FinanceTransactionEntity)

    @Query("DELETE FROM finance_transactions WHERE id = :id AND factoryId = :factoryId")
    suspend fun deleteFinanceTransaction(id: Long, factoryId: Long)
}
