package com.goldensales.app.ui.more

import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.goldensales.app.data.AppContainer
import com.goldensales.app.data.CustomerDebtDto
import com.goldensales.app.data.apiCall
import com.goldensales.app.ui.components.EmptyBox
import com.goldensales.app.ui.components.ErrorBox
import com.goldensales.app.ui.components.InfoCard
import com.goldensales.app.ui.components.LoadingBox
import com.goldensales.app.ui.components.ScreenHeader
import com.goldensales.app.ui.components.UiState
import com.goldensales.app.ui.components.formatMoney
import com.goldensales.app.ui.theme.DangerRed
import com.goldensales.app.ui.theme.MutedText
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

data class DebtRow(val debt: CustomerDebtDto, val customerName: String?)

@HiltViewModel
class DebtsViewModel @Inject constructor(private val container: AppContainer) : ViewModel() {
    var state by mutableStateOf<UiState<List<DebtRow>>>(UiState.Loading)
        private set

    init {
        load()
    }

    fun load() {
        state = UiState.Loading
        viewModelScope.launch {
            val debtsCall = async { apiCall { container.salesApi.debts() } }
            val namesCall = async { apiCall { container.customerApi.search(size = 500) } }
            val names = namesCall.await().getOrNull()?.content?.associate { it.id to it.name } ?: emptyMap()
            state = debtsCall.await().fold(
                onSuccess = { list -> UiState.Data(list.map { DebtRow(it, names[it.customerId]) }) },
                onFailure = { UiState.Error(it.message ?: "Could not load balances") },
            )
        }
    }
}

@Composable
fun DebtsScreen(viewModel: DebtsViewModel, onBack: () -> Unit, onCustomerClick: (Long) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Customer balances", onBack = onBack)
        when (val state = viewModel.state) {
            UiState.Loading -> LoadingBox()
            is UiState.Error -> ErrorBox(state.message, onRetry = viewModel::load)
            is UiState.Data -> if (state.value.isEmpty()) {
                EmptyBox("Nobody owes you anything right now.")
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.value, key = { it.debt.customerId }) { row ->
                        InfoCard(onClick = { onCustomerClick(row.debt.customerId) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(row.customerName ?: "Customer #${row.debt.customerId}", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "Bought ${formatMoney(row.debt.totalCompletedSales)} · paid ${formatMoney(row.debt.totalPaid)}",
                                        color = MutedText,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                Text(formatMoney(row.debt.outstandingDebt), color = DangerRed, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
