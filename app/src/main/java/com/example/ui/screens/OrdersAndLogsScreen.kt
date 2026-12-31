package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.OrderEntity
import com.example.data.local.OrderStatus
import com.example.data.local.SmsLogEntity
import com.example.data.local.WebhookStatus
import com.example.domain.IranianBankSmsParser
import com.example.domain.PersianFormatters
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.TelegramBlueContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.viewmodel.ResidBanUiState

@Composable
fun OrdersAndLogsScreen(
    uiState: ResidBanUiState,
    initialSegment: Int = 0,
    onCreateOrder: (customerName: String, telegramUsername: String, baseAmount: String) -> Boolean,
    onEditOrderAmount: (OrderEntity, String) -> Boolean,
    onRecheckOrder: (OrderEntity) -> Unit,
    onForceConfirmOrder: (OrderEntity) -> Unit,
    onCancelOrder: (OrderEntity) -> Unit,
    onDeleteOrder: (Long) -> Unit,
    onRetrySmsLog: (SmsLogEntity) -> Unit,
    onDeleteSmsLog: (Long) -> Unit,
    onClearAllLogs: () -> Unit,
    onInvoiceCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSegment by rememberSaveable(initialSegment) { mutableIntStateOf(initialSegment) }
    var orderFilter by rememberSaveable { mutableStateOf("ALL") }
    var smsFilter by rememberSaveable { mutableStateOf("ALL") }

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingOrder by remember { mutableStateOf<OrderEntity?>(null) }

    val clipboardManager = LocalClipboardManager.current

    val filteredOrders = remember(uiState.orders, orderFilter) {
        when (orderFilter) {
            OrderStatus.PENDING -> uiState.orders.filter { it.status == OrderStatus.PENDING }
            OrderStatus.CONFIRMED -> uiState.orders.filter { it.status == OrderStatus.CONFIRMED }
            OrderStatus.CANCELLED -> uiState.orders.filter { it.status == OrderStatus.CANCELLED }
            else -> uiState.orders
        }
    }

    val filteredLogs = remember(uiState.smsLogs, smsFilter) {
        when (smsFilter) {
            WebhookStatus.SENT -> uiState.smsLogs.filter { it.webhookStatus == WebhookStatus.SENT }
            WebhookStatus.FAILED -> uiState.smsLogs.filter {
                it.webhookStatus == WebhookStatus.FAILED || it.webhookStatus == WebhookStatus.PENDING
            }
            WebhookStatus.FILTERED -> uiState.smsLogs.filter { it.webhookStatus == WebhookStatus.FILTERED }
            else -> uiState.smsLogs
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
        ) {
            // Segmented Switcher: Orders vs SMS SQLite Logs
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                SegmentedButton(
                    selected = selectedSegment == 0,
                    onClick = { selectedSegment = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.Receipt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("segment_orders_button")
                ) {
                    Text(
                        text = "${stringResource(R.string.segment_orders)} (${PersianFormatters.toPersianDigits(uiState.orders.size.toString())})"
                    )
                }
                SegmentedButton(
                    selected = selectedSegment == 1,
                    onClick = { selectedSegment = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Filled.Sms,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("segment_sms_logs_button")
                ) {
                    Text(
                        text = "${stringResource(R.string.segment_sms_logs)} (${PersianFormatters.toPersianDigits(uiState.smsLogs.size.toString())})"
                    )
                }
            }

            if (selectedSegment == 0) {
                // Orders filter chips
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val chips = listOf(
                        "ALL" to R.string.filter_all,
                        OrderStatus.PENDING to R.string.filter_pending,
                        OrderStatus.CONFIRMED to R.string.filter_confirmed,
                        OrderStatus.CANCELLED to R.string.filter_cancelled
                    )
                    items(chips, key = { it.first }) { (key, labelRes) ->
                        FilterChip(
                            selected = orderFilter == key,
                            onClick = { orderFilter = key },
                            label = { Text(stringResource(labelRes)) },
                            modifier = Modifier.testTag("order_filter_$key")
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (filteredOrders.isEmpty()) {
                        item(key = "empty_orders") {
                            EmptyListNotice(
                                icon = Icons.Filled.Receipt,
                                text = stringResource(R.string.empty_orders)
                            )
                        }
                    } else {
                        items(filteredOrders, key = { it.id }) { order ->
                            OrderItemCard(
                                order = order,
                                onRecheckClick = { onRecheckOrder(order) },
                                onForceConfirmClick = { onForceConfirmOrder(order) },
                                onEditClick = { editingOrder = order },
                                onCancelClick = { onCancelOrder(order) },
                                onCopyInvoiceClick = {
                                    val statusText = when (order.status) {
                                        OrderStatus.CONFIRMED -> "تایید شده ✅"
                                        OrderStatus.CANCELLED -> "لغو شده ❌"
                                        else -> "در انتظار واریز ⏳"
                                    }
                                    val invoice = PersianFormatters.formatTelegramInvoiceText(
                                        orderId = order.id,
                                        customerName = order.customerName,
                                        telegramUsername = order.telegramUsername,
                                        uniqueAmountToman = order.uniqueAmountToman,
                                        statusLabel = statusText
                                    )
                                    clipboardManager.setText(AnnotatedString(invoice))
                                    onInvoiceCopied("متن فاکتور سفارش برای ارسال در تلگرام کپی شد.")
                                },
                                onDeleteClick = { onDeleteOrder(order.id) }
                            )
                        }
                    }
                }
            } else {
                // SMS Logs filter chips + Clear all
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val chips = listOf(
                            "ALL" to R.string.filter_all,
                            WebhookStatus.SENT to R.string.filter_sent,
                            WebhookStatus.FAILED to R.string.filter_failed,
                            WebhookStatus.FILTERED to R.string.filter_filtered
                        )
                        items(chips, key = { it.first }) { (key, labelRes) ->
                            FilterChip(
                                selected = smsFilter == key,
                                onClick = { smsFilter = key },
                                label = { Text(stringResource(labelRes)) },
                                modifier = Modifier.testTag("sms_filter_$key")
                            )
                        }
                    }

                    if (uiState.smsLogs.isNotEmpty()) {
                        TextButton(
                            onClick = onClearAllLogs,
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.testTag("clear_all_logs_button")
                        ) {
                            Text("پاکسازی")
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (filteredLogs.isEmpty()) {
                        item(key = "empty_logs") {
                            EmptyListNotice(
                                icon = Icons.Filled.Sms,
                                text = stringResource(R.string.empty_sms_logs)
                            )
                        }
                    } else {
                        items(filteredLogs, key = { it.id }) { log ->
                            SmsRelayItemCard(
                                log = log,
                                onRetryClick = { onRetrySmsLog(log) },
                                onDeleteClick = { onDeleteSmsLog(log.id) }
                            )
                        }
                    }
                }
            }
        }

        if (selectedSegment == 0) {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.action_new_order)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(20.dp)
                    .testTag("create_order_fab")
            )
        }
    }

    if (showCreateDialog) {
        CreateOrderDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, username, amount ->
                if (onCreateOrder(name, username, amount)) {
                    showCreateDialog = false
                }
            }
        )
    }

    editingOrder?.let { target ->
        EditOrderAmountDialog(
            order = target,
            onDismiss = { editingOrder = null },
            onConfirm = { newAmount ->
                if (onEditOrderAmount(target, newAmount)) {
                    editingOrder = null
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OrderItemCard(
    order: OrderEntity,
    onRecheckClick: () -> Unit,
    onForceConfirmClick: () -> Unit,
    onEditClick: () -> Unit,
    onCancelClick: () -> Unit,
    onCopyInvoiceClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val (statusLabel, badgeBg, badgeFg, statusIcon) = when (order.status) {
        OrderStatus.CONFIRMED -> Quad("تایید شده", SuccessGreenContainer, SuccessGreen, Icons.Filled.CheckCircle)
        OrderStatus.CANCELLED -> Quad(
            "لغو شده",
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Filled.Cancel
        )
        else -> Quad("در انتظار واریز", WarningAmberContainer, WarningAmber, Icons.Filled.HourglassTop)
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("order_card_${order.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top header: Customer + Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "${order.customerName}  •  #${PersianFormatters.toPersianDigits(order.id.toString())}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val handle = order.telegramUsername.trim().ifBlank { "مهمان" }
                        Text(
                            text = if (handle != "مهمان" && !handle.startsWith("@")) "@$handle" else handle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = badgeBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = badgeFg
                        )
                    }
                }
            }

            // Unique Amount Showcase Box
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "مبلغ یکتای واریز",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${PersianFormatters.formatAmount(order.uniqueAmountToman)} تومان",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "معادل ${PersianFormatters.formatAmount(order.uniqueAmountToman * 10L)} ریال • ${PersianFormatters.formatTimestamp(order.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = onCopyInvoiceClick,
                        modifier = Modifier.testTag("copy_invoice_button_${order.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_invoice),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Telegram-style colored action buttons
            if (order.status == OrderStatus.PENDING) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onRecheckClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SuccessGreen,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("recheck_order_button_${order.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TaskAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(text = stringResource(R.string.action_paid_check))
                    }

                    FilledTonalButton(
                        onClick = onEditClick,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = TelegramBlueContainer,
                            contentColor = TelegramBlue
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("edit_order_button_${order.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(text = stringResource(R.string.action_edit_amount))
                    }

                    FilledTonalButton(
                        onClick = onCancelClick,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("cancel_order_button_${order.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Cancel,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(text = stringResource(R.string.action_cancel_order))
                    }

                    TextButton(
                        onClick = onForceConfirmClick,
                        modifier = Modifier.testTag("force_confirm_order_button_${order.id}")
                    ) {
                        Text(text = "تایید دستی")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (order.matchedSmsId != null) {
                            "تایید خودکار با پیامک بانکی #${PersianFormatters.toPersianDigits(order.matchedSmsId.toString())}"
                        } else {
                            "به‌روزرسانی: ${PersianFormatters.formatTimestamp(order.updatedAt)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.testTag("delete_order_button_${order.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateOrderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    var customerName by remember { mutableStateOf("") }
    var telegramUsername by remember { mutableStateOf("") }
    var baseAmount by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_new_order_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text(stringResource(R.string.label_customer_name)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_customer_name_input")
                )
                OutlinedTextField(
                    value = telegramUsername,
                    onValueChange = { telegramUsername = it },
                    label = { Text(stringResource(R.string.label_telegram_username)) },
                    placeholder = { Text("@username") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_telegram_username_input")
                )
                OutlinedTextField(
                    value = baseAmount,
                    onValueChange = { baseAmount = it },
                    label = { Text(stringResource(R.string.label_base_amount_toman)) },
                    placeholder = { Text("مثلاً: 250000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_base_amount_input")
                )
                val parsed = IranianBankSmsParser.normalizeDigits(baseAmount)
                    .replace(",", "")
                    .toLongOrNull()
                if (parsed != null && parsed >= 1000L) {
                    Text(
                        text = "یک کد ۳ رقمی یکتا به ${PersianFormatters.formatAmount(parsed)} تومان اضافه می‌شود تا واریزکننده دقیقاً شناسایی شود.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(customerName, telegramUsername, baseAmount) },
                modifier = Modifier.testTag("dialog_confirm_create_order")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun EditOrderAmountDialog(
    order: OrderEntity,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var newAmount by remember { mutableStateOf(order.baseAmountToman.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_edit_order_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "سفارش #${PersianFormatters.toPersianDigits(order.id.toString())} (${order.customerName})",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = newAmount,
                    onValueChange = { newAmount = it },
                    label = { Text(stringResource(R.string.label_base_amount_toman)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_edit_amount_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(newAmount) },
                modifier = Modifier.testTag("dialog_confirm_edit_order")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun EmptyListNotice(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(38.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
