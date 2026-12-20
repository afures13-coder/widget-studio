package com.widgetstudio.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

enum class AppTheme(val title: String) { AMOLED("AMOLED Black"), DARK("Dark Premium"), LIGHT("Light"), SYSTEM("Sistem Varsayılanı") }

data class AppSettings(
    val theme: AppTheme = AppTheme.AMOLED,
    /** null = sistem ayarını izle */
    val use24h: Boolean? = null,
    val tempUnit: String = "C",
    val cityName: String = "İstanbul",
    val lat: Double = 41.0082,
    val lon: Double = 28.9784,
    val useLocation: Boolean = false,
    val weatherIntervalMin: Int = 60,
    val onboarded: Boolean = false,
)

class SettingsRepository(private val context: Context) {
    private object K {
        val theme = stringPreferencesKey("theme")
        val use24 = stringPreferencesKey("use24")
        val unit = stringPreferencesKey("unit")
        val city = stringPreferencesKey("city")
        val lat = doublePreferencesKey("lat")
        val lon = doublePreferencesKey("lon")
        val useLoc = booleanPreferencesKey("use_location")
        val interval = intPreferencesKey("weather_interval")
        val onboarded = booleanPreferencesKey("onboarded")
    }

    val flow: Flow<AppSettings> = context.dataStore.data.map { p -> p.toSettings() }

    suspend fun get(): AppSettings = flow.first()

    private fun Preferences.toSettings() = AppSettings(
        theme = runCatching { AppTheme.valueOf(this[K.theme] ?: "AMOLED") }.getOrDefault(AppTheme.AMOLED),
        use24h = when (this[K.use24]) { "24" -> true; "12" -> false; else -> null },
        tempUnit = this[K.unit] ?: "C",
        cityName = this[K.city] ?: "İstanbul",
        lat = this[K.lat] ?: 41.0082,
        lon = this[K.lon] ?: 28.9784,
        useLocation = this[K.useLoc] ?: false,
        weatherIntervalMin = this[K.interval] ?: 60,
        onboarded = this[K.onboarded] ?: false,
    )

    suspend fun setTheme(t: AppTheme) = context.dataStore.edit { it[K.theme] = t.name }
    suspend fun setUse24h(v: Boolean?) = context.dataStore.edit { it[K.use24] = when (v) { true -> "24"; false -> "12"; null -> "system" } }
    suspend fun setTempUnit(u: String) = context.dataStore.edit { it[K.unit] = u }
    suspend fun setCity(name: String, lat: Double, lon: Double) = context.dataStore.edit {
        it[K.city] = name; it[K.lat] = lat; it[K.lon] = lon
    }
    suspend fun setUseLocation(v: Boolean) = context.dataStore.edit { it[K.useLoc] = v }
    suspend fun setWeatherInterval(min: Int) = context.dataStore.edit { it[K.interval] = min }
    suspend fun setOnboarded() = context.dataStore.edit { it[K.onboarded] = true }
}
