package com.focuslock.app

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

/**
 * The heart of the blocker. Every time a new screen comes to the front, we check:
 *  - Is a lock active right now?
 *  - Is the app in front one of the blocked ones? -> show the full-screen Block screen.
 *  - Is the user trying to deactivate FocusLock's device admin? -> bounce them home.
 *
 * Version A stays deliberately gentle toward the rest of Settings so a bug can't
 * trap you out of your own phone. The real escape is ADB from the laptop.
 */
class BlockerAccessibilityService : AccessibilityService() {

    @Volatile private var lastTrustedNow: Long = 0L
    @Volatile private var lastTimeFetch: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        KeepAliveService.start(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        val now = trustedNow()
        val lockActive = LockConfig.isLockActive(this, now)
        if (!lockActive) return

        // 1) Guard the device-admin "deactivate" screen so the block can't be lifted early.
        if (pkg == "com.android.settings") {
            val text = event.text?.joinToString(" ")?.lowercase() ?: ""
            if (text.contains("device admin") || text.contains("deactivate") ||
                text.contains("focuslock")) {
                performGlobalAction(GLOBAL_ACTION_HOME)
                return
            }
        }

        // 2) Block the chosen apps.
        if (LockConfig.blockedPackages(this).contains(pkg)) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            val i = Intent(this, BlockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            startActivity(i)
        }
    }

    /** Cache online time for ~10 min; if we never got it, fail closed (lock stays on). */
    private fun trustedNow(): Long {
        val sys = System.currentTimeMillis() / 1000L
        if (lastTrustedNow == 0L || sys - lastTimeFetch > 600) {
            val online = TimeChecker.fetchOnlineEpochSec()
            if (online != null) {
                lastTrustedNow = online
                lastTimeFetch = sys
                return online
            }
            // offline: if we have a past online reading, advance it by elapsed system time;
            // otherwise fail closed by returning 0 (treated as "before lockUntil" => active).
            return if (lastTrustedNow != 0L) lastTrustedNow + (sys - lastTimeFetch) else 0L
        }
        return lastTrustedNow + (sys - lastTimeFetch)
    }

    override fun onInterrupt() {}
}
