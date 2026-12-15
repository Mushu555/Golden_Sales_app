package com.goldensales.app.ui.customers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.goldensales.app.ui.components.UiState
import com.goldensales.app.ui.components.formatMoney
import com.goldensales.app.ui.sales.SaleRow
import com.goldensales.app.ui.theme.DangerRed
import com.goldensales.app.ui.theme.MutedText
import com.goldensales.app.ui.theme.OkGreen

@Composable
fun CustomerDetailScreen(
    viewModel: CustomerDetailViewModel,
    isAdmin: Boolean,
    onBack: () -> Unit,
    onSaleClick: (Long) -> Unit,
    onNewSale: (Long) -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    var actionError by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        val state = viewModel.state
        ScreenHeader(
            title = (state as? UiState.Data)?.value?.customer?.name ?: "Customer",
            onBack = onBack,
        ) {
            if (isAdmin && state is UiState.Data) {
                IconButton(onClick = { editing = true }) { Icon(Icons.Filled.Edit, "Edit customer") }
            }
        }

        when (state) {
            UiState.Loading -> LoadingBox()
            is UiState.Error -> ErrorBox(state.message, onRetry = viewModel::load)
            is UiState.Data -> {
                val detail = state.value
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        InfoCard {
                            LabelValue("Phone", detail.customer.phone)
                            if (!detail.customer.address.isNullOrBlank()) {
                                LabelValue("Address", detail.customer.address)
                            }
                        }
                    }
                    detail.debt?.let { debt ->
                        item {
                            InfoCard {
                                Text("Account", fontWeight = FontWeight.SemiBold)
                                LabelValue("Total sales", formatMoney(debt.totalCompletedSales))
                                LabelValue("Paid", formatMoney(debt.totalPaid))
                                LabelValue(
                                    "Outstanding",
                                    formatMoney(debt.outstandingDebt),
                                    valueColor = if (debt.outstandingDebt.signum() > 0) DangerRed else OkGreen,
                                    bold = true,
                                )
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(onClick = { onNewSale(detail.customer.id) }, modifier = Modifier.weight(1f)) {
                                Text("New sale")
                            }
                            if (isAdmin) {
                                OutlinedButton(onClick = { confirmRemove = true }, modifier = Modifier.weight(1f)) {
                                    Text("Remove", color = DangerRed)
                                }
                            }
                        }
                        InlineError(actionError)
                    }
                    item {
                        Text(
                            "Sales",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (detail.sales.isEmpty()) {
                        item { Text("No sales yet.", color = MutedText) }
                    } else {
                        items(detail.sales, key = { it.id }) { sale ->
                            SaleRow(sale, customerName = null, onClick = { onSaleClick(sale.id) })
                        }
                    }
                }

                if (editing) {
                    CustomerDialog(
                        customer = detail.customer,
                        saving = viewModel.saving,
                        onSave = { request, onError ->
                            viewModel.update(request) { error -> if (error == null) editing = false else onError(error) }
                        },
                        onDismiss = { editing = false },
                    )
                }
                if (confirmRemove) {
                    ConfirmDialog(
                        title = "Remove ${detail.customer.name}?",
                        message = "They will no longer appear in the customer list or be available for new sales. " +
                            "Their past sales and payments are kept.",
                        confirmLabel = "Remove",
                        onConfirm = {
                            confirmRemove = false
                            viewModel.deactivate { error -> if (error == null) onBack() else actionError = error }
                        },
                        onDismiss = { confirmRemove = false },
                    )
                }
            }
        }
    }
}
