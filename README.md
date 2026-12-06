# FocusVault — Screen Time Wallet

**FocusVault** is a 100% offline-first Android screen-time wallet and app blocker built with **Kotlin** and **Jetpack Compose (Material 3)**. Instead of relying on willpower or cloud accounts, FocusVault turns distracting apps into pay-per-minute luxuries backed by credits you earn through distraction-free focus sessions.

> **Privacy & Philosophy:** Zero cloud sync, zero analytics, zero accounts, and zero leaderboards. Every credit balance, transaction, focus timer, and app-blocking check runs strictly on-device.

---

## Key Features

- **Virtual Credit Card Ledger:** Interactive 3D-flippable virtual cards (*Focus Debit •••• 4092* and *Emergency Reserve •••• 8814*) displaying **Earned | Spent | Available** totals and a date-grouped transaction ledger with tap-to-open receipts. You start with a `15.00 CR` welcome bonus.
- **Asymmetric Per-App Rates:** Customize the unlock cost per minute (`0.50 CR` to `10.00 CR/min`) individually for each blocked app in your Vault.
- **Monotonic Focus Timer + Anti-Cheat:** Runs in a foreground service (`FOREGROUND_SERVICE_SPECIAL_USE`) backed by `SystemClock.elapsedRealtime()`, so changing Android's system clock cannot cheat the timer. Includes optional **Strict App Lock** (leaving Focus forfeits pending credits) and **Motion Detection** (`Sensor.TYPE_ACCELEROMETER` triggers a 5-second warning vibration before forfeiting).
- **Post-Session Reward Coupons:** Completing a focus session presents an interactive tap/swipe-to-reveal foil coupon awarding an extra `+10%` to `+30%` bonus (minimum `+2.00 CR`) with haptic feedback.
- **Instant `AccessibilityService` Blocker:** Intercepts `TYPE_WINDOW_STATE_CHANGED` events to immediately present `LockActivity` when a blocked app opens, and schedules exact expiration re-lock checks when an unlock window runs out.
- **Multi-Stage Biometric Checkout Sheet:** A 5-stage Material 3 bottom sheet inspired by Google Pay—duration selector & card switcher, native `BiometricPrompt` authentication, authorization spinner, animated checkmark with double-pulse haptics and a synthesized C6 → E6 bell chime, and instant app unlock.
- **Early Re-Lock Refunds:** Finished early? Tap **Re-lock Now & Refund** from the Wallet banner to lock the app immediately and receive a pro-rata credit refund for unused time.
- **Blocklist Removal Friction:** Adding apps to the Vault is free and instant; removing a blocked app requires paying a `25.00 CR` removal fee from your wallet balance.
- **Quick Settings Tile:** Add the FocusVault tile to your Android Quick Settings shade to glance at your credit balance and jump straight into **Quick Withdraw**.

---

## Installation Guide (Sideloading APK)

1. Download **`FocusVault-v1.0.0.apk`** from the [GitHub Releases](../../releases) page onto your Android device (Android 8.0 / API 26 or newer).
2. Open the `.apk` file and allow installation from unknown sources if prompted.
3. Open **FocusVault** and go to the **Vault** tab to configure Hardcore Protection permissions:
   - **Accessibility Service (Required for blocking):**
     > **Important for Android 13 / 14 / 15+:** Because FocusVault was sideloaded outside Google Play, Android marks Accessibility access as a restricted setting by default.
     > 1. Open **Android Settings → Apps → See all apps → FocusVault**.
     > 2. Tap the **⋮ (three dots)** menu in the top-right corner and select **Allow restricted settings** (confirm with your PIN/biometrics).
     > 3. Return to **FocusVault → Vault → Accessibility Service**, tap it, and toggle **FocusVault App Blocker** **On**.
   - **Display Over Other Apps:** Grant overlay permission so `LockActivity` can launch reliably over blocked apps.
   - **Battery Exemption:** Exempt FocusVault from battery optimizations so the background blocker and focus service stay active.
   - **Device Admin (Optional):** Enable Uninstall Lock to prevent impulsive uninstallation while apps remain in your Vault.

---

## Tech Stack & Architecture

FocusVault follows **MVVM + Clean Architecture** layered into `data`, `domain`, `service`, and `ui`:

| Layer | Technologies & Components |
| --- | --- |
| **UI** | Kotlin, Jetpack Compose (Material 3), Navigation Compose, `graphicsLayer` 3D card animation, Canvas animations |
| **State & Concurrency** | ViewModels, Kotlin Coroutines, `StateFlow`, `ProcessLifecycleOwner` |
| **Persistence** | Room (`ksp`) with `@Transaction` atomic ledger operations (`WalletEntity`, `VirtualCardEntity`, `BlockedAppEntity`, `TransactionEntity`) |
| **Security & Feedback** | `androidx.biometric:biometric` (`BIOMETRIC_STRONG \| DEVICE_CREDENTIAL`), `VibrationEffect`, synthesized 44.1 kHz PCM `AudioTrack` chime |
| **System Enforcement** | `AccessibilityService`, `ForegroundService` (`specialUse`), `SensorManager` (`TYPE_ACCELEROMETER`), `DeviceAdminReceiver`, `TileService` |

---

## Building From Source

### Prerequisites
- **JDK 17+** (tested with JDK 21)
- **Android SDK** with **Platform 35** and **Build-Tools 35.0.0**

### Debug Build
```bash
git clone https://github.com/voidfrz/FocusVault.git
cd FocusVault
./gradlew testDebugUnitTest assembleDebug
```
The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

### Release Build
By default, if `keystore.properties` is not present in the project root, `./gradlew assembleRelease` cleanly falls back to debug signing so contributors can test minified R8 release builds without private keys.

To sign with your own release keystore, create a gitignored `keystore.properties` file in the project root:
```properties
storeFile=focusvault-release.jks
storePassword=your-store-password
keyAlias=focusvault
keyPassword=your-key-password
```
Then run:
```bash
./gradlew assembleRelease
```

---

## License

Licensed under the [MIT License](LICENSE).
