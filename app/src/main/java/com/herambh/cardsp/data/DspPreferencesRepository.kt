package com.herambh.cardsp.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dspDataStore by preferencesDataStore(name = "cardsp_settings_v1")

data class PersistedDspState(
    val dspEnabled: Boolean = false,
    val backendMode: AudioBackendMode = AudioBackendMode.AUTO_SESSION_0,
    val activeProfileId: String = BuiltInProfiles.NORMAL.id,
    val activeParameters: DspParameters = BuiltInProfiles.NORMAL.parameters,
    val customProfiles: List<DspProfile> = emptyList()
)

class DspPreferencesRepository(private val context: Context) {

    val stateFlow: Flow<PersistedDspState> = context.dspDataStore.data.map { prefs ->
        val enabled = prefs[KEY_DSP_ENABLED] ?: false
        val mode = prefs[KEY_BACKEND_MODE]
            ?.let { raw -> runCatching { AudioBackendMode.valueOf(raw) }.getOrNull() }
            ?: AudioBackendMode.AUTO_SESSION_0
        val activeId = prefs[KEY_ACTIVE_PROFILE_ID] ?: BuiltInProfiles.NORMAL.id
        val activeParams = prefs[KEY_ACTIVE_PARAMS_JSON]
            ?.let { raw -> runCatching { DspParameters.fromJson(JSONObject(raw)) }.getOrNull() }
            ?: BuiltInProfiles.ALL.firstOrNull { it.id == activeId }?.parameters
            ?: BuiltInProfiles.NORMAL.parameters
        val customList = parseCustomProfiles(prefs[KEY_CUSTOM_PROFILES_JSON])

        PersistedDspState(
            dspEnabled = enabled,
            backendMode = mode,
            activeProfileId = activeId,
            activeParameters = activeParams,
            customProfiles = customList
        )
    }

    suspend fun setDspEnabled(enabled: Boolean) {
        context.dspDataStore.edit { it[KEY_DSP_ENABLED] = enabled }
    }

    suspend fun setBackendMode(mode: AudioBackendMode) {
        context.dspDataStore.edit { it[KEY_BACKEND_MODE] = mode.name }
    }

    suspend fun selectProfile(profile: DspProfile) {
        context.dspDataStore.edit { prefs ->
            prefs[KEY_ACTIVE_PROFILE_ID] = profile.id
            prefs[KEY_ACTIVE_PARAMS_JSON] = profile.parameters.clamped().toJson().toString()
        }
    }

    suspend fun updateActiveParameters(params: DspParameters, markCustomIfPreset: Boolean = true) {
        val clamped = params.clamped()
        context.dspDataStore.edit { prefs ->
            if (markCustomIfPreset) {
                val currentId = prefs[KEY_ACTIVE_PROFILE_ID] ?: BuiltInProfiles.CUSTOM_DEFAULT.id
                val isBuiltInPreset = BuiltInProfiles.ALL.any { it.id == currentId && it.id != BuiltInProfiles.CUSTOM_DEFAULT.id }
                if (isBuiltInPreset) {
                    prefs[KEY_ACTIVE_PROFILE_ID] = BuiltInProfiles.CUSTOM_DEFAULT.id
                }
            }
            prefs[KEY_ACTIVE_PARAMS_JSON] = clamped.toJson().toString()
        }
    }

    suspend fun saveCustomProfile(name: String, params: DspParameters): DspProfile {
        val trimmed = name.trim().ifBlank { "Custom Profile" }
        val profile = DspProfile(
            id = "user_${System.currentTimeMillis()}",
            name = trimmed,
            description = "Saved automotive preset",
            isBuiltIn = false,
            parameters = params.clamped()
        )
        context.dspDataStore.edit { prefs ->
            val current = parseCustomProfiles(prefs[KEY_CUSTOM_PROFILES_JSON]).toMutableList()
            current.add(0, profile)
            prefs[KEY_CUSTOM_PROFILES_JSON] = serializeCustomProfiles(current)
            prefs[KEY_ACTIVE_PROFILE_ID] = profile.id
            prefs[KEY_ACTIVE_PARAMS_JSON] = profile.parameters.toJson().toString()
        }
        return profile
    }

    suspend fun deleteCustomProfile(profileId: String) {
        context.dspDataStore.edit { prefs ->
            val current = parseCustomProfiles(prefs[KEY_CUSTOM_PROFILES_JSON])
                .filterNot { it.id == profileId }
            prefs[KEY_CUSTOM_PROFILES_JSON] = serializeCustomProfiles(current)
            if (prefs[KEY_ACTIVE_PROFILE_ID] == profileId) {
                prefs[KEY_ACTIVE_PROFILE_ID] = BuiltInProfiles.CUSTOM_DEFAULT.id
            }
        }
    }

    private fun parseCustomProfiles(raw: String?): List<DspProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    DspProfile.fromJson(obj)?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeCustomProfiles(profiles: List<DspProfile>): String {
        val arr = JSONArray()
        profiles.forEach { arr.put(it.toJson()) }
        return arr.toString()
    }

    companion object {
        private val KEY_DSP_ENABLED = booleanPreferencesKey("dsp_enabled")
        private val KEY_BACKEND_MODE = stringPreferencesKey("backend_mode")
        private val KEY_ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        private val KEY_ACTIVE_PARAMS_JSON = stringPreferencesKey("active_params_json")
        private val KEY_CUSTOM_PROFILES_JSON = stringPreferencesKey("custom_profiles_json")
    }
}
