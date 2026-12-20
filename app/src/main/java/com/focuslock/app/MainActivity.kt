package com.focuslock.app

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.concurrent.thread

/**
 * Minimal setup screen (version A). Steps:
 *  1) Turn on device admin (uninstall resistance).
 *  2) Turn on the accessibility service (the blocker).
 *  3) Start a lock for N days.
 * No unlock button anywhere.
 */
class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 80, 50, 50)
        }

        root.addView(TextView(this).apply {
            text = "FocusLock"
            textSize = 28f
        })
        val status = TextView(this).apply { setPadding(0, 20, 0, 30) }
        root.addView(status)

        root.addView(Button(this).apply {
            text = "1 · Enable uninstall protection (device admin)"
            setOnClickListener { requestDeviceAdmin() }
        })
        root.addView(Button(this).apply {
            text = "2 · Enable the blocker (accessibility)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })
        root.addView(Button(this).apply {
            text = "3 · Start a 7-day lock"
            setOnClickListener { startLock(7) }
        })
        root.addView(Button(this).apply {
            text = "Start a 90-day lock"
            setOnClickListener { startLock(90) }
        })

        root.addView(TextView(this).apply {
            setTextColor(Color.GRAY)
            textSize = 12f
            setPadding(0, 40, 0, 0)
            text = "Escape hatch (version A), from your laptop only — if a bug ever traps you:\n" +
                "1) adb shell settings delete secure enabled_accessibility_services\n" +
                "2) adb shell am force-stop com.focuslock.app\n" +
                "3) On phone: Settings > Device admin apps > FocusLock > Deactivate\n" +
                "4) adb uninstall com.focuslock.app"
        })

        setContentView(root)
        refreshStatus(status)
    }

    private fun refreshStatus(status: TextView) {
        thread {
            val now = TimeChecker.fetchOnlineEpochSec() ?: (System.currentTimeMillis() / 1000L)
            val active = LockConfig.isLockActive(this, now)
            val until = LockConfig.lockUntilEpochSec(this)
            runOnUiThread {
                status.text = if (active)
                    "LOCK ACTIVE until epoch $until. Blocking ${LockConfig.blockedPackages(this).size} apps."
                else "No active lock yet."
            }
        }
    }

    private fun requestDeviceAdmin() {
        val cn = ComponentName(this, LockAdminReceiver::class.java)
        val i = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, cn)
            .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "FocusLock uses this to resist being uninstalled while a lock is running.")
        startActivity(i)
    }

    private fun startLock(days: Int) {
        thread {
            val now = TimeChecker.fetchOnlineEpochSec()
            runOnUiThread {
                if (now == null) {
                    Toast.makeText(this, "Need internet once to start the lock (real-time check).", Toast.LENGTH_LONG).show()
                    return@runOnUiThread
                }
                LockConfig.setLockForDays(this, days, now)
                KeepAliveService.start(this)
                Toast.makeText(this, "$days-day lock started. No turning back now. 💪", Toast.LENGTH_LONG).show()
            }
        }
    }
}
