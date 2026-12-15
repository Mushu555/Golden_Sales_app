package com.goldensales.app.ui.sales

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.goldensales.app.data.PAYMENT_METHODS
import com.goldensales.app.ui.components.InlineError
import com.goldensales.app.ui.components.formatMoney
import com.goldensales.app.ui.components.prettyEnum
import java.math.BigDecimal

/** Valid if it is a positive amount with at most two decimals and not above [max]. */
private fun parseAmount(text: String, max: BigDecimal): BigDecimal? {
    val value = text.trim().toBigDecimalOrNull() ?: return null
    return value.takeIf { it > BigDecimal.ZERO && it.scale() <= 2 && it <= max }
}

@Composable
fun RecordPaymentDialog(
    outstanding: BigDecimal,
    working: Boolean,
    onSubmit: (BigDecimal, String, String?, (String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    var amount by remember { mutableStateOf(outstanding.toPlainString()) }
    var method by remember { mutableStateOf(PAYMENT_METHODS.first()) }
    var reference by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val parsed = parseAmount(amount, outstanding)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Outstanding: ${formatMoney(outstanding)}")
                OutlinedTextField(
                    amount, { amount = it },
                    label = { Text("Amount (₹)") },
                    singleLine = true,
                    isError = parsed == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                PAYMENT_METHODS.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.selectable(selected = method == option, onClick = { method = option }),
                    ) {
                        RadioButton(selected = method == option, onClick = { method = option })
                        Text(prettyEnum(option))
                    }
                }
                OutlinedTextField(
                    reference, { reference = it.take(100) },
                    label = { Text("Reference (optional)") },
                    singleLine = true,
                )
                InlineError(error)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(parsed!!, method, reference.trim().ifBlank { null }) { error = it } },
                enabled = parsed != null && !working,
            ) { Text("Save payment") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun RefundDialog(
    refundable: BigDecimal,
    working: Boolean,
    onSubmit: (BigDecimal, String?, (String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    var amount by remember { mutableStateOf(refundable.toPlainString()) }
    var reference by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val parsed = parseAmount(amount, refundable)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Refund payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Up to ${formatMoney(refundable)} can be refunded.")
                OutlinedTextField(
                    amount, { amount = it },
                    label = { Text("Refund amount (₹)") },
                    singleLine = true,
                    isError = parsed == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                OutlinedTextField(
                    reference, { reference = it.take(100) },
                    label = { Text("Reason or reference (optional)") },
                    singleLine = true,
                )
                InlineError(error)
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(parsed!!, reference.trim().ifBlank { null }) { error = it } },
                enabled = parsed != null && !working,
            ) { Text("Refund") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
