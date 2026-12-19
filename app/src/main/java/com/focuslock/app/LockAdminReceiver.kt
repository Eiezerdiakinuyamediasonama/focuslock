package com.focuslock.app

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * Device admin. While this admin is active, Android will NOT let the app be
 * uninstalled the normal way (long-press -> uninstall). To remove it you must
 * first deactivate device admin in Settings — which the accessibility service
 * guards against during a lock. Version-A escape: from a laptop with ADB:
 *   adb shell dpm remove-active-admin com.focuslock.app/.LockAdminReceiver
 *   adb uninstall com.focuslock.app
 */
class LockAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        Toast.makeText(context, "FocusLock protection enabled", Toast.LENGTH_SHORT).show()
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "Turning this off removes FocusLock's protection. The lock is supposed to run its full length."
    }
}
