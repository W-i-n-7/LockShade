# LockShade maintenance and build notes

## Project overview

LockShade is an AI-generated, experimental Vector/Xposed module intended to block the notification shade and Quick Settings while the lock screen is showing. The 0.2 build was reported working on a Samsung Galaxy S23 Ultra (SM-S918B), One UI 6.1 / Android 14. Other devices, Android versions, firmware builds, and shade entry paths are not verified. Do not treat it as a security guarantee.

- Repository: https://github.com/W-i-n-7/LockShade
- Releases: https://github.com/W-i-n-7/LockShade/releases/latest
- Application ID: `org.hdun.lockshade`
- Version in the shared 0.2 source: `0.2-diagnostic`, version code `2`
- Framework: [Vector](https://github.com/JingMatrix/Vector), using the legacy Xposed API
- Scope: **System UI** (`com.android.systemui`) only
- No launcher icon

## How the module works

The module hooks SystemUI in memory. The 0.2 source checks `KeyguardManager.isKeyguardLocked()` and attempts to prevent expansion using:

- `CommandQueue.panelsEnabled()`
- `LockscreenShadeTransitionController` drag eligibility and locked-shade transition methods
- `QuickSettingsController` expansion and gesture eligibility methods
- `NotificationPanelViewController` programmatic expansion entry points

These are implementation-specific SystemUI hooks, not stable public APIs. A Samsung firmware update may change or bypass them. The module fails open if it cannot determine keyguard state. Lock-screen notification cards are separate from the pull-down panel; hide them in Android settings if required.

## Build prerequisites

- JDK 17
- Gradle 8.7
- Android SDK Platform 34 and Android build tools
- Internet access for Gradle dependencies, including the Android Gradle Plugin and Xposed API

The shared source does **not** include a Gradle wrapper. Check your tools:

```sh
java -version
gradle --version
```

An older system Gradle can fail evaluating `settings.gradle` with `Could not find method dependencyResolutionManagement()`. Use Gradle 8.7 rather than changing the settings file to accommodate an unsupported version.

On Linux, one way to install Gradle 8.7 locally is:

```sh
mkdir -p "$HOME/.local/opt"
wget https://services.gradle.org/distributions/gradle-8.7-bin.zip \
  -O /tmp/gradle-8.7-bin.zip
unzip -q /tmp/gradle-8.7-bin.zip -d "$HOME/.local/opt"
```

## Debug build

From the repository root:

```sh
cd ~/LockShade
"$HOME/.local/opt/gradle-8.7/bin/gradle" :app:assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`.

Android Studio can also build the debug APK using **Build → Build APK(s)**. Debug keys are for testing; do not use them as a long-term release signing identity.

## Release signing

The key used to sign the previously shared 0.2 APK was generated in an earlier build workspace and is no longer available. It cannot be recovered from the APK. A build signed with a different key cannot update an installed APK of the same package: disable the old module in Vector, uninstall the old APK, install the newly signed build, re-enable its scope, and reboot.

Create a release keystore once:

```sh
keytool -genkeypair -v \
  -keystore ~/lockshade-release.p12 \
  -storetype PKCS12 \
  -alias lockshade \
  -keyalg RSA -keysize 4096 -validity 10000
```

Keep the keystore and password private, backed up, and out of the repository. Loss of the key prevents signing in-place updates. The configuration below assumes the key and keystore passwords are the same.

In `app/build.gradle`, add this `signingConfigs` block **inside** `android { ... }` and before `buildTypes`; replace the existing `buildTypes` block with the one below. Do not duplicate the surrounding `android` block.

```groovy
signingConfigs {
    release {
        storeFile file(System.getenv("LOCKSHADE_KEYSTORE") ?: "missing-keystore.p12")
        storePassword System.getenv("LOCKSHADE_STORE_PASSWORD")
        keyAlias "lockshade"
        keyPassword System.getenv("LOCKSHADE_STORE_PASSWORD")
    }
}

buildTypes {
    release {
        minifyEnabled false
        signingConfig signingConfigs.release
    }
}
```

In the same shell, set the keystore path, enter the password without echoing it, and build:

```sh
cd ~/LockShade
export LOCKSHADE_KEYSTORE="$HOME/lockshade-release.p12"
read -rsp "Keystore password: " LOCKSHADE_STORE_PASSWORD; echo
export LOCKSHADE_STORE_PASSWORD

"$HOME/.local/opt/gradle-8.7/bin/gradle" :app:assembleRelease
unset LOCKSHADE_STORE_PASSWORD
```

With that signing configuration, the expected output is `app/build/outputs/apk/release/app-release.apk`. Without release signing configured, Gradle may instead produce an unsigned APK; do not publish an unsigned release.

## Install and test

1. Make sure a recovery method is available if a SystemUI hook causes a lockout or crash.
2. Install the APK, enable LockShade in Vector, and scope it to **System UI only**.
3. Reboot. Test the panel while locked and unlocked, including different pull-down gestures and dragging notifications.
4. Verify PIN entry, biometric unlock, calls, emergency access, wake/AOD, and normal unlocked shade behavior.
5. Repeat after firmware updates. Disable the module in Vector and reboot if it causes problems.

A successful build or signature check does not verify runtime behavior on a device. Other Xposed modules can interact with these hooks.

## Diagnostics

Search Vector's logs for `LockShade:` after a reboot and after reproducing the issue. The 0.2 build logs hook installation, missing classes, keyguard-state failures, and the first locked calls to some hooks. Missing log lines can help distinguish a module-loading problem from a hook that is never reached. Include the exact device model, One UI/Android version, firmware build, and relevant log lines when investigating. Review logs for sensitive information before sharing them.
