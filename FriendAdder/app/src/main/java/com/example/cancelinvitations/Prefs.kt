package com.example.cancelinvitations

import android.content.Context

object Prefs {
    private const val PREF_NAME = "cancel_invitations_prefs"
    private const val KEY_TARGET_TEXT = "target_text"
    private const val KEY_CLICK_DELAY = "click_delay_ms"
    private const val KEY_MAX_CLICKS = "max_clicks"

    fun getTargetText(context: Context): String {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_TARGET_TEXT, "Annuler l'invitation") ?: "Annuler l'invitation"
    }

    fun getClickDelayMs(context: Context): Long {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_CLICK_DELAY, 1200L).coerceAtLeast(300L)
    }

    fun getMaxClicks(context: Context): Int {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_MAX_CLICKS, 0).coerceAtLeast(0)
    }

    fun save(context: Context, targetText: String, delayMs: Long, maxClicks: Int) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TARGET_TEXT, targetText.ifBlank { "Annuler l'invitation" })
            .putLong(KEY_CLICK_DELAY, delayMs.coerceAtLeast(300L))
            .putInt(KEY_MAX_CLICKS, maxClicks.coerceAtLeast(0))
            .apply()
    }
}
