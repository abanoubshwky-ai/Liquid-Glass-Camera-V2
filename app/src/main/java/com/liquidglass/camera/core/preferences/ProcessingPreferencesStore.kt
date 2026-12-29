package com.liquidglass.camera.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.liquidglass.camera.core.policy.QualityPreference
import com.liquidglass.camera.core.policy.UserProcessingPreferences
import com.liquidglass.camera.ui.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.processingPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "liquid_glass_processing_prefs"
)

class ProcessingPreferencesStore(private val context: Context) {

    val preferencesFlow: Flow<UserProcessingPreferences> =
        context.processingPrefsDataStore.data.map { prefs ->
            val qualityName = prefs[KEY_QUALITY_PREFERENCE] ?: QualityPreference.BALANCED.name
            val quality = runCatching { QualityPreference.valueOf(qualityName) }
                .getOrDefault(QualityPreference.BALANCED)

            UserProcessingPreferences(
                cloudProcessingEnabled = prefs[KEY_CLOUD_ENABLED] ?: false,
                wifiOnlyForCloud = prefs[KEY_WIFI_ONLY] ?: true,
                qualityPreference = quality
            )
        }

    val languageFlow: Flow<AppLanguage> =
        context.processingPrefsDataStore.data.map { prefs ->
            AppLanguage.fromCode(prefs[KEY_APP_LANGUAGE])
        }

    suspend fun setCloudProcessingEnabled(enabled: Boolean) {
        context.processingPrefsDataStore.edit { prefs ->
            prefs[KEY_CLOUD_ENABLED] = enabled
        }
    }

    suspend fun setWifiOnlyForCloud(wifiOnly: Boolean) {
        context.processingPrefsDataStore.edit { prefs ->
            prefs[KEY_WIFI_ONLY] = wifiOnly
        }
    }

    suspend fun setQualityPreference(quality: QualityPreference) {
        context.processingPrefsDataStore.edit { prefs ->
            prefs[KEY_QUALITY_PREFERENCE] = quality.name
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.processingPrefsDataStore.edit { prefs ->
            prefs[KEY_APP_LANGUAGE] = language.code
        }
    }

    companion object {
        private val KEY_CLOUD_ENABLED = booleanPreferencesKey("cloud_processing_enabled")
        private val KEY_WIFI_ONLY = booleanPreferencesKey("wifi_only_for_cloud")
        private val KEY_QUALITY_PREFERENCE = stringPreferencesKey("quality_preference")
        private val KEY_APP_LANGUAGE = stringPreferencesKey("app_language")
    }
}
