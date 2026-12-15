package com.goldensales.app.ui.sales

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.goldensales.app.data.PAYMENT_METHODS
import com.goldensales.app.data.ProductDto
import com.goldensales.app.ui.components.prettyEnum
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.ui.text.input.KeyboardType
import com.goldensales.app.ui.components.InfoCard
import com.goldensales.app.ui.components.InlineError
import com.goldensales.app.ui.components.ScreenHeader
import com.goldensales.app.ui.components.SearchField
import com.goldensales.app.ui.components.formatMoney
import com.goldensales.app.ui.theme.DangerRed
import com.goldensales.app.ui.theme.MutedText
import kotlinx.coroutines.delay

@Composable
fun NewSaleScreen(viewModel: NewSaleViewModel, onBack: () -> Unit, onCreated: (Long) -> Unit) {
    var customerQuery by rememberSaveable { mutableStateOf("") }
    var productQuery by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(customerQuery) {
        delay(300)
        viewModel.searchCustomers(customerQuery)
    }
    LaunchedEffect(productQuery) {
        delay(300)
        viewModel.searchProducts(productQuery)
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("New sale", onBack = onBack)

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // ----- Step 1: customer -----
            item { SectionTitle("1. Customer") }
            val selected = viewModel.customer
            if (selected != null) {
                item {
                    InfoCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(selected.name, fontWeight = FontWeight.SemiBold)
                                Text(selected.phone, color = MutedText)
                            }
                            IconButton(onClick = { viewModel.selectCustomer(null) }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Change customer")
                            }
                        }
                    }
                }
            } else {
                item { SearchField(customerQuery, { customerQuery = it }, "Search customers") }
                items(viewModel.customerResults, key = { "c${it.id}" }) { customer ->
                    InfoCard(onClick = { viewModel.selectCustomer(customer) }) {
                        Text(customer.name, fontWeight = FontWeight.SemiBold)
                        Text(customer.phone, color = MutedText, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // ----- Step 2: products -----
            item {
                Spacer(Modifier.height(8.dp))
                SectionTitle("2. Products")
            }
            item { SearchField(productQuery, { productQuery = it }, "Search products") }
            items(viewModel.productResults, key = { "p${it.id}" }) { product ->
                ProductPickerRow(
                    product = product,
                    quantity = viewModel.quantityOf(product.id),
                    onChange = { delta -> viewModel.changeQuantity(product, delta) },
                )
            }

            // ----- Step 3: discount and payment -----
            if (viewModel.cart.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(8.dp))
                    SectionTitle("3. Discount and payment")
                }
                item { PaymentSection(viewModel) }
            }
        }

        // ----- Basket and submit -----
        Surface(shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                if (viewModel.cart.isEmpty()) {
                    Text("No items yet. Add products above.", color = MutedText)
                } else {
                    viewModel.cart.forEach { line ->
                        Row {
                            Text("${line.product.name} × ${line.quantity}", Modifier.weight(1f))
                            Text(formatMoney(line.lineTotal))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    val discount = viewModel.discount
                    if (discount != null && discount.signum() > 0) {
                        Row {
                            Text("Discount", modifier = Modifier.weight(1f), color = MutedText)
                            Text("−" + formatMoney(discount), color = MutedText)
                        }
                    }
                    Row {
                        Text("Total", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Text(formatMoney(viewModel.total), fontWeight = FontWeight.Bold)
                    }
                    if (viewModel.paid != null) {
                        Row {
                            Text("On credit", modifier = Modifier.weight(1f))
                            Text(
                                formatMoney(viewModel.outstanding),
                                color = if (viewModel.outstanding.signum() > 0) DangerRed else MutedText,
                            )
                        }
                    }
                }
                InlineError(viewModel.error)
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { viewModel.submit(onCreated) },
                    enabled = viewModel.canSubmit,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    if (viewModel.submitting) {
                        CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Text(if (viewModel.customer == null) "Choose a customer" else "Complete sale")
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun ProductPickerRow(product: ProductDto, quantity: Int, onChange: (Int) -> Unit) {
    val inStock = product.stockQuantity > 0
    InfoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(product.name, fontWeight = FontWeight.SemiBold)
                Text(
                    "${formatMoney(product.price)} · ${if (inStock) "${product.stockQuantity} in stock" else "Out of stock"}",
                    color = if (inStock) MutedText else DangerRed,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (quantity > 0) {
                IconButton(onClick = { onChange(-1) }) { Text("−", style = MaterialTheme.typography.titleLarge) }
                Text("$quantity", fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = { onChange(1) }, enabled = inStock && quantity < product.stockQuantity) {
                Icon(Icons.Filled.Add, contentDescription = "Add ${product.name}")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaymentSection(viewModel: NewSaleViewModel) {
    InfoCard {
        OutlinedTextField(
            value = viewModel.discountText,
            onValueChange = { viewModel.discountText = it },
            label = { Text("Discount (₹, optional)") },
            singleLine = true,
            isError = viewModel.discount == null,
            supportingText = {
                if (viewModel.discount == null) Text("Up to ${formatMoney(viewModel.subtotal)}, at most 2 decimals")
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = viewModel.paidText,
                onValueChange = { viewModel.paidText = it },
                label = { Text("Paid now (₹)") },
                placeholder = { Text("0 = all on credit") },
                singleLine = true,
                isError = viewModel.paid == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = viewModel::payInFull) { Text("Full") }
        }
        if (viewModel.paid == null) {
            Text("Cannot be more than the total of ${formatMoney(viewModel.total)}.", color = DangerRed)
        }
        val paid = viewModel.paid
        if (paid != null && paid.signum() > 0) {
            Spacer(Modifier.height(8.dp))
            Text("Paid by", color = MutedText)
            FlowRow {
                PAYMENT_METHODS.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.selectable(
                            selected = viewModel.paymentMethod == option,
                            onClick = { viewModel.paymentMethod = option },
                        ),
                    ) {
                        RadioButton(
                            selected = viewModel.paymentMethod == option,
                            onClick = { viewModel.paymentMethod = option },
                        )
                        Text(prettyEnum(option))
                    }
                }
            }
        }
    }
}
