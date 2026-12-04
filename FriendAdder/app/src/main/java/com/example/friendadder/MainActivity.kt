package com.example.friendadder

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private fun isServiceEnabled(): Boolean {
        val expected = ComponentName(this, CancelInvitationsService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return enabled.split(':').any { it.equals(expected, true) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 36, 28, 36)
            setBackgroundColor(0xFF111111.toInt())
        }
        val info = TextView(this).apply {
            text = "Open Facebook and navigate to Sent invitations first. Start the automation only on that page. It taps the exact French cancellation label and scrolls to continue."
            textSize = 16f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 24)
        }
        val title = TextView(this).apply {
            text = "CANCEL INVITATIONS"
            textSize = 23f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        val enable = Button(this).apply {
            text = "ENABLE ACCESSIBILITY"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }
        val start = Button(this).apply {
            text = "START"
            setOnClickListener {
                if (!isServiceEnabled()) {
                    info.text = "Enable Cancel Invitations in Android Accessibility settings, then return and press START."
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                } else {
                    getSharedPreferences("cancel_settings", MODE_PRIVATE).edit().putBoolean("running", true).apply()
                    sendBroadcast(Intent(CancelInvitationsService.ACTION_CONTROL).setPackage(packageName).putExtra("running", true))
                    info.text = "RUNNING. Keep Facebook on Sent invitations. Press STOP to halt."
                }
            }
        }
        val stop = Button(this).apply {
            text = "STOP"
            setOnClickListener {
                getSharedPreferences("cancel_settings", MODE_PRIVATE).edit().putBoolean("running", false).apply()
                sendBroadcast(Intent(CancelInvitationsService.ACTION_CONTROL).setPackage(packageName).putExtra("running", false))
                info.text = "STOPPED."
            }
        }
        listOf(title, info, enable, start, stop).forEach {
            layout.addView(it, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 18 })
        }
        setContentView(layout)
    }
}