package com.it342g02.vibecoder.edureach.data.local

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.it342g02.vibecoder.edureach.data.remote.AuthResponse
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class UserSession(val token: String, val userId: Long, val name: String, val email: String, val role: String)

/** Keeps the JWT and user info in encrypted storage. Also holds small device-level settings. */
class SessionStore(context: Context) {

    private val prefs = EncryptedSharedPreferences.create(
        context,
        "edureach_session",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )
    private val device = context.getSharedPreferences("edureach_device", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<UserSession?> = _state

    private fun load(): UserSession? {
        val token = prefs.getString("token", null) ?: return null
        return UserSession(
            token = token,
            userId = prefs.getLong("userId", -1L),
            name = prefs.getString("name", "") ?: "",
            email = prefs.getString("email", "") ?: "",
            role = prefs.getString("role", "") ?: "",
        )
    }

    fun save(auth: AuthResponse) {
        prefs.edit()
            .putString("token", auth.token)
            .putLong("userId", auth.userId)
            .putString("name", auth.fullName)
            .putString("email", auth.email)
            .putString("role", auth.role)
            .apply()
        _state.value = load()
    }

    fun clear() {
        prefs.edit().clear().apply()
        _state.value = null
    }

    fun token(): String? = _state.value?.token

    /** Stable id for this install, sent with every sync so admins can see which device synced. */
    fun deviceId(): String {
        var id = device.getString("deviceId", null)
        if (id == null) {
            id = "android-" + UUID.randomUUID().toString().take(8)
            device.edit().putString("deviceId", id).apply()
        }
        return id
    }

    /** Cached copy of the admin's "auto-sync on Wi-Fi only" policy, used to pick WorkManager constraints. */
    var wifiOnly: Boolean
        get() = device.getBoolean("wifiOnly", false)
        set(value) { device.edit().putBoolean("wifiOnly", value).apply() }

    var lastSync: String?
        get() = device.getString("lastSync", null)
        set(value) { device.edit().putString("lastSync", value).apply() }
}
