package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.OrderEntity
import com.example.data.local.OrderStatus
import com.example.data.local.SmsLogEntity
import com.example.data.local.WebhookStatus
import com.example.data.network.WebhookResult
import com.example.data.preferences.WebhookSettings
import com.example.data.repository.ResidBanRepository
import com.example.domain.IranianBankSmsParser
import com.example.domain.ParsedSmsResult
import com.example.domain.PersianFormatters
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.security.SecureRandom

enum class AppTab {
    DASHBOARD,
    ORDERS_AND_LOGS,
    SETTINGS
}

sealed class WebhookTestState {
    data object Idle : WebhookTestState()
    data object Testing : WebhookTestState()
    data class Success(val message: String) : WebhookTestState()
    data class Failure(val message: String) : WebhookTestState()
}

data class DashboardComposerState(
    val senderInput: String = "",
    val bodyInput: String = "",
    val isSending: Boolean = false,
    val fromShareSheet: Boolean = false
)

data class ResidBanUiState(
    val settings: WebhookSettings = WebhookSettings(),
    val smsLogs: List<SmsLogEntity> = emptyList(),
    val orders: List<OrderEntity> = emptyList(),
    val composer: DashboardComposerState = DashboardComposerState(),
    val livePreview: ParsedSmsResult? = null,
    val webhookTestState: WebhookTestState = WebhookTestState.Idle
) {
    val sentSmsCount: Int
        get() = smsLogs.count { it.webhookStatus == WebhookStatus.SENT }

    val pendingOrdersCount: Int
        get() = orders.count { it.status == OrderStatus.PENDING }

    val confirmedOrdersCount: Int
        get() = orders.count { it.status == OrderStatus.CONFIRMED }
}

class ResidBanViewModel(
    private val repository: ResidBanRepository
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(AppTab.DASHBOARD)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _composer = MutableStateFlow(DashboardComposerState())
    private val _webhookTestState = MutableStateFlow<WebhookTestState>(WebhookTestState.Idle)

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    val uiState: StateFlow<ResidBanUiState> = combine(
        repository.settings,
        repository.allSmsLogs,
        repository.allOrders,
        _composer,
        _webhookTestState
    ) { settings, logs, orders, composer, testState ->
        val preview = if (composer.bodyInput.isNotBlank()) {
            IranianBankSmsParser.parse(
                sender = composer.senderInput,
                body = composer.bodyInput,
                customBankKeywords = settings.customBankKeywords
            )
        } else {
            null
        }
        ResidBanUiState(
            settings = settings,
            smsLogs = logs,
            orders = orders,
            composer = composer,
            livePreview = preview,
            webhookTestState = testState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ResidBanUiState()
    )

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun updateSenderInput(value: String) {
        _composer.update { it.copy(senderInput = value) }
    }

    fun updateBodyInput(value: String) {
        _composer.update { it.copy(bodyInput = value, fromShareSheet = false) }
    }

    fun clearComposer() {
        _composer.value = DashboardComposerState()
    }

    fun pasteFromClipboard(text: String) {
        if (text.isBlank()) {
            emitSnackbar("کلیپ‌بورد خالی است.")
            return
        }
        _composer.update { it.copy(bodyInput = text.trim(), fromShareSheet = false) }
        emitSnackbar("متن پیامک از کلیپ‌بورد جای‌گذاری شد.")
    }

    fun handleIncomingSharedText(subject: String?, sharedText: String?) {
        val text = sharedText?.trim().orEmpty()
        if (text.isEmpty()) return

        _selectedTab.value = AppTab.DASHBOARD
        _composer.update {
            it.copy(
                senderInput = subject?.trim().orEmpty(),
                bodyInput = text,
                fromShareSheet = true
            )
        }

        viewModelScope.launch {
            val currentSettings = repository.settings.first()
            if (currentSettings.autoSendOnShare) {
                submitComposerSms()
            } else {
                emitSnackbar("پیامک از منوی اشتراک‌گذاری دریافت شد. برای ارسال دکمه ارسال را بزنید.")
            }
        }
    }

    fun submitComposerSms() {
        val current = _composer.value
        if (current.bodyInput.isBlank()) {
            emitSnackbar("لطفاً متن پیامک بانکی را وارد یا جای‌گذاری کنید.")
            return
        }
        if (current.isSending) return

        viewModelScope.launch {
            _composer.update { it.copy(isSending = true) }
            val outcome = repository.processAndRelaySms(
                sender = current.senderInput,
                body = current.bodyInput
            )
            _composer.update {
                if (outcome.status == WebhookStatus.SENT || outcome.status == WebhookStatus.PENDING) {
                    DashboardComposerState()
                } else {
                    it.copy(isSending = false)
                }
            }
            emitSnackbar(outcome.message)
        }
    }

    fun retrySmsLog(log: SmsLogEntity) {
        viewModelScope.launch {
            val outcome = repository.retrySmsWebhook(log)
            emitSnackbar(outcome.message)
        }
    }

    fun deleteSmsLog(id: Long) {
        viewModelScope.launch {
            repository.deleteSmsLog(id)
            emitSnackbar("رکورد پیامک حذف شد.")
        }
    }

    fun clearAllSmsLogs() {
        viewModelScope.launch {
            repository.clearAllSmsLogs()
            emitSnackbar("تمام گزارش پیامک‌ها پاک شد.")
        }
    }

    fun createOrder(
        customerName: String,
        telegramUsername: String,
        baseAmountInput: String
    ): Boolean {
        val normalized = IranianBankSmsParser.normalizeDigits(baseAmountInput)
            .replace(",", "")
            .trim()
        val amount = normalized.toLongOrNull()
        if (amount == null || amount < 1000L) {
            emitSnackbar("مبلغ پایه باید حداقل ۱,۰۰۰ تومان باشد.")
            return false
        }
        viewModelScope.launch {
            val created = repository.createOrder(
                customerName = customerName,
                telegramUsername = telegramUsername,
                baseAmountToman = amount
            )
            emitSnackbar(
                "فاکتور #${PersianFormatters.toPersianDigits(created.id.toString())} با مبلغ یکتای ${PersianFormatters.formatAmount(created.uniqueAmountToman)} تومان صادر شد."
            )
        }
        return true
    }

    fun editOrderAmount(order: OrderEntity, newBaseAmountInput: String): Boolean {
        val normalized = IranianBankSmsParser.normalizeDigits(newBaseAmountInput)
            .replace(",", "")
            .trim()
        val amount = normalized.toLongOrNull()
        if (amount == null || amount < 1000L) {
            emitSnackbar("مبلغ جدید باید حداقل ۱,۰۰۰ تومان باشد.")
            return false
        }
        viewModelScope.launch {
            val updated = repository.editOrderAmount(order, amount)
            emitSnackbar(
                "مبلغ جدید سفارش: ${PersianFormatters.formatAmount(updated.uniqueAmountToman)} تومان"
            )
        }
        return true
    }

    fun recheckOrderPayment(order: OrderEntity) {
        viewModelScope.launch {
            val matched = repository.recheckOrderPayment(order)
            if (matched) {
                emitSnackbar("واریز منطبق در پیامک‌های ثبت‌شده یافت شد و سفارش تایید گردید!")
            } else {
                emitSnackbar("واریزی با مبلغ ${PersianFormatters.formatAmount(order.uniqueAmountToman)} تومان هنوز ثبت نشده است.")
            }
        }
    }

    fun forceConfirmOrder(order: OrderEntity) {
        viewModelScope.launch {
            repository.forceConfirmOrder(order)
            emitSnackbar("سفارش به‌صورت دستی تایید شد.")
        }
    }

    fun cancelOrder(order: OrderEntity) {
        viewModelScope.launch {
            repository.cancelOrder(order)
            emitSnackbar("سفارش لغو شد.")
        }
    }

    fun deleteOrder(id: Long) {
        viewModelScope.launch {
            repository.deleteOrder(id)
            emitSnackbar("سفارش حذف شد.")
        }
    }

    fun saveSettings(
        webhookUrl: String,
        secretKey: String,
        autoSendOnShare: Boolean,
        customKeywordsRaw: String
    ) {
        viewModelScope.launch {
            repository.saveSettings(
                webhookUrl = webhookUrl,
                secretKey = secretKey,
                autoSendOnShare = autoSendOnShare,
                customKeywordsRaw = customKeywordsRaw
            )
            emitSnackbar("تنظیمات وب‌هوک و فیلتر ذخیره شد.")
        }
    }

    fun testWebhookConnection(webhookUrl: String, secretKey: String) {
        viewModelScope.launch {
            _webhookTestState.value = WebhookTestState.Testing
            when (val result = repository.testWebhook(webhookUrl, secretKey)) {
                is WebhookResult.Success -> {
                    _webhookTestState.value = WebhookTestState.Success(
                        "اتصال برقرار است • HTTP ${result.httpCode} (${PersianFormatters.toPersianDigits(result.latencyMs.toString())} میلی‌ثانیه)"
                    )
                }
                is WebhookResult.HttpError -> {
                    _webhookTestState.value = WebhookTestState.Failure(
                        "پاسخ سرور: HTTP ${result.httpCode} — ${result.message}"
                    )
                }
                is WebhookResult.NetworkError -> {
                    _webhookTestState.value = WebhookTestState.Failure(
                        "عدم اتصال: ${result.message}"
                    )
                }
            }
        }
    }

    fun generateRandomSecretKey(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
        val random = SecureRandom()
        return buildString(32) {
            repeat(32) {
                append(alphabet[random.nextInt(alphabet.length)])
            }
        }
    }

    private fun emitSnackbar(message: String) {
        _snackbarMessages.tryEmit(message)
    }

    class Factory(private val repository: ResidBanRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ResidBanViewModel(repository) as T
        }
    }
}
