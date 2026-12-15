package com.goldensales.app.ui.customers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.goldensales.app.ui.components.EmptyBox
import com.goldensales.app.ui.components.ErrorBox
import com.goldensales.app.ui.components.InfoCard
import com.goldensales.app.ui.components.LoadingBox
import com.goldensales.app.ui.components.ScreenHeader
import com.goldensales.app.ui.components.SearchField
import com.goldensales.app.ui.components.UiState
import com.goldensales.app.ui.products.LIST_PAGE_SIZE
import com.goldensales.app.ui.theme.MutedText
import kotlinx.coroutines.delay

@Composable
fun CustomersScreen(viewModel: CustomersViewModel, isAdmin: Boolean, onCustomerClick: (Long) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var creating by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        delay(300)
        viewModel.search(query)
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader("Customers") {
                IconButton(onClick = viewModel::load) { Icon(Icons.Filled.Refresh, "Refresh") }
            }
            SearchField(query, { query = it }, "Search by name", Modifier.padding(horizontal = 16.dp))
            Spacer(Modifier.height(8.dp))

            when (val state = viewModel.state) {
                UiState.Loading -> LoadingBox()
                is UiState.Error -> ErrorBox(state.message, onRetry = viewModel::load)
                is UiState.Data -> {
                    val customers = state.value.content
                    if (customers.isEmpty()) {
                        EmptyBox(if (query.isBlank()) "No customers yet." else "No customers match \"$query\".")
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(customers, key = { it.id }) { customer ->
                                InfoCard(onClick = { onCustomerClick(customer.id) }) {
                                    Text(customer.name, fontWeight = FontWeight.SemiBold)
                                    Text(customer.phone, color = MutedText, style = MaterialTheme.typography.bodySmall)
                                    if (!customer.address.isNullOrBlank()) {
                                        Text(customer.address, color = MutedText, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                            if (!state.value.isLast) {
                                item {
                                    Text(
                                        "Showing the first $LIST_PAGE_SIZE. Search to narrow the list.",
                                        color = MutedText,
                                        modifier = Modifier.padding(8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isAdmin) {
            FloatingActionButton(
                onClick = { creating = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            ) { Icon(Icons.Filled.Add, contentDescription = "Add customer") }
        }
    }

    if (creating) {
        CustomerDialog(
            customer = null,
            saving = viewModel.saving,
            onSave = { request, onError ->
                viewModel.create(request) { _, error ->
                    if (error == null) creating = false else onError(error)
                }
            },
            onDismiss = { creating = false },
        )
    }
}
