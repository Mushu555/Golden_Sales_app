package com.goldensales.app.ui.products

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.goldensales.app.data.ProductDto
import com.goldensales.app.data.ProductRequest
import com.goldensales.app.ui.components.ConfirmDialog
import com.goldensales.app.ui.components.EmptyBox
import com.goldensales.app.ui.components.ErrorBox
import com.goldensales.app.ui.components.InfoCard
import com.goldensales.app.ui.components.InlineError
import com.goldensales.app.ui.components.LoadingBox
import com.goldensales.app.ui.components.ScreenHeader
import com.goldensales.app.ui.components.SearchField
import com.goldensales.app.ui.components.UiState
import com.goldensales.app.ui.components.formatMoney
import com.goldensales.app.ui.theme.DangerRed
import com.goldensales.app.ui.theme.MutedText
import kotlinx.coroutines.delay
import java.math.BigDecimal

@Composable
fun ProductsScreen(viewModel: ProductsViewModel, isAdmin: Boolean) {
    var query by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<ProductDto?>(null) }
    var creating by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        delay(300)
        viewModel.search(query)
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader("Products") {
                IconButton(onClick = viewModel::load) { Icon(Icons.Filled.Refresh, "Refresh") }
            }
            SearchField(query, { query = it }, "Search products", Modifier.padding(horizontal = 16.dp))
            Spacer(Modifier.height(8.dp))

            when (val state = viewModel.state) {
                UiState.Loading -> LoadingBox()
                is UiState.Error -> ErrorBox(state.message, onRetry = viewModel::load)
                is UiState.Data -> {
                    val products = state.value.content
                    if (products.isEmpty()) {
                        EmptyBox(if (query.isBlank()) "No products yet." else "No products match \"$query\".")
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(products, key = { it.id }) { product ->
                                ProductRow(product, onClick = if (isAdmin) ({ editing = product }) else null)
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
            ) { Icon(Icons.Filled.Add, contentDescription = "Add product") }
        }
    }

    if (creating || editing != null) {
        ProductDialog(
            product = editing,
            saving = viewModel.saving,
            onSave = { request, onError ->
                viewModel.save(editing?.id, request) { error ->
                    if (error == null) {
                        creating = false
                        editing = null
                    } else {
                        onError(error)
                    }
                }
            },
            onDeactivate = editing?.let { product ->
                { onError: (String) -> Unit ->
                    viewModel.deactivate(product.id) { error ->
                        if (error == null) editing = null else onError(error)
                    }
                }
            },
            onDismiss = {
                creating = false
                editing = null
            },
        )
    }
}

@Composable
private fun ProductRow(product: ProductDto, onClick: (() -> Unit)?) {
    InfoCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(product.name, fontWeight = FontWeight.SemiBold)
                if (!product.description.isNullOrBlank()) {
                    Text(product.description, color = MutedText, style = MaterialTheme.typography.bodySmall)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(formatMoney(product.price), fontWeight = FontWeight.Bold)
                Text(
                    if (product.stockQuantity > 0) "${product.stockQuantity} in stock" else "Out of stock",
                    color = if (product.stockQuantity > 0) MutedText else DangerRed,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun ProductDialog(
    product: ProductDto?,
    saving: Boolean,
    onSave: (ProductRequest, (String) -> Unit) -> Unit,
    onDeactivate: (((String) -> Unit) -> Unit)?,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(product?.name ?: "") }
    var description by remember { mutableStateOf(product?.description ?: "") }
    var price by remember { mutableStateOf(product?.price?.toPlainString() ?: "") }
    var stock by remember { mutableStateOf(product?.stockQuantity?.toString() ?: "0") }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDeactivate by remember { mutableStateOf(false) }

    val parsedPrice = price.trim().toBigDecimalOrNull()
    val priceValid = parsedPrice != null && parsedPrice > BigDecimal.ZERO && parsedPrice.scale() <= 2
    val parsedStock = stock.trim().toIntOrNull()
    val stockValid = parsedStock != null && parsedStock >= 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (product == null) "New product" else "Edit product") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(255) }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(
                    description, { description = it.take(255) },
                    label = { Text("Description (optional)") },
                )
                OutlinedTextField(
                    price, { price = it },
                    label = { Text("Price (₹)") },
                    singleLine = true,
                    isError = price.isNotBlank() && !priceValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                OutlinedTextField(
                    stock, { stock = it.filter(Char::isDigit) },
                    label = { Text("Stock quantity") },
                    singleLine = true,
                    isError = !stockValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                InlineError(error)
                if (onDeactivate != null) {
                    TextButton(onClick = { confirmDeactivate = true }) {
                        Text("Remove product", color = DangerRed)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    error = null
                    onSave(
                        ProductRequest(
                            name = name.trim(),
                            description = description.trim().ifBlank { null },
                            price = parsedPrice!!,
                            stockQuantity = parsedStock!!,
                        ),
                    ) { error = it }
                },
                enabled = name.isNotBlank() && priceValid && stockValid && !saving,
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    if (confirmDeactivate && onDeactivate != null) {
        ConfirmDialog(
            title = "Remove ${product?.name}?",
            message = "It will no longer appear in the product list or be available for new sales. Past sales keep it.",
            confirmLabel = "Remove",
            onConfirm = {
                confirmDeactivate = false
                onDeactivate { error = it }
            },
            onDismiss = { confirmDeactivate = false },
        )
    }
}
