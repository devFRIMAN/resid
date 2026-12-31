package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object WebhookStatus {
    const val SENT = "SENT"
    const val FAILED = "FAILED"
    const val FILTERED = "FILTERED"
    const val PENDING = "PENDING"
}

object OrderStatus {
    const val PENDING = "PENDING"
    const val CONFIRMED = "CONFIRMED"
    const val CANCELLED = "CANCELLED"
}

@Entity(tableName = "sms_logs")
data class SmsLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sender: String,
    val bankName: String?,
    val body: String,
    val amountRial: Long?,
    val amountToman: Long?,
    val isBankSms: Boolean,
    val isDeposit: Boolean,
    val webhookStatus: String,
    val httpCode: Int? = null,
    val statusDetail: String = "",
    val matchedOrderId: Long? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerName: String,
    val telegramUsername: String,
    val baseAmountToman: Long,
    val uniqueAmountToman: Long,
    val status: String = OrderStatus.PENDING,
    val matchedSmsId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
