# FocusLock (version A)

A stricter app blocker than Stay Focused, built for Eliezer's Samsung S23 Ultra.

## What it does
- Blocks the apps you choose (Facebook, Instagram, TikTok, YouTube, X, Snapchat by default) during a lock period.
- **No SOS / emergency unlock button** on the phone — that was the loophole in Stay Focused.
- **Resists uninstall** via device admin (you must deactivate admin first, which the blocker guards against during a lock).
- **Checks the real time online** (from an HTTPS server's Date header), so changing the phone clock can't end the lock early. Offline = fails closed (lock stays on).
- Survives reboots.

## Version A vs B
This is **version A: strong but recoverable.** If a bug ever traps you, the escape hatch is your **laptop + ADB** (about 15 min of effort — far too much for a 2am scroll urge, but it means a bug can never force a factory reset):

```
# 1) kill the guard by turning off the accessibility service
adb shell settings delete secure enabled_accessibility_services
adb shell am force-stop com.focuslock.app
# 2) on the phone: Settings > Device admin apps > FocusLock > Deactivate
# 3) remove it
adb uninstall com.focuslock.app
```

(Note: `dpm remove-active-admin` only works on test-only apps; FocusLock is a
normal app so tap-install/update keeps working, and the escape above is used instead.)

Version B (max-lock, no ADB escape) is only to be tested on an **emulator** later, never on the daily phone until proven stable.

## How it's built
Push to GitHub → GitHub Actions compiles the APK → download `app-debug.apk` from the **latest** release → install on the phone → grant device admin + accessibility → start a lock.

## Setup on the phone (one time)
1. Install the APK.
2. Open FocusLock → tap **1** (enable device admin), **2** (enable accessibility), then **3** (start a lock).
