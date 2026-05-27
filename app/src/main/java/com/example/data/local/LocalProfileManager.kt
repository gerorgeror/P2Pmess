package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import java.util.UUID

class LocalProfileManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("user_profile_prefs", Context.MODE_PRIVATE)

    companion object {
        const val KEY_USER_ID = "user_id"
        const val KEY_USERNAME = "username"
        const val KEY_AVATAR = "avatar"
        const val KEY_SETUP_COMPLETE = "setup_complete"
    }

    init {
        // Generate a persistent unique User ID if it doesn't exist
        if (getUserId().isEmpty()) {
            val uniqueId = UUID.randomUUID().toString().take(8)
            prefs.edit().putString(KEY_USER_ID, uniqueId).apply()
        }
    }

    fun getUserId(): String {
        return prefs.getString(KEY_USER_ID, "") ?: ""
    }

    fun getUsername(): String {
        return prefs.getString(KEY_USERNAME, "") ?: ""
    }

    fun getAvatar(): String {
        return prefs.getString(KEY_AVATAR, "panda") ?: "panda"
    }

    fun isSetupComplete(): Boolean {
        // Fallback check to ensure username is also not blank
        return prefs.getBoolean(KEY_SETUP_COMPLETE, false) && getUsername().isNotBlank()
    }

    fun saveProfile(username: String, avatar: String) {
        prefs.edit()
            .putString(KEY_USERNAME, username.trim())
            .putString(KEY_AVATAR, avatar)
            .putBoolean(KEY_SETUP_COMPLETE, true)
            .apply()
    }
}
