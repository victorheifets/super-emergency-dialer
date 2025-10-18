# Install Super Emergency Dialer on Physical Device

## APK Information
- **File**: `super-emergency-dialer-56-core-debug.apk`
- **Location**: `app/build/outputs/apk/core/debug/`
- **Size**: 30 MB
- **Version**: 1.2.5 (Build 56)
- **Package**: org.superemergency.dialer.debug

---

## Method 1: Install via USB (ADB)

### Prerequisites
1. USB cable to connect phone to computer
2. USB debugging enabled on Android device
3. ADB installed on computer (already available)

### Steps

#### 1. Enable USB Debugging on Your Device
1. Go to **Settings** → **About Phone**
2. Tap **Build Number** 7 times to enable Developer Options
3. Go back to **Settings** → **Developer Options**
4. Enable **USB Debugging**

#### 2. Connect Device
1. Connect your Android device via USB
2. When prompted on your device, tap **Allow USB Debugging**
3. Check "Always allow from this computer" (optional)

#### 3. Verify Connection
```bash
adb devices
```
You should see your device listed (not just emulator-5554)

#### 4. Install APK
```bash
adb install -r app/build/outputs/apk/core/debug/super-emergency-dialer-56-core-debug.apk
```

#### 5. Grant Permissions
```bash
adb shell pm grant org.superemergency.dialer.debug android.permission.READ_CONTACTS
adb shell pm grant org.superemergency.dialer.debug android.permission.WRITE_CONTACTS
adb shell pm grant org.superemergency.dialer.debug android.permission.READ_PHONE_STATE
adb shell pm grant org.superemergency.dialer.debug android.permission.CALL_PHONE
adb shell pm grant org.superemergency.dialer.debug android.permission.READ_CALL_LOG
adb shell pm grant org.superemergency.dialer.debug android.permission.WRITE_CALL_LOG
adb shell pm grant org.superemergency.dialer.debug android.permission.ACCESS_FINE_LOCATION
adb shell pm grant org.superemergency.dialer.debug android.permission.ACCESS_COARSE_LOCATION
adb shell pm grant org.superemergency.dialer.debug android.permission.SEND_SMS
adb shell pm grant org.superemergency.dialer.debug android.permission.RECEIVE_SMS
adb shell pm grant org.superemergency.dialer.debug android.permission.RECORD_AUDIO
```

#### 6. Launch App
```bash
adb shell am start -n org.superemergency.dialer.debug/org.superemergency.dialer.activities.SplashActivity
```

---

## Method 2: Install Manually (No Computer)

### Steps

#### 1. Transfer APK to Device
Choose one of these methods:
- **Email**: Email the APK to yourself and open on phone
- **Cloud Storage**: Upload to Google Drive/Dropbox and download on phone
- **USB Transfer**: Copy APK file to phone's Download folder

#### 2. Enable Unknown Sources
1. Go to **Settings** → **Security** (or **Apps & notifications**)
2. Enable **Install unknown apps** for your file manager or browser
3. Or enable **Unknown sources** (older Android versions)

#### 3. Install APK
1. Open your file manager app
2. Navigate to where you saved the APK
3. Tap the APK file
4. Tap **Install**
5. Tap **Open** when installation completes

#### 4. Grant Permissions
When prompted, grant all permissions:
- ✅ Phone (make and manage calls)
- ✅ Contacts (read and write)
- ✅ Location (access device location)
- ✅ SMS (send and receive)
- ✅ Microphone (record audio)
- ✅ Call logs (read and write)

---

## Method 3: Quick Install Script

### For macOS/Linux
Save this as `install.sh` and run: `./install.sh`

```bash
#!/bin/bash

echo "=== Super Emergency Dialer Installation ==="
echo ""

# Check for device
echo "Checking for connected device..."
DEVICE=$(adb devices | grep -v "List" | grep -v "emulator" | grep "device$" | cut -f1)

if [ -z "$DEVICE" ]; then
    echo "❌ No physical device found!"
    echo "Please connect your device with USB debugging enabled"
    exit 1
fi

echo "✅ Device found: $DEVICE"
echo ""

# Install APK
echo "Installing APK..."
adb install -r app/build/outputs/apk/core/debug/super-emergency-dialer-56-core-debug.apk

if [ $? -eq 0 ]; then
    echo "✅ APK installed successfully"
else
    echo "❌ Installation failed"
    exit 1
fi

# Grant permissions
echo ""
echo "Granting permissions..."
adb shell pm grant org.superemergency.dialer.debug android.permission.READ_CONTACTS
adb shell pm grant org.superemergency.dialer.debug android.permission.WRITE_CONTACTS
adb shell pm grant org.superemergency.dialer.debug android.permission.READ_PHONE_STATE
adb shell pm grant org.superemergency.dialer.debug android.permission.CALL_PHONE
adb shell pm grant org.superemergency.dialer.debug android.permission.READ_CALL_LOG
adb shell pm grant org.superemergency.dialer.debug android.permission.WRITE_CALL_LOG
adb shell pm grant org.superemergency.dialer.debug android.permission.ACCESS_FINE_LOCATION
adb shell pm grant org.superemergency.dialer.debug android.permission.ACCESS_COARSE_LOCATION
adb shell pm grant org.superemergency.dialer.debug android.permission.SEND_SMS
adb shell pm grant org.superemergency.dialer.debug android.permission.RECEIVE_SMS
adb shell pm grant org.superemergency.dialer.debug android.permission.RECORD_AUDIO
echo "✅ All permissions granted"

# Launch app
echo ""
echo "Launching app..."
adb shell am start -n org.superemergency.dialer.debug/org.superemergency.dialer.activities.SplashActivity
echo ""
echo "=== Installation Complete ==="
echo "The app should now be running on your device!"
```

---

## Troubleshooting

### "Device not found"
- Ensure USB debugging is enabled
- Try a different USB cable (some cables are charge-only)
- Try a different USB port
- Restart adb: `adb kill-server && adb start-server`

### "Installation failed: INSTALL_FAILED_INSUFFICIENT_STORAGE"
- Free up space on your device (at least 100MB)
- Uninstall old version if exists

### "Installation blocked"
- Enable "Install from Unknown Sources" in Settings
- For Android 8+: Enable "Install Unknown Apps" for your file manager

### "App crashes on launch"
- Check if all permissions are granted
- Clear app data: Settings → Apps → Super Emergency Dialer → Clear Data
- Reinstall the app

### "Permission denied"
- Some permissions may require manual grant from Settings
- Go to Settings → Apps → Super Emergency Dialer → Permissions
- Enable all permissions manually

---

## Quick Commands Reference

```bash
# Check connected devices
adb devices -l

# Install APK
adb install -r app/build/outputs/apk/core/debug/super-emergency-dialer-56-core-debug.apk

# Uninstall (if needed)
adb uninstall org.superemergency.dialer.debug

# Launch app
adb shell am start -n org.superemergency.dialer.debug/org.superemergency.dialer.activities.SplashActivity

# View logs
adb logcat | grep "superemergency"

# Check if app is running
adb shell ps | grep org.superemergency.dialer.debug

# Take screenshot
adb shell screencap -p /sdcard/screenshot.png
adb pull /sdcard/screenshot.png
```

---

## Post-Installation Testing

### 1. Basic Functionality
- ✅ App launches without crashes
- ✅ All tabs visible (Favorites, Recents, Contacts)
- ✅ Settings accessible

### 2. Emergency Setup
1. Go to Settings (three dots menu)
2. Scroll to **Emergency** section
3. Enable emergency functionality
4. Add emergency contacts (at least 2)
5. Configure timeout (5-35 seconds)
6. Enable round-robin calling

### 3. Test Emergency Call
⚠️ **WARNING**: This will actually call the emergency contacts!
1. Tap the emergency button (if visible)
2. Or use the widget
3. Verify round-robin calling works
4. Verify timeout works

### 4. Test SMS Commands
From another phone, send SMS to your test device:
- `EMRG:STATUS` - Should receive system status
- `EMRG:LOCATION` - Should receive Google Maps link
- `EMRG:VOLUME_MAX` - Should set volume to max
- `EMRG:RING` - Should trigger ringtone

### 5. Test Widget
1. Long-press home screen
2. Tap Widgets
3. Find "Super Emergency Dialer"
4. Drag to home screen
5. Tap widget to trigger emergency

---

## Files Included

**APK**: `super-emergency-dialer-56-core-debug.apk` (30 MB)
**Documentation**:
- `PROJECT_STATUS.md` - Complete project status
- `E2E_TEST_RESULTS.md` - Test results
- `INSTALL_ON_DEVICE.md` - This file
- `.github/RELEASE_CHECKLIST.md` - Release process

---

**Ready to Install!** 🚀

Choose your preferred method above and follow the steps.
