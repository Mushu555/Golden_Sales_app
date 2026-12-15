package com.goldensales.app.ui.sales

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.goldensales.app.data.SaleDto
import com.goldensales.app.ui.components.EmptyBox
import com.goldensales.app.ui.components.ErrorBox
import com.goldensales.app.ui.components.InfoCard
import com.goldensales.app.ui.components.LoadingBox
import com.goldensales.app.ui.components.ScreenHeader
import com.goldensales.app.ui.components.StatusBadge
import com.goldensales.app.ui.components.UiState
import com.goldensales.app.ui.components.formatInstant
import com.goldensales.app.ui.components.formatMoney
import com.goldensales.app.ui.theme.DangerRed
import com.goldensales.app.ui.theme.MutedText
import com.goldensales.app.ui.theme.OkGreen

@Composable
fun SalesScreen(
    viewModel: SalesViewModel,
    isAdmin: Boolean,
    onSaleClick: (Long) -> Unit,
    onNewSale: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(if (isAdmin) "Sales" else "My sales") {
                IconButton(onClick = viewModel::load) { Icon(Icons.Filled.Refresh, "Refresh") }
            }
            Row(
                modifier = Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterButton("All", viewModel.statusFilter == null) { viewModel.setFilter(null) }
                FilterButton("Completed", viewModel.statusFilter == "COMPLETED") { viewModel.setFilter("COMPLETED") }
                FilterButton("Cancelled", viewModel.statusFilter == "CANCELLED") { viewModel.setFilter("CANCELLED") }
            }

            when (val state = viewModel.state) {
                UiState.Loading -> LoadingBox()
                is UiState.Error -> ErrorBox(state.message, onRetry = viewModel::load)
                is UiState.Data -> {
                    val list = state.value
                    if (list.sales.isEmpty()) {
                        EmptyBox("No sales yet. Tap New sale to record one.")
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(list.sales, key = { it.id }) { sale ->
                                SaleRow(sale, list.customerNames[sale.customerId]) { onSaleClick(sale.id) }
                            }
                            if (list.hasMore) {
                                item {
                                    Text("Showing the 50 most recent.", color = MutedText, modifier = Modifier.padding(8.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onNewSale,
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text("New sale") },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        )
    }
}

@Composable
private fun FilterButton(label: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick) { Text(label) }
    }
}

@Composable
fun SaleRow(sale: SaleDto, customerName: String?, onClick: () -> Unit) {
    InfoCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(customerName ?: "Customer #${sale.customerId}", fontWeight = FontWeight.SemiBold)
                Text(
                    "${sale.saleNumber} · ${formatInstant(sale.createdAt)}",
                    color = MutedText,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(formatMoney(sale.totalAmount), fontWeight = FontWeight.Bold)
                when {
                    sale.isCancelled -> StatusBadge("CANCELLED", DangerRed)
                    sale.outstandingAmount.signum() > 0 ->
                        StatusBadge("DUE ${formatMoney(sale.outstandingAmount)}", DangerRed)
                    else -> StatusBadge("PAID", OkGreen)
                }
            }
        }
    }
}
