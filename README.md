# LockShade

**[Download the latest APK](https://github.com/W-i-n-7/LockShade/releases/latest)**

> **AI-generated project:** This entire project, including its code and documentation, was generated with AI. It has limited real-device testing. Review the code and use it at your own risk.

An experimental Vector/Xposed module that attempts to block the notification shade and Quick Settings while the lock screen is showing. Tested working on a Samsung Galaxy S23 Ultra (SM-S918B) running One UI 6.1 / Android 14.

> **Experimental:** The module may not block every path to the shade and should not be relied on as a security guarantee. SystemUI hooks may break after firmware updates. Make sure you have a way to disable Vector modules if SystemUI becomes unusable.

## Requirements

- Rooted Android 8.0+ device with [Vector](https://github.com/JingMatrix/Vector) installed and active
- A compatible SystemUI (other devices and versions are untested)
- A working device lock and a recovery method

## Installation

1. Download and install the APK from this repository's releases.
2. In Vector, enable **LockShade** and select **System UI** (`com.android.systemui`) as its only scope.
3. Reboot the phone.
4. Test the pull-down panel while locked and unlocked. Also check PIN entry, biometrics, calls and emergency access.

The module has no launcher icon. Its package name is `org.hdun.lockshade`.

## Build

Requires JDK 17, Android SDK Platform 34, Gradle 8.7 and internet access for dependencies. No Gradle wrapper is included.

Open the project in Android Studio and select **Build → Build APK(s)**, or run:

```sh
gradle :app:assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`. Builds signed with a different key cannot update an existing installation without uninstalling it first.

## Troubleshooting

If the panel still opens, confirm the module is enabled, scoped to System UI and that the phone has rebooted. Look for `LockShade:` entries in Vector's logs after testing; they report hook installation and the first calls detected while locked. Include those entries and your firmware build number when reporting an issue. Review logs for sensitive information before sharing them.

To remove the module, disable it in Vector, reboot, then uninstall it.
