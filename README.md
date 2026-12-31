# Android XR Helper

Check wireless debugging, find your latest build, and see how your headset is doing without leaving Home Space.

![Android XR Helper showing USB status, a wireless address, My Apps, and device health](docs/screenshots/dashboard.png)

The screenshots use sample apps, connection details, and health readings. [See the narrow layout](docs/screenshots/compact.png).

## Build and Install

Use JDK 17, Android SDK 36, and [Android SDK Platform Tools](https://developer.android.com/tools/releases/platform-tools). The app runs on Android 11 (API 30) or later. Open the project in Android Studio or set `ANDROID_HOME` to your SDK folder. Connect a device with USB debugging authorized or an existing wireless ADB connection.

From PowerShell on Windows, run these commands from the folder where you want the checkout.

```powershell
git clone https://github.com/lancelarsen/AndroidXRHelper.git
cd AndroidXRHelper
.\gradlew.bat assembleDebug
adb devices -l
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.lancelarsen.xrhelper/.MainActivity
```

On macOS or Linux, use `./gradlew assembleDebug`. If multiple devices appear, add `-s SERIAL` after `adb` for installation and launch. Updates require the same signing key. The original XR Helper package ID is unchanged.

## Connect Over Wi-Fi

Connect the headset and computer to the same trusted Wi-Fi network. Select **Wireless Debugging** on the dashboard to open settings. Turn on wireless debugging and approve the network if Android asks.

**Pair & Connect** shows the debugging setting and checks whether the headset's advertised connection port accepts local connections. Run `adb devices -l` on the computer first. If the headset's wireless entry shows `device`, you're connected.

- **Pair a New Computer** — Open **Pair device with pairing code** on the headset. On your computer, run `adb pair IP:PAIRING_PORT` with the temporary address from that dialog. Enter the code when prompted.
- **Previously Paired** Run the displayed `adb connect IP:PORT` command on the computer. If discovery fails, use the main Wireless debugging screen's address. **Copy Command on Headset** copies to the headset clipboard.

Run `adb devices -l` on your computer to verify the connection. See the [Android ADB guide](https://developer.android.com/tools/adb).

USB debugging, cable configuration, and wireless debugging are separate indicators. A configured USB connection alone cannot confirm computer authorization. Android may hide the USB state or debugging settings. Unknown means the app could not read the value.

### Optional Direct Enablement

The standard build opens Android Settings. For a personal development device, you can build a debug variant that requests [WRITE_SECURE_SETTINGS](https://developer.android.com/reference/android/Manifest.permission#WRITE_SECURE_SETTINGS). This broad permission allows changes to other protected system settings. Review the source before granting it. Some devices reject the grant or ignore the wireless setting.

```powershell
.\gradlew.bat -PdirectEnable=true assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant com.lancelarsen.xrhelper android.permission.WRITE_SECURE_SETTINGS
```

When wireless debugging is off, **Enable** asks for confirmation before requesting it. Android still controls network approval and pairing. Keep an authorized USB connection available. To remove the grant, run `adb shell pm revoke com.lancelarsen.xrhelper android.permission.WRITE_SECURE_SETTINGS`. Direct enablement has been build-tested only.

## My Apps

My Apps lists likely sideloaded launcher apps with the most recently updated first. Android sometimes omits the installer, so an unknown source can include a store app. System apps, test-only packages, and recognized store installs are excluded by default. Hold an icon in **All Apps** to add it or in **My Apps** to hide it. Your choices survive updates. Android controls which launcher activities are visible.

## Device Info and Quick Settings

The battery and storage gauges show the fraction remaining, from red at empty to green at full. The thermal arc shows battery temperature on a 0–60 °C scale. Android’s thermal status determines its color. The RAM gauge shows available memory and turns red when Android reports low memory. Storage and RAM totals reflect the data partition and memory available to Android, in decimal GB.

Select the health panel for battery temperature, memory, thermal status, free storage, Wi-Fi signal, uptime, model, Android version, and XR capabilities reported by Android. Feature declarations do not guarantee runtime access. **Copy Diagnostics** copies this summary locally. **Quick Settings** opens common system controls.

The app uses network and Wi-Fi state plus Internet access for local ADB service discovery. It has no analytics or remote reporting.

## Verification

Run `./gradlew testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest`. For the optional device test, install both debug APKs on a Wi-Fi device with launcher apps. The test changes the clipboard and temporarily toggles a My Apps selection.

```powershell
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.lancelarsen.xrhelper.test/com.lancelarsen.xrhelper.SmokeTest
```

Look for `PASS:`. Add `-e endpoint 192.0.2.1:42133` after `-w` with the actual IPv4 connection address to check the display and clipboard.

## License

[MIT](LICENSE) · [Third-Party Notices](THIRD_PARTY_NOTICES.md)

Created by [Lance Larsen](https://lancelarsen.com) | [GitHub Repo](https://github.com/lancelarsen/AndroidXRHelper)
