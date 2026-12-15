package com.goldensales.app.ui.sales

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.goldensales.app.ui.components.ConfirmDialog
import com.goldensales.app.ui.components.ErrorBox
import com.goldensales.app.ui.components.InfoCard
import com.goldensales.app.ui.components.InlineError
import com.goldensales.app.ui.components.LabelValue
import com.goldensales.app.ui.components.LoadingBox
import com.goldensales.app.ui.components.ScreenHeader
import com.goldensales.app.ui.components.StatusBadge
import com.goldensales.app.ui.components.UiState
import com.goldensales.app.ui.components.formatInstant
import com.goldensales.app.ui.components.formatMoney
import com.goldensales.app.ui.components.prettyEnum
import com.goldensales.app.ui.theme.DangerRed
import com.goldensales.app.ui.theme.MutedText
import com.goldensales.app.ui.theme.OkGreen
import java.math.BigDecimal

@Composable
fun SaleDetailScreen(
    viewModel: SaleDetailViewModel,
    isAdmin: Boolean,
    onBack: () -> Unit,
    onCustomerClick: (Long) -> Unit,
) {
    var showPayment by remember { mutableStateOf(false) }
    var refundFor by remember { mutableStateOf<PaymentWithRefunds?>(null) }
    var confirmCancel by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        val state = viewModel.state
        ScreenHeader((state as? UiState.Data)?.value?.sale?.saleNumber ?: "Sale", onBack = onBack)

        when (state) {
            UiState.Loading -> LoadingBox()
            is UiState.Error -> ErrorBox(state.message, onRetry = viewModel::load)
            is UiState.Data -> {
                val detail = state.value
                val sale = detail.sale

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        InfoCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { onCustomerClick(sale.customerId) }, modifier = Modifier.weight(1f)) {
                                    Text(
                                        detail.customerName ?: "Customer #${sale.customerId}",
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                if (sale.isCancelled) StatusBadge("CANCELLED", DangerRed) else StatusBadge("COMPLETED", OkGreen)
                            }
                            Text(formatInstant(sale.createdAt), color = MutedText)
                        }
                    }

                    item {
                        InfoCard {
                            Text("Items", fontWeight = FontWeight.SemiBold)
                            sale.items.forEach { item ->
                                LabelValue(
                                    "${item.productName} × ${item.quantity} @ ${formatMoney(item.unitPrice)}",
                                    formatMoney(item.lineTotal),
                                )
                            }
                            HorizontalDivider(Modifier.fillMaxWidth())
                            LabelValue("Subtotal", formatMoney(sale.subtotal))
                            if (sale.discountAmount.signum() != 0) LabelValue("Discount", "−" + formatMoney(sale.discountAmount))
                            if (sale.taxAmount.signum() != 0) LabelValue("Tax", formatMoney(sale.taxAmount))
                            LabelValue("Total", formatMoney(sale.totalAmount), bold = true)
                        }
                    }

                    item {
                        InfoCard {
                            Text("Payments", fontWeight = FontWeight.SemiBold)
                            LabelValue("Paid (after refunds)", formatMoney(detail.netPaid))
                            LabelValue(
                                "Outstanding",
                                formatMoney(detail.outstanding),
                                valueColor = if (detail.outstanding.signum() > 0) DangerRed else OkGreen,
                                bold = true,
                            )
                        }
                    }
                    if (detail.payments != null) {
                        items(detail.payments, key = { it.payment.id }) { entry ->
                            PaymentRow(
                                entry = entry,
                                canRefund = isAdmin && !sale.isCancelled && entry.refundable.signum() > 0,
                                onRefund = { refundFor = entry },
                            )
                        }
                    }

                    if (!sale.isCancelled) {
                        item {
                            InlineError(actionError)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { showPayment = true },
                                    enabled = detail.outstanding.signum() > 0 && !viewModel.working,
                                    modifier = Modifier.weight(1f),
                                ) { Text("Record payment") }
                                if (isAdmin) {
                                    OutlinedButton(
                                        onClick = { confirmCancel = true },
                                        enabled = !viewModel.working,
                                        modifier = Modifier.weight(1f),
                                    ) { Text("Cancel sale", color = DangerRed) }
                                }
                            }
                            if (isAdmin && detail.netPaid.signum() > 0) {
                                Text(
                                    "To cancel, refund the payments first.",
                                    color = MutedText,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }

                if (showPayment) {
                    RecordPaymentDialog(
                        outstanding = detail.outstanding,
                        working = viewModel.working,
                        onSubmit = { amount, method, reference, onError ->
                            viewModel.recordPayment(amount, method, reference) { error ->
                                if (error == null) showPayment = false else onError(error)
                            }
                        },
                        onDismiss = { showPayment = false },
                    )
                }
                refundFor?.let { entry ->
                    RefundDialog(
                        refundable = entry.refundable,
                        working = viewModel.working,
                        onSubmit = { amount, reference, onError ->
                            viewModel.refund(entry.payment.id, amount, reference) { error ->
                                if (error == null) refundFor = null else onError(error)
                            }
                        },
                        onDismiss = { refundFor = null },
                    )
                }
                if (confirmCancel) {
                    ConfirmDialog(
                        title = "Cancel this sale?",
                        message = "The items go back into stock and the sale no longer counts towards reports " +
                            "or the customer's balance. This can't be undone.",
                        confirmLabel = "Cancel sale",
                        onConfirm = {
                            confirmCancel = false
                            actionError = null
                            viewModel.cancel { error -> actionError = error }
                        },
                        onDismiss = { confirmCancel = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun PaymentRow(entry: PaymentWithRefunds, canRefund: Boolean, onRefund: () -> Unit) {
    InfoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "${formatMoney(entry.payment.amount)} · ${prettyEnum(entry.payment.paymentMethod)}",
                    fontWeight = FontWeight.SemiBold,
                )
                Text(formatInstant(entry.payment.createdAt), color = MutedText, style = MaterialTheme.typography.bodySmall)
                if (!entry.payment.reference.isNullOrBlank()) {
                    Text("Ref: ${entry.payment.reference}", color = MutedText, style = MaterialTheme.typography.bodySmall)
                }
                if (entry.refunded > BigDecimal.ZERO) {
                    Text("Refunded ${formatMoney(entry.refunded)}", color = DangerRed, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (canRefund) {
                TextButton(onClick = onRefund) { Text("Refund") }
            }
        }
    }
}
