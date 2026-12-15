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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.goldensales.app.data.AdminUserDto
import com.goldensales.app.data.AuthApi
import com.goldensales.app.data.UpdateUserRequest
import com.goldensales.app.data.apiCall
import com.goldensales.app.ui.components.ConfirmDialog
import com.goldensales.app.ui.components.ErrorBox
import com.goldensales.app.ui.components.InfoCard
import com.goldensales.app.ui.components.InlineError
import com.goldensales.app.ui.components.LoadingBox
import com.goldensales.app.ui.components.ScreenHeader
import com.goldensales.app.ui.components.UiState
import com.goldensales.app.ui.components.prettyEnum
import com.goldensales.app.ui.components.toUiState
import com.goldensales.app.ui.theme.DangerRed
import com.goldensales.app.ui.theme.MutedText
import kotlinx.coroutines.launch

@HiltViewModel
class UsersViewModel @Inject constructor(private val api: AuthApi) : ViewModel() {
    var state by mutableStateOf<UiState<List<AdminUserDto>>>(UiState.Loading)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        load()
    }

    fun load() {
        if (state !is UiState.Data) state = UiState.Loading
        viewModelScope.launch {
            state = apiCall { api.users(size = 200).content }.toUiState()
        }
    }

    fun update(user: AdminUserDto, request: UpdateUserRequest) {
        error = null
        viewModelScope.launch {
            apiCall { api.updateUser(user.id, request) }
                .onSuccess { load() }
                .onFailure { error = it.message }
        }
    }
}

private data class PendingChange(val user: AdminUserDto, val request: UpdateUserRequest, val description: String)

@Composable
fun UsersScreen(viewModel: UsersViewModel, currentUserId: Long, onBack: () -> Unit) {
    var pending by remember { mutableStateOf<PendingChange?>(null) }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader("Manage users", onBack = onBack)
        when (val state = viewModel.state) {
            UiState.Loading -> LoadingBox()
            is UiState.Error -> ErrorBox(state.message, onRetry = viewModel::load)
            is UiState.Data -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Text(
                        "Admins can record sales, payments and refunds, and manage products, customers and users.",
                        color = MutedText,
                    )
                    InlineError(viewModel.error)
                }
                items(state.value, key = { it.id }) { user ->
                    val isSelf = user.id == currentUserId
                    InfoCard {
                        Text(user.name + if (isSelf) " (you)" else "", fontWeight = FontWeight.SemiBold)
                        Text(user.email, color = MutedText, style = MaterialTheme.typography.bodySmall)
                        Text(
                            prettyEnum(user.role) + if (user.active) "" else " · deactivated",
                            color = if (user.active) MutedText else DangerRed,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (!isSelf) {
                            Row {
                                val makeAdmin = user.role != "ADMIN"
                                TextButton(onClick = {
                                    pending = PendingChange(
                                        user,
                                        UpdateUserRequest(role = if (makeAdmin) "ADMIN" else "USER"),
                                        if (makeAdmin) "make ${user.name} an admin" else "remove admin access from ${user.name}",
                                    )
                                }) { Text(if (makeAdmin) "Make admin" else "Remove admin") }
                                TextButton(onClick = {
                                    pending = PendingChange(
                                        user,
                                        UpdateUserRequest(active = !user.active),
                                        if (user.active) "deactivate ${user.name}'s account" else "reactivate ${user.name}'s account",
                                    )
                                }) {
                                    Text(if (user.active) "Deactivate" else "Reactivate", color = if (user.active) DangerRed else MutedText)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pending?.let { change ->
        ConfirmDialog(
            title = "Are you sure?",
            message = "This will ${change.description}. If they are signed in now, the change fully applies " +
                "when their current sign-in expires (within an hour).",
            confirmLabel = "Confirm",
            onConfirm = {
                viewModel.update(change.user, change.request)
                pending = null
            },
            onDismiss = { pending = null },
        )
    }
}
