package com.feelgoodinc.paymentapp.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/** Saves [Settings] on this device, so they survive app restarts. */
class SettingsStore(private val context: Context) {

    private val currency = stringPreferencesKey("currency")
    private val language = stringPreferencesKey("language")
    private val dateFormat = stringPreferencesKey("dateFormat")
    private val pushNotifications = booleanPreferencesKey("pushNotifications")
    private val emailNotifications = booleanPreferencesKey("emailNotifications")
    private val notifyInvites = booleanPreferencesKey("notifyInvites")
    private val notifyExpenses = booleanPreferencesKey("notifyExpenses")
    private val notifyPayments = booleanPreferencesKey("notifyPayments")

    /** The saved settings, or the defaults for anything not saved yet. */
    suspend fun load(): Settings {
        val saved = context.settingsDataStore.data.first()
        val default = Settings()
        return Settings(
            currency = saved[currency] ?: default.currency,
            language = saved[language] ?: default.language,
            dateFormat = saved[dateFormat] ?: default.dateFormat,
            pushNotifications = saved[pushNotifications] ?: default.pushNotifications,
            emailNotifications = saved[emailNotifications] ?: default.emailNotifications,
            notifyInvites = saved[notifyInvites] ?: default.notifyInvites,
            notifyExpenses = saved[notifyExpenses] ?: default.notifyExpenses,
            notifyPayments = saved[notifyPayments] ?: default.notifyPayments,
        )
    }

    suspend fun save(settings: Settings) {
        context.settingsDataStore.edit {
            it[currency] = settings.currency
            it[language] = settings.language
            it[dateFormat] = settings.dateFormat
            it[pushNotifications] = settings.pushNotifications
            it[emailNotifications] = settings.emailNotifications
            it[notifyInvites] = settings.notifyInvites
            it[notifyExpenses] = settings.notifyExpenses
            it[notifyPayments] = settings.notifyPayments
        }
    }
}