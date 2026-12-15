package com.goldensales.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

data class Session(val token: String, val expiresAtMillis: Long, val user: UserDto) {
    val isExpired: Boolean get() = System.currentTimeMillis() >= expiresAtMillis
}

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "session")

/**
 * Keeps the signed-in user's token on the device. The token expires after the
 * time set by the auth service (JWT_EXPIRATION_MS, one hour by default).
 */
class SessionStore(context: Context) {

    private val dataStore = context.applicationContext.sessionDataStore

    private object Keys {
        val TOKEN = stringPreferencesKey("token")
        val EXPIRES_AT = longPreferencesKey("expires_at")
        val USER = stringPreferencesKey("user")
    }

    // Updated in memory as soon as the user signs in or out, so the very next request
    // already carries (or drops) the token, without waiting for DataStore to re-emit.
    private val _session = MutableStateFlow<Session?>(null)
    val session: StateFlow<Session?> = _session.asStateFlow()

    /** Reads the saved session from disk. Called once at app start. */
    suspend fun load(): Session? = dataStore.data.first().toSession().also { _session.value = it }

    suspend fun save(auth: AuthResponse) {
        val expiresAt = System.currentTimeMillis() + auth.expiresIn * 1000
        dataStore.edit { prefs ->
            prefs[Keys.TOKEN] = auth.accessToken
            prefs[Keys.EXPIRES_AT] = expiresAt
            prefs[Keys.USER] = AppJson.encodeToString(UserDto.serializer(), auth.user)
        }
        _session.value = Session(auth.accessToken, expiresAt, auth.user)
    }

    suspend fun clear() {
        _session.value = null
        dataStore.edit { it.clear() }
    }

    private fun Preferences.toSession(): Session? {
        val token = this[Keys.TOKEN] ?: return null
        val expiresAt = this[Keys.EXPIRES_AT] ?: return null
        val user = this[Keys.USER]?.let {
            runCatching { AppJson.decodeFromString(UserDto.serializer(), it) }.getOrNull()
        } ?: return null
        return Session(token, expiresAt, user)
    }
}
