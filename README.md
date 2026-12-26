# Graycie

Graycie automatically switches between color and grayscale as you change apps on Android.\
Choose which apps use grayscale or which ones stay in color.\
Graycie processes app changes on your device without internet access or analytics.

## Installation

1. On your computer, download the signed APK from [GitHub Releases](https://github.com/david-loe/Graycie/releases/latest). Rename it to `Graycie.apk` and install the [Android SDK Platform-Tools](https://developer.android.com/tools/releases/platform-tools) for ADB.
2. On your Android device, enable [Developer options and USB debugging](https://developer.android.com/studio/debug/dev-options). Connect it by USB, unlock it and authorize your computer.
3. Open a terminal in the folder containing `Graycie.apk` with `adb` on your PATH. Check that the device is listed as `device`, then install the app.

   ```sh
   adb devices
   adb -d install -r Graycie.apk
   ```

4. After installation succeeds, grant Graycie permission to change Android’s color correction settings.

   ```sh
   adb -d shell pm grant now.abhi.graycie android.permission.WRITE_SECURE_SETTINGS
   ```

5. Open Graycie, go to **Setup → Check Again → Open Accessibility Settings** and enable **Graycie** so it can detect app changes.
6. In **Grayscale Control**, choose **Only These** or **Except These** and select your apps. Turn Graycie on, then turn off USB debugging.
