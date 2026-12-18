# Privacy Policy — SonicDrive DSP

**Effective Date:** December 18, 2026  
**Application:** SonicDrive DSP (`com.herambh.cardsp`)  
**Developer:** Herambh Software Technologies and Solutions  
**Contact:** vedantgolegaonkar@gmail.com  

---

## 1. Overview

SonicDrive DSP is committed to protecting your privacy. The application is designed to run **100% offline on your Android device**. We do not collect, store, sell, rent, or share any personal information or usage data.

## 2. Information We Do Not Collect

SonicDrive DSP does **not** request internet access (`android.permission.INTERNET` is not declared) and does **not** include any analytics, advertising, or third-party tracking SDKs. Specifically:

- No account registration, name, email address, or contact details are collected.
- No audio recordings, media playback history, or microphone input are captured, stored, or transmitted.
- No location data, advertising IDs, or device telemetry are collected or sent off-device.

## 3. Local On-Device Storage

Your selected sound modes, equalizer band adjustments, tone/balance settings, and custom saved profiles are stored **exclusively on your device** using Android Jetpack `DataStore` (`android:allowBackup="false"`).

You can delete all locally saved settings at any time by clearing the app's storage in Android Settings or uninstalling SonicDrive DSP.

## 4. Permissions & How They Are Used

SonicDrive DSP requests only the minimum Android permissions required to process audio on your device:

- **Modify Audio Settings (`MODIFY_AUDIO_SETTINGS`)**: Applies real-time audio equalization, bass/mid/treble staging, distortion guard limiting, and dynamic range compression to your device's audio output.
- **Bluetooth Connect (`BLUETOOTH_CONNECT`, Android 12+)**: Reads the display name of your currently connected car Bluetooth or wireless audio device so the app can show which output is active. SonicDrive DSP does not scan for nearby devices, infer location, or transmit Bluetooth identifiers.
- **Foreground Service & Media Playback (`FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`)**: Keeps audio DSP processing active reliably across music and navigation apps while driving.
- **Notifications (`POST_NOTIFICATIONS`, Android 13+)**: Displays an ongoing status notification while DSP is active, including a quick **"Turn Off DSP"** control.

## 5. Third-Party Services

SonicDrive DSP does not integrate any third-party analytics, crash reporting, cloud storage, or advertising networks.

## 6. Children's Privacy

SonicDrive DSP does not knowingly collect any personal information from anyone, including children under the age of 13.

## 7. Changes to This Privacy Policy

If we update this Privacy Policy in a future release, the updated policy and effective date will be posted on this page.

## 8. Contact Us

If you have any questions about this Privacy Policy, please contact:

- **Email:** vedantgolegaonkar@gmail.com
- **Repository:** https://github.com/vedantgolegaonkar/Sonic-Drive-DSP
