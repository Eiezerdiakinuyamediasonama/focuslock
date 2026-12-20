package com.focuslock.app

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * The heart of the blocker. On every screen change we check:
 *  - Is a lock active right now?
 *  - Is the app in front one of the blocked ones? -> show the full-screen Block screen.
 *  - Is the user on a Settings page that could lift the block (FocusLock's app-info,
 *    the device-admin list, the deactivate dialog)? -> bounce them home.
 *
 * v0.2 fix: the old guard only fired when a Settings screen FIRST opened and only read
 * the text that screen announced at that moment. Returning to an already-open Settings
 * page via the recent-apps switcher didn't re-announce it, so the guard never re-fired.
 * Now we react to content changes too and scan the LIVE window every time, so returning
 * to the page bounces you out again — not just the first time.
 *
 * Version A stays deliberately gentle toward the rest of Settings so a bug can't
 * trap you out of your own phone. The real escape is ADB from the laptop.
 */
class BlockerAccessibilityService : AccessibilityService() {

    @Volatile private var lastTrustedNow: Long = 0L
    @Volatile private var lastTimeFetch: Long = 0L
    @Volatile private var lastScan: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        KeepAliveService.start(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val type = event.eventType
        if (type != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            type != AccessibilityEvent.TYPE_WINDOWS_CHANGED) return

        val pkg = event.packageName?.toString() ?: activeWindowPackage() ?: return

        val now = trustedNow()
        if (!LockConfig.isLockActive(this, now)) return

        // 1) Guard any Settings page that could lift the block.
        if (isSettings(pkg)) {
            // Fast path: the title/text the screen announces (reliable the moment it opens).
            val eventText = event.text?.joinToString(" ")?.lowercase() ?: ""
            var danger = isDangerText(eventText)
            // Deep path: scan the live window. Always on a new screen (STATE_CHANGED);
            // throttled on content/window storms so a return via recents is still caught.
            if (!danger) {
                val stateChange = type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                val ms = System.currentTimeMillis()
                if (stateChange || ms - lastScan >= 200) {
                    lastScan = ms
                    danger = settingsPageIsDangerous()
                }
            }
            if (danger) bounceFromSettings()
            return
        }

        // 2) Block the chosen apps.
        if (LockConfig.blockedPackages(this).contains(pkg)) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            val i = Intent(this, BlockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            startActivity(i)
        }
    }

    /**
     * Leave a dangerous Settings page. We FIRST relaunch Settings at its root with
     * CLEAR_TASK (so its back stack no longer remembers the blocked page), THEN go home.
     * Without the reset, Settings reopens on the last page — the blocked one — and
     * bounces the user repeatedly. Detection is unchanged, so the guard stays just as
     * strict; only the exit is cleaner.
     */
    private fun bounceFromSettings() {
        try {
            startActivity(Intent(Settings.ACTION_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        } catch (e: Exception) { /* ignore; home still fires */ }
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    private fun isSettings(pkg: String): Boolean =
        pkg == "com.android.settings" || pkg == "com.samsung.android.settings"

    private fun activeWindowPackage(): String? =
        try { rootInActiveWindow?.packageName?.toString() } catch (e: Exception) { null }

    /**
     * Scan the live Settings window. We only bounce when the page clearly refers to
     * FocusLock together with a way to disable/remove it (app-info, device-admin list,
     * deactivate dialog). Everything else in Settings stays usable.
     */
    private fun settingsPageIsDangerous(): Boolean {
        val root = try { rootInActiveWindow } catch (e: Exception) { null } ?: return false
        return isDangerText(collectText(root).lowercase())
    }

    /**
     * A Settings page is "dangerous" (could lift the block) only if it is one of the
     * three pages that can actually disable/remove FocusLock:
     *   - Device admin list/detail  (keyword "device admin")
     *   - FocusLock app-info        (FocusLock + "uninstall"/"force stop" buttons)
     *   - FocusLock accessibility detail (FocusLock + our own description text, or the
     *     standard "control screen / perform actions" permission disclosure)
     *
     * We deliberately do NOT bounce on the FocusLock name alone, because Samsung's
     * Settings home and search surface FocusLock as a recent/suggested item — matching
     * the name alone was kicking the user out of plain Settings. The Apps LIST and
     * search stay usable; only the actual danger pages bounce.
     */
    private fun isDangerText(text: String): Boolean {
        if (text.contains("device admin")) return true
        val fl = text.contains("focuslock") || text.contains("focus lock")
        if (!fl) return false
        if (text.contains("uninstall") || text.contains("force stop")) return true
        return text.contains("block the apps you chose") ||   // our accessibility description
            text.contains("watches which app is open") ||     // our accessibility description
            text.contains("control screen") ||                // standard a11y permission disclosure
            text.contains("perform actions")
    }

    /** Collect visible text + content descriptions from the node tree (bounded). */
    private fun collectText(root: AccessibilityNodeInfo): String {
        val sb = StringBuilder()
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.addLast(root)
        var visited = 0
        while (stack.isNotEmpty() && visited < 600) {
            val node = stack.removeLast()
            visited++
            node.text?.let { sb.append(it).append(' ') }
            node.contentDescription?.let { sb.append(it).append(' ') }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { stack.addLast(it) }
            }
        }
        return sb.toString()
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
            return if (lastTrustedNow != 0L) lastTrustedNow + (sys - lastTimeFetch) else 0L
        }
        return lastTrustedNow + (sys - lastTimeFetch)
    }

    override fun onInterrupt() {}
}
