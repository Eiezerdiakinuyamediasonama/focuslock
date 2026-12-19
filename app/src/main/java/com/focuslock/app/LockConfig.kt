package com.focuslock.app

import android.content.Context

/**
 * Stores what is blocked and until when. Version A keeps this simple and local.
 * lockUntilEpochSec = the real-time moment the lock ends (checked against online time).
 */
object LockConfig {
    private const val PREFS = "focuslock_prefs"
    private const val KEY_BLOCKED = "blocked_packages"
    private const val KEY_LOCK_UNTIL = "lock_until_epoch_sec"

    // Default apps to block — the usual scroll traps. Editable later from the UI.
    private val DEFAULT_BLOCKED = setOf(
        "com.facebook.katana",       // Facebook
        "com.instagram.android",     // Instagram
        "com.zhiliaoapp.musically",  // TikTok
        "com.google.android.youtube",// YouTube
        "com.twitter.android",       // X/Twitter
        "com.snapchat.android"       // Snapchat
    )

    fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun blockedPackages(ctx: Context): Set<String> =
        prefs(ctx).getStringSet(KEY_BLOCKED, DEFAULT_BLOCKED) ?: DEFAULT_BLOCKED

    fun setBlockedPackages(ctx: Context, pkgs: Set<String>) {
        prefs(ctx).edit().putStringSet(KEY_BLOCKED, pkgs).apply()
    }

    fun lockUntilEpochSec(ctx: Context): Long =
        prefs(ctx).getLong(KEY_LOCK_UNTIL, 0L)

    fun setLockForDays(ctx: Context, days: Int, nowEpochSec: Long) {
        val until = nowEpochSec + days.toLong() * 24L * 3600L
        prefs(ctx).edit().putLong(KEY_LOCK_UNTIL, until).apply()
    }

    /** Lock is active if we have a future end time. Uses the caller-provided (trusted) time. */
    fun isLockActive(ctx: Context, trustedNowEpochSec: Long): Boolean =
        lockUntilEpochSec(ctx) > trustedNowEpochSec
}
