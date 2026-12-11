package com.skoni.agentdeckpro

import android.content.Context
import org.json.JSONObject

class AppStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("agentdeck_pro_state", Context.MODE_PRIVATE)

    fun load(): AppState {
        val raw = prefs.getString(KEY_STATE, null) ?: return AppState()
        return runCatching { AppState.fromJson(JSONObject(raw)) }.getOrDefault(AppState())
    }

    fun save(state: AppState) {
        prefs.edit().putString(KEY_STATE, state.toJson().toString()).apply()
    }

    companion object {
        private const val KEY_STATE = "state_json_v1"
    }
}
