package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.residBanDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "residban_settings"
)

data class WebhookSettings(
    val webhookUrl: String = DEFAULT_WEBHOOK_URL,
    val secretKey: String = DEFAULT_SECRET_KEY,
    val autoSendOnShare: Boolean = true,
    val customBankKeywordsRaw: String = ""
) {
    val isConfigured: Boolean
        get() = webhookUrl.isNotBlank() &&
            webhookUrl != DEFAULT_WEBHOOK_URL &&
            (webhookUrl.startsWith("https://") || webhookUrl.startsWith("http://")) &&
            secretKey.isNotBlank()

    val customBankKeywords: List<String>
        get() = customBankKeywordsRaw
            .split(",", "،", "\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    companion object {
        const val DEFAULT_WEBHOOK_URL = "https://your-domain.com/api/sms"
        const val DEFAULT_SECRET_KEY = "MY_SUPER_SECRET_KEY"
    }
}

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val WEBHOOK_URL = stringPreferencesKey("webhook_url")
        val SECRET_KEY = stringPreferencesKey("secret_key")
        val AUTO_SEND_ON_SHARE = booleanPreferencesKey("auto_send_on_share")
        val CUSTOM_KEYWORDS = stringPreferencesKey("custom_bank_keywords")
    }

    val settingsFlow: Flow<WebhookSettings> = context.residBanDataStore.data.map { prefs ->
        WebhookSettings(
            webhookUrl = prefs[Keys.WEBHOOK_URL] ?: WebhookSettings.DEFAULT_WEBHOOK_URL,
            secretKey = prefs[Keys.SECRET_KEY] ?: WebhookSettings.DEFAULT_SECRET_KEY,
            autoSendOnShare = prefs[Keys.AUTO_SEND_ON_SHARE] ?: true,
            customBankKeywordsRaw = prefs[Keys.CUSTOM_KEYWORDS] ?: ""
        )
    }

    suspend fun getSnapshot(): WebhookSettings = settingsFlow.first()

    suspend fun saveSettings(
        webhookUrl: String,
        secretKey: String,
        autoSendOnShare: Boolean,
        customKeywordsRaw: String
    ) {
        context.residBanDataStore.edit { prefs ->
            prefs[Keys.WEBHOOK_URL] = webhookUrl.trim()
            prefs[Keys.SECRET_KEY] = secretKey.trim()
            prefs[Keys.AUTO_SEND_ON_SHARE] = autoSendOnShare
            prefs[Keys.CUSTOM_KEYWORDS] = customKeywordsRaw.trim()
        }
    }
}
