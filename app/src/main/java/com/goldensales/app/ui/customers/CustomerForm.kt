package com.goldensales.app.ui.customers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.goldensales.app.data.CustomerDto
import com.goldensales.app.data.CustomerRequest
import com.goldensales.app.ui.components.InlineError

private val PHONE_PATTERN = Regex("[+0-9() .-]{7,255}")

/** Create or edit a customer. [onSave] reports an error message back through its callback. */
@Composable
fun CustomerDialog(
    customer: CustomerDto?,
    saving: Boolean,
    onSave: (CustomerRequest, (String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(customer?.name ?: "") }
    var phone by remember { mutableStateOf(customer?.phone ?: "") }
    var address by remember { mutableStateOf(customer?.address ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    val phoneValid = PHONE_PATTERN.matches(phone.trim())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (customer == null) "New customer" else "Edit customer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(255) }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(
                    phone, { phone = it.take(255) },
                    label = { Text("Phone") },
                    singleLine = true,
                    isError = phone.isNotBlank() && !phoneValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                )
                OutlinedTextField(address, { address = it.take(255) }, label = { Text("Address (optional)") })
                InlineError(error)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    error = null
                    onSave(CustomerRequest(name.trim(), phone.trim(), address.trim().ifBlank { null })) { error = it }
                },
                enabled = name.isNotBlank() && phoneValid && !saving,
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
