package com.goldensales.app.ui.auth

import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.goldensales.app.data.AppContainer
import com.goldensales.app.data.RegisterRequest
import com.goldensales.app.data.apiCall
import kotlinx.coroutines.launch

@HiltViewModel
class AuthViewModel @Inject constructor(private val container: AppContainer) : ViewModel() {

    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun clearError() {
        error = null
    }

    fun login(email: String, password: String, onSuccess: () -> Unit) {
        if (busy) return
        busy = true
        error = null
        viewModelScope.launch {
            container.signIn(email, password)
                .onSuccess { onSuccess() }
                .onFailure { error = it.message }
            busy = false
        }
    }

    /** Creates the account, then signs straight in with the same details. */
    fun register(name: String, email: String, password: String, onSuccess: () -> Unit) {
        if (busy) return
        busy = true
        error = null
        viewModelScope.launch {
            apiCall { container.authApi.register(RegisterRequest(name, email, password)) }
                .onSuccess {
                    container.signIn(email, password)
                        .onSuccess { onSuccess() }
                        .onFailure { e -> error = e.message }
                }
                .onFailure { error = it.message }
            busy = false
        }
    }
}
