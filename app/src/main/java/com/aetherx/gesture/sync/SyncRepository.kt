package com.aetherx.gesture.sync

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.aetherDataStore by preferencesDataStore(name = "aetherx_profile")
data class AetherProfile(
    val sensitivity: Float = 0.68f, val trackingSpeed: Float = 0.62f, val maxHands: Int = 2,
    val soundEnabled: Boolean = true, val vibrationEnabled: Boolean = true
)
class SyncRepository(private val context: Context) {
    private object Keys {
        val SENSITIVITY = floatPreferencesKey("sensitivity")
        val TRACKING_SPEED = floatPreferencesKey("tracking_speed")
        val MAX_HANDS = intPreferencesKey("max_hands")
        val SOUND = booleanPreferencesKey("sound_enabled")
        val VIBRATION = booleanPreferencesKey("vibration_enabled")
    }
    val profileFlow: Flow<AetherProfile> = context.aetherDataStore.data.map { prefs ->
        AetherProfile(
            sensitivity = prefs[Keys.SENSITIVITY] ?: 0.68f,
            trackingSpeed = prefs[Keys.TRACKING_SPEED] ?: 0.62f,
            maxHands = prefs[Keys.MAX_HANDS] ?: 2,
            soundEnabled = prefs[Keys.SOUND] ?: true,
            vibrationEnabled = prefs[Keys.VIBRATION] ?: true
        )
    }
    suspend fun importJsonProfile(jsonString: String) {
        val root = JSONObject(jsonString)
        val settings = root.optJSONObject("settings") ?: root
        context.aetherDataStore.edit { prefs ->
            prefs[Keys.SENSITIVITY] = settings.optDouble("sensitivity", 0.68).toFloat()
            prefs[Keys.TRACKING_SPEED] = settings.optDouble("trackingSpeed", 0.62).toFloat()
            prefs[Keys.MAX_HANDS] = settings.optInt("maxHands", 2)
            prefs[Keys.SOUND] = settings.optBoolean("soundEffects", true)
            prefs[Keys.VIBRATION] = settings.optBoolean("vibration", true)
        }
    }
}
