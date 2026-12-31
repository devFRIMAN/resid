package com.example.data.repository

import com.example.data.local.OrderDao
import com.example.data.local.OrderEntity
import com.example.data.local.OrderStatus
import com.example.data.local.SmsLogDao
import com.example.data.local.SmsLogEntity
import com.example.data.local.WebhookStatus
import com.example.data.network.WebhookClient
import com.example.data.network.WebhookResult
import com.example.data.preferences.SettingsDataStore
import com.example.data.preferences.WebhookSettings
import com.example.domain.IranianBankSmsParser
import com.example.domain.PersianFormatters
import kotlinx.coroutines.flow.Flow

data class RelayOutcome(
    val logId: Long,
    val status: String,
    val message: String,
    val matchedOrderId: Long? = null
)

class ResidBanRepository(
    private val smsLogDao: SmsLogDao,
    private val orderDao: OrderDao,
    private val settingsDataStore: SettingsDataStore,
    private val webhookClient: WebhookClient
) {
    val allSmsLogs: Flow<List<SmsLogEntity>> = smsLogDao.observeAllLogs()
    val allOrders: Flow<List<OrderEntity>> = orderDao.observeAllOrders()
    val settings: Flow<WebhookSettings> = settingsDataStore.settingsFlow

    suspend fun saveSettings(
        webhookUrl: String,
        secretKey: String,
        autoSendOnShare: Boolean,
        customKeywordsRaw: String
    ) {
        settingsDataStore.saveSettings(
            webhookUrl = webhookUrl,
            secretKey = secretKey,
            autoSendOnShare = autoSendOnShare,
            customKeywordsRaw = customKeywordsRaw
        )
    }

    suspend fun testWebhook(webhookUrl: String, secretKey: String): WebhookResult {
        return webhookClient.sendSmsPayload(
            webhookUrl = webhookUrl,
            secretKey = secretKey,
            sender = "ResidBanTest",
            body = "تست اتصال وب‌هوک رسیدبان - واریز آزمایشی 10,000 ریال"
        )
    }

    suspend fun processAndRelaySms(
        sender: String,
        body: String
    ): RelayOutcome {
        val currentSettings = settingsDataStore.getSnapshot()
        val parsed = IranianBankSmsParser.parse(
            sender = sender,
            body = body,
            customBankKeywords = currentSettings.customBankKeywords
        )

        if (!parsed.shouldForwardToBot) {
            val reason = when {
                !parsed.isBankSms -> "پیامک شخصی یا تبلیغاتی است (بانک ایرانی شناسایی نشد) و ارسال نشد."
                parsed.isWithdrawalOnly -> "پیامک برداشت/خرید است و برای ربات ارسال نشد."
                else -> "کلیدواژه واریز در پیامک یافت نشد و ارسال نشد."
            }
            val id = smsLogDao.insertLog(
                SmsLogEntity(
                    sender = parsed.sender.ifBlank { "نامشخص" },
                    bankName = parsed.matchedBankName,
                    body = parsed.body,
                    amountRial = parsed.amountRial,
                    amountToman = parsed.amountToman,
                    isBankSms = parsed.isBankSms,
                    isDeposit = parsed.isDeposit,
                    webhookStatus = WebhookStatus.FILTERED,
                    statusDetail = reason
                )
            )
            return RelayOutcome(logId = id, status = WebhookStatus.FILTERED, message = reason)
        }

        // Check if any pending order matches this exact Toman amount
        var matchedOrderId: Long? = null
        val matchedOrder = parsed.amountToman?.let { toman ->
            orderDao.findPendingOrderByAmount(toman)
        }

        val initialLog = SmsLogEntity(
            sender = parsed.sender.ifBlank { parsed.matchedBankName ?: "بانک" },
            bankName = parsed.matchedBankName,
            body = parsed.body,
            amountRial = parsed.amountRial,
            amountToman = parsed.amountToman,
            isBankSms = true,
            isDeposit = true,
            webhookStatus = WebhookStatus.PENDING,
            statusDetail = "در حال ارسال به وب‌هوک ربات...",
            matchedOrderId = matchedOrder?.id
        )
        val logId = smsLogDao.insertLog(initialLog)

        if (matchedOrder != null) {
            matchedOrderId = matchedOrder.id
            orderDao.updateOrder(
                matchedOrder.copy(
                    status = OrderStatus.CONFIRMED,
                    matchedSmsId = logId,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

        if (!currentSettings.isConfigured) {
            val detail = "در SQLite ثبت شد؛ برای ارسال خودکار، نشانی وب‌هوک ربات را در تنظیمات وارد کنید."
            smsLogDao.updateLog(
                initialLog.copy(
                    id = logId,
                    webhookStatus = WebhookStatus.PENDING,
                    statusDetail = detail,
                    matchedOrderId = matchedOrderId
                )
            )
            return RelayOutcome(
                logId = logId,
                status = WebhookStatus.PENDING,
                message = if (matchedOrderId != null) {
                    "سفارش #${PersianFormatters.toPersianDigits(matchedOrderId.toString())} تایید شد. $detail"
                } else {
                    detail
                },
                matchedOrderId = matchedOrderId
            )
        }

        return dispatchWebhookForLog(
            log = initialLog.copy(id = logId, matchedOrderId = matchedOrderId),
            settings = currentSettings
        )
    }

    suspend fun retrySmsWebhook(log: SmsLogEntity): RelayOutcome {
        val currentSettings = settingsDataStore.getSnapshot()
        if (!currentSettings.isConfigured) {
            return RelayOutcome(
                logId = log.id,
                status = WebhookStatus.PENDING,
                message = "ابتدا نشانی وب‌هوک و کلید امنیتی ربات را در تب تنظیمات ذخیره کنید."
            )
        }
        return dispatchWebhookForLog(log, currentSettings)
    }

    private suspend fun dispatchWebhookForLog(
        log: SmsLogEntity,
        settings: WebhookSettings
    ): RelayOutcome {
        val result = webhookClient.sendSmsPayload(
            webhookUrl = settings.webhookUrl,
            secretKey = settings.secretKey,
            sender = log.sender,
            body = log.body
        )

        return when (result) {
            is WebhookResult.Success -> {
                val msg = "ارسال موفق به ربات (HTTP ${result.httpCode} • ${result.latencyMs}ms)"
                smsLogDao.updateLog(
                    log.copy(
                        webhookStatus = WebhookStatus.SENT,
                        httpCode = result.httpCode,
                        statusDetail = msg
                    )
                )
                RelayOutcome(
                    logId = log.id,
                    status = WebhookStatus.SENT,
                    message = if (log.matchedOrderId != null) {
                        "واریز به ربات ارسال شد و سفارش #${PersianFormatters.toPersianDigits(log.matchedOrderId.toString())} تایید گردید."
                    } else {
                        msg
                    },
                    matchedOrderId = log.matchedOrderId
                )
            }
            is WebhookResult.HttpError -> {
                val msg = "پاسخ ناموفق سرور (HTTP ${result.httpCode}): ${result.message}"
                smsLogDao.updateLog(
                    log.copy(
                        webhookStatus = WebhookStatus.FAILED,
                        httpCode = result.httpCode,
                        statusDetail = msg
                    )
                )
                RelayOutcome(
                    logId = log.id,
                    status = WebhookStatus.FAILED,
                    message = msg,
                    matchedOrderId = log.matchedOrderId
                )
            }
            is WebhookResult.NetworkError -> {
                val msg = "خطای شبکه: ${result.message}"
                smsLogDao.updateLog(
                    log.copy(
                        webhookStatus = WebhookStatus.FAILED,
                        httpCode = null,
                        statusDetail = msg
                    )
                )
                RelayOutcome(
                    logId = log.id,
                    status = WebhookStatus.FAILED,
                    message = msg,
                    matchedOrderId = log.matchedOrderId
                )
            }
        }
    }

    suspend fun deleteSmsLog(id: Long) = smsLogDao.deleteById(id)

    suspend fun clearAllSmsLogs() = smsLogDao.clearAll()

    suspend fun createOrder(
        customerName: String,
        telegramUsername: String,
        baseAmountToman: Long
    ): OrderEntity {
        val pendingAmounts = orderDao.getOrdersByStatus(OrderStatus.PENDING)
            .map { it.uniqueAmountToman }
            .toSet()
        val uniqueAmount = PersianFormatters.generateUniqueTomanAmount(
            baseAmountToman = baseAmountToman,
            existingPendingAmounts = pendingAmounts
        )
        val now = System.currentTimeMillis()
        val newOrder = OrderEntity(
            customerName = customerName.trim().ifBlank { "مهمان" },
            telegramUsername = telegramUsername.trim(),
            baseAmountToman = baseAmountToman,
            uniqueAmountToman = uniqueAmount,
            status = OrderStatus.PENDING,
            createdAt = now,
            updatedAt = now
        )
        val id = orderDao.insertOrder(newOrder)
        return newOrder.copy(id = id)
    }

    suspend fun editOrderAmount(order: OrderEntity, newBaseAmountToman: Long): OrderEntity {
        val pendingAmounts = orderDao.getOrdersByStatus(OrderStatus.PENDING)
            .filter { it.id != order.id }
            .map { it.uniqueAmountToman }
            .toSet()
        val newUniqueAmount = PersianFormatters.generateUniqueTomanAmount(
            baseAmountToman = newBaseAmountToman,
            existingPendingAmounts = pendingAmounts
        )
        val updated = order.copy(
            baseAmountToman = newBaseAmountToman,
            uniqueAmountToman = newUniqueAmount,
            status = OrderStatus.PENDING,
            matchedSmsId = null,
            updatedAt = System.currentTimeMillis()
        )
        orderDao.updateOrder(updated)
        return updated
    }

    suspend fun recheckOrderPayment(order: OrderEntity): Boolean {
        val matchingSms = smsLogDao.findLatestDepositByToman(order.uniqueAmountToman)
        if (matchingSms != null) {
            orderDao.updateOrder(
                order.copy(
                    status = OrderStatus.CONFIRMED,
                    matchedSmsId = matchingSms.id,
                    updatedAt = System.currentTimeMillis()
                )
            )
            smsLogDao.updateLog(matchingSms.copy(matchedOrderId = order.id))
            return true
        }
        return false
    }

    suspend fun forceConfirmOrder(order: OrderEntity) {
        orderDao.updateOrder(
            order.copy(
                status = OrderStatus.CONFIRMED,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun cancelOrder(order: OrderEntity) {
        orderDao.updateOrder(
            order.copy(
                status = OrderStatus.CANCELLED,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteOrder(id: Long) = orderDao.deleteById(id)
}
