# RemoteToggle

**RemoteToggle** is a native Android app (Kotlin + Jetpack Compose + Material 3) that lets you remotely control the system settings of a **Target** Android phone (e.g., Mom's phone) from a **Controller** Android phone over the internet—without needing to be on the same Wi-Fi network—with zero server costs using **Firebase Realtime Database**.

---

## 1. Architecture Overview

- **Single APK, Dual Role:** On first launch, choose **Controller Mode** (My Phone) or **Target Mode** (Mom's Phone). You can switch roles later from the top-right swap button.
- **Zero-Cost Backend:** Uses **Firebase Realtime Database** for instant command delivery, live `.info/connected` + `onDisconnect()` online/offline presence, and hardware telemetry under:
  - `devices/{deviceId}/status`
  - `devices/{deviceId}/commands/{cmdId}`
- **Persistent Target Listener:** Target Mode runs `TargetKeepAliveService` (a `specialUse` Foreground Service with a low-priority notification) and a `BootCompletedReceiver` so it auto-starts after a phone reboot or app update.
- **Modern Android 10–15 Support (`SettingsExecutor`):**
  - **Bluetooth, Ringer/Volume, Brightness, DND:** Uses `BluetoothManager`, `AudioManager`, `Settings.System`, and `NotificationManager`.
  - **Airplane Mode / Network Reset:** Uses `Settings.Global.putInt` + `ACTION_AIRPLANE_MODE_CHANGED` broadcast (via `WRITE_SECURE_SETTINGS`), waits 5 seconds, then turns Airplane Mode OFF. Automatically falls back to `QuickSettingsAccessibilityService` if `WRITE_SECURE_SETTINGS` is not granted.
  - **Wi-Fi, Mobile Data, Hotspot (Android 10+):** Uses `QuickSettingsAccessibilityService` to expand Quick Settings (`GLOBAL_ACTION_QUICK_SETTINGS`), locate the matching tile (including Android 12+ "Internet" panel support), click it, and collapse the shade.

---

## 2. Firebase Setup (Zero-Cost Spark Plan)

A placeholder `app/google-services.json` (and `app/google-services.json.example`) is included so the project compiles out of the box. To enable live syncing over the internet:

1. Go to the [Firebase Console](https://console.firebase.google.com/) and click **Add project**.
2. Go to **Build → Realtime Database → Create Database**.
3. Start in **Test mode** (or apply the rules below) and note your database URL.
4. Go to **Project Settings (gear icon) → Add app → Android**:
   - **Android package name:** `com.remotetoggle.app`
   - **App nickname:** `RemoteToggle`
5. Download `google-services.json` and replace:
   ```
   RemoteToggle/app/google-services.json
   ```

### Recommended Realtime Database Rules
```json
{
  "rules": {
    "devices": {
      "$deviceId": {
        ".read": true,
        ".write": true
      }
    }
  }
}
```
*(Every incoming command is verified on the Target device against the 4-digit Pairing PIN stored locally in DataStore.)*

---

## 3. One-Time Target Phone Setup

Install the APK on the Target phone, open **RemoteToggle**, and select **Target Mode**.

1. **Grant `WRITE_SECURE_SETTINGS` via ADB (Once):**
   Enable **USB Debugging** on the Target phone, connect it to your computer, and run:
   ```bash
   adb shell pm grant com.remotetoggle.app android.permission.WRITE_SECURE_SETTINGS
   ```
   *(You can also copy this exact command directly from the Target Mode screen.)*
2. **Notification Permission:** Tap **Notification Permission** in the Setup Checklist to allow the low-priority listener notification (Android 13+).
3. **Battery Optimization Exempt:** Tap **Battery Optimization Exempt** so Android doesn't kill the background listener.
4. **Accessibility Service:** Tap **Accessibility Service** and enable **RemoteToggle Quick Settings Helper** (required for Wi-Fi, Mobile Data, and Hotspot toggling on Android 10–15).
5. **Optional Permissions:**
   - **Modify System Settings** (`WRITE_SETTINGS`) for remote Brightness control.
   - **Do Not Disturb Access** so **Max Ring** can override silent/DND mode.

---

## 4. Pairing Controller & Target

1. On the **Target phone**, note the **6-character Device ID** (e.g., `K7M4P2`) and **4-digit Pairing PIN** (e.g., `4829`).
2. On the **Controller phone**, choose **Controller Mode**, enter the Device ID and PIN, and tap **Connect to Target**. Credentials are saved locally via Jetpack DataStore.

---

## 5. Building the Release APK

Open the `RemoteToggle` folder in **Android Studio** (Ladybug or newer, JDK 17), or build via command line:

```bash
# Debug APK
./gradlew assembleDebug

# Release APK
./gradlew assembleRelease
```

The generated APKs will be located at:
- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/apk/release/app-release-unsigned.apk`

> To install on a device with a release signing key, configure a keystore in Android Studio via **Build → Generate Signed App Bundle / APK**.
