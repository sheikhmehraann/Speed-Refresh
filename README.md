# Speed Refresh

Speed Refresh is a lightweight Android utility written in Kotlin and Jetpack Compose for switching the display refresh rate on devices that support multiple refresh rates.

## Features

- Lists hardware display refresh rates reported by the device.
- Shows the current active refresh rate on launch and updates live when the display mode changes.
- Supports three execution backends:
  - Root (`su`)
  - Shizuku
  - ADB / System Settings (`WRITE_SETTINGS` or `WRITE_SECURE_SETTINGS`)
- Material 3 interface with dynamic colors, AMOLED dark mode, custom seed colors, palette styles, and a frosted navigation bar.

## How It Works

When you select a refresh rate, Speed Refresh resolves the matching hardware mode index from `Display.getSupportedModes()` and applies:

- `service call SurfaceFlinger 1035 i32 <index>`
- `peak_refresh_rate`, `min_refresh_rate`, and `user_refresh_rate` in `Settings.System`
- `miui_refresh_rate` in `Settings.Secure`
- `oneplus_screen_refresh_rate` in `Settings.Global`

## ADB Permission (Without Root or Shizuku)

If you want to use ADB / System Settings mode without Root or Shizuku, grant `WRITE_SECURE_SETTINGS` once from a computer:

```bash
adb shell pm grant com.speedrefresh.app android.permission.WRITE_SECURE_SETTINGS
```

## Building

Open the project in Android Studio or build from the command line with Gradle:

```bash
gradle assembleRelease
```

The release APK is written to `app/build/outputs/apk/release/app-release.apk`.
