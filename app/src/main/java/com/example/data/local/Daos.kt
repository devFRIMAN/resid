package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SmsLogDao {
    @Query("SELECT * FROM sms_logs ORDER BY timestamp DESC")
    fun observeAllLogs(): Flow<List<SmsLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: SmsLogEntity): Long

    @Update
    suspend fun updateLog(log: SmsLogEntity)

    @Query("SELECT * FROM sms_logs WHERE isBankSms = 1 AND isDeposit = 1 AND amountToman = :amountToman ORDER BY timestamp DESC LIMIT 1")
    suspend fun findLatestDepositByToman(amountToman: Long): SmsLogEntity?

    @Query("DELETE FROM sms_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM sms_logs")
    suspend fun clearAll()
}

@Dao
interface OrderDao {
    @Query("SELECT * FROM orders ORDER BY createdAt DESC")
    fun observeAllOrders(): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders WHERE status = :status ORDER BY createdAt DESC")
    suspend fun getOrdersByStatus(status: String): List<OrderEntity>

    @Query("SELECT * FROM orders WHERE status = 'PENDING' AND uniqueAmountToman = :amountToman ORDER BY createdAt ASC LIMIT 1")
    suspend fun findPendingOrderByAmount(amountToman: Long): OrderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: OrderEntity): Long

    @Update
    suspend fun updateOrder(order: OrderEntity)

    @Query("DELETE FROM orders WHERE id = :id")
    suspend fun deleteById(id: Long)
}
