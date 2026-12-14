package com.example.cancelinvitations

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var tvStatus: TextView
    private lateinit var etTargetText: EditText
    private lateinit var etClickDelay: EditText
    private lateinit var etMaxClicks: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatus = findViewById(R.id.tvAccessibilityStatus)
        etTargetText = findViewById(R.id.etTargetText)
        etClickDelay = findViewById(R.id.etClickDelay)
        etMaxClicks = findViewById(R.id.etMaxClicks)

        etTargetText.setText(Prefs.getTargetText(this))
        etClickDelay.setText(Prefs.getClickDelayMs(this).toString())
        etMaxClicks.setText(Prefs.getMaxClicks(this).toString())

        findViewById<Button>(R.id.btnEnableAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<Button>(R.id.btnEnableOverlay).setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } else {
                Toast.makeText(this, "Overlay permission already granted", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btnSaveConfig).setOnClickListener {
            saveSettings()
            Toast.makeText(this, "Settings saved", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnToggleOverlay).setOnClickListener {
            saveSettings()
            if (!isAccessibilityEnabled()) {
                Toast.makeText(this, "Enable Accessibility Service first", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Allow Floating Overlay permission first", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val service = CancelInvitationAccessibilityService.instance
            if (service == null) {
                Toast.makeText(this, "Service not connected yet. Toggle Accessibility off/on.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            service.toggleOverlay()
        }
    }

    override fun onResume() {
        super.onResume()
        updateStatusText()
    }

    private fun saveSettings() {
        val target = etTargetText.text.toString().trim()
        val delay = etClickDelay.text.toString().toLongOrNull() ?: 1200L
        val maxClicks = etMaxClicks.text.toString().toIntOrNull() ?: 0
        Prefs.save(this, target, delay, maxClicks)
    }

    private fun updateStatusText() {
        val a11yEnabled = isAccessibilityEnabled()
        val overlayEnabled = Settings.canDrawOverlays(this)
        tvStatus.text = "Accessibility: ${if (a11yEnabled) "Enabled" else "Disabled"} | Overlay: ${if (overlayEnabled) "Allowed" else "Not Allowed"}"
    }

    private fun isAccessibilityEnabled(): Boolean {
        val am = getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabledServices = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        return enabledServices.any {
            it.resolveInfo.serviceInfo.packageName == packageName &&
                it.resolveInfo.serviceInfo.name == CancelInvitationAccessibilityService::class.java.name
        }
    }
}
