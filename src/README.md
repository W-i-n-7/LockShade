# LockShade — experimental Vector/Xposed module

Source project targeting Galaxy S23 Ultra SM-S918B, One UI 6.1 / Android 14.
**Not device-tested and not a security guarantee.** This project was built into a separate experimental APK, not device-tested. Do not assume it blocks all entry
points, survives every SystemUI restart, or protects against physical theft.

## Design

Uses Vector's legacy Xposed API. Hooks only `com.android.systemui`:
* Returns false from `CommandQueue.panelsEnabled()` when Android reports that
  the keyguard is showing. Samsung's PhoneStatusBarView checks that method.
* Adds QuickSettingsController and NotificationPanelViewController expansion gates.
* Blocks the known lock-screen shade-drag eligibility methods and
  `goToLockedShade` while keyguard is showing. The source names are based on
  an independently published Samsung SystemUI dump, not your exact firmware.
* Does not modify global status-bar flags, inject touch gestures, or request root.
  Vector injects this module into SystemUI. The normal lock-screen UI, notification
  cards, and PIN keypad are not deliberately hidden. This is about the pull-down
  panel, not preventing lock-screen notifications from being shown.

The keyguard test is `KeyguardManager.isKeyguardLocked()`, which tracks a showing
keyguard, including when occluded. If state is unavailable, the module fails
open (does not block) rather than risking broken SystemUI. Builds or alternate
paths may bypass these hooks. Lockscreen notification cards and their actions
are separate; change Android lock-screen notification settings to hide those.

## Build on a computer

Requires JDK 17, Android SDK Platform 34, Android build tools, and Gradle 8.7.
Internet access is required to resolve Android Gradle Plugin and Xposed API.
There is intentionally no prebuilt APK and no Gradle wrapper in this archive.

1. Open the project in Android Studio, let it install/sync missing components.
2. Build > Build Bundle(s) / APK(s) > Build APK(s). Or with Gradle 8.7: `gradle :app:assembleDebug`.
3. Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Install and test (after making a recovery plan)

1. Make sure you can recover from a broken SystemUI using your existing root
   manager / Vector disable procedure. Do not proceed if you cannot recover.
   Keep ADB enabled and authorized if it is part of your recovery plan.
2. Install the debug APK normally; it has no launcher icon.
3. In Vector, enable LockShade and scope **only System UI** (`com.android.systemui`).
   Do not add System Framework. Reboot.
4. Have fingerprint AND PIN/password available. Verify PIN entry, swipe-to-unlock,
   biometrics, calls, emergency access and normal unlocked notifications first.
5. While genuinely locked (disable Extend Unlock and automatic face unlock during
   testing), try pulling from top, dragging a notification, two-finger pulls,
   lock-screen shortcuts and accessibility actions. Repeat after reboot, after
   SystemUI restarts, on AOD/wake and with biometric unlock enabled. Check unlocked
   behavior too. Do not rely on it for security unless all paths pass, and remember
   it can fail after a firmware update.
6. If there are problems, disable the module in Vector and reboot. If SystemUI is
   unusable, use the recovery method you verified before installing; do not guess
   commands that might remove all root modules.

## Diagnostics

Look for `LockShade:` lines in Vector's module logs or `adb logcat -s LSPosed-Bridge`.
`installed CommandQueue.panelsEnabled gate` indicates the main hook attached.
The log lists each transition hook, or reports MISSING. Log tags vary with
framework versions; search the unfiltered log for `LockShade:` if necessary.
No per-touch or sensitive data is logged.

If the shade still opens, capture the Vector log and exact firmware build number.
The source dump is not guaranteed to match your build. We may need a SystemUI
class/method dump from your device, and may need to revise hooks. It is expected
that SystemUI hooking can conflict with other Xposed modules.

## Research

* Samsung decompiled `CommandQueue` and `PhoneStatusBarView`: https://github.com/488315/samsung_framework/tree/main/SystemUI-Jadx/sources/com/android/systemui
* Samsung decompiled `LockscreenShadeTransitionController`: https://github.com/488315/samsung_framework/blob/main/SystemUI-Jadx/sources/com/android/systemui/statusbar/LockscreenShadeTransitionController.java
* Vector supports legacy Xposed modules: https://github.com/JingMatrix/Vector
