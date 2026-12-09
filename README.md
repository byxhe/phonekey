**English** | [한국어](README.ko.md)

# PhoneKey (Tokdak / 톡닥)

Turn a spare smartphone into a **real Bluetooth keyboard with Korean (Hangul) typing** — no receiver app, no dongle, no driver.

## Why PhoneKey

Most "phone as keyboard" apps need a companion app or server running on the computer you type into. PhoneKey doesn't. The phone pairs as a **standard Bluetooth HID keyboard**, the same way a physical Bluetooth keyboard does, so:

- **Nothing to install on the receiving device.** Pair it once in the receiver's Bluetooth settings and type — Galaxy phones and tablets, Windows PCs and Macs all see it as an ordinary keyboard.
- **Works with devices that accept a Bluetooth keyboard**, including ones you can't or don't want to install software on (the iPhone build uses Bluetooth LE HID; see its note below).
- **Hangul is composed by the receiver's own Korean input method**, exactly as with a hardware keyboard, so Korean typing behaves natively. PhoneKey sends key presses, not text.
- **No internet permission.** Keystrokes go straight over Bluetooth to the paired device.

The app's name is Tokdak (톡닥); the code and repository are called PhoneKey.

> **Mouse features are experimental.** The trackpad and the gyroscope air mouse also work over the same Bluetooth HID connection, but they are still being tuned and may feel rough or behave differently between receivers. The keyboard is the main, stable feature.

## Screens

- **Portrait**: an experimental trackpad on top (tap to click, two-finger tap to right-click, two-finger scroll, long-press to drag), and below it a row of Esc, Tab, Ctrl, Alt, Win, Ins, Del, Home, End, PgUp, PgDn, arrow and F1–F12 keys, plus a keyboard with the Gboard layout (optional number row).
- **Landscape**: split full keyboard, split phone keyboard, full keyboard or phone keyboard. Along the camera edge: settings (with connection status), keyboard switch, Fn (F keys, editing keys and a number pad, like the right side of a PC keyboard) and a 🖱 switch (experimental: the whole keyboard acts as a trackpad while held; slide up to lock). A three-finger sideways swipe moves the trackpad right → centre → off.
- **Mouse (experimental)**: an air mouse driven by the gyroscope; hold the phone and turn your wrist. Left click, scroll wheel and right click at the top, a palm rest at the bottom.
- **Everywhere**: hold the space bar and slide to move the cursor. Modifier keys work either held down with another key or tapped once to apply to the next key. Windows/Android and Mac layouts. Four skins (default, dark, mechanical, gaming RGB), key sounds and haptics.

## Layout

```
spec/                     test data shared by Android and iOS: Hangul → key vectors, HID report descriptor
docs/feasibility.md       technical feasibility analysis
android/core              pure Kotlin: Hangul conversion, receiver IME model, sync, key layouts, modifiers, trackpad gestures, HID reports
android/app               Android app: Bluetooth HID, input capture, trackpad and key views, skins, screens
ios/PhoneKeyKit           Swift package: the same logic as android/core plus a Bluetooth LE HID (HOGP) peripheral
ios/PhoneKey              iPhone app (SwiftUI + UIKit)
ios/project.yml           XcodeGen project definition
```

The core algorithm is explained in `android/core/src/main/kotlin/com/phonekey/core/SyncPlanner.kt`.

## Build

### Android

Open the `android/` folder in Android Studio and press Run, or:

```
cd android
./gradlew :core:test            # Hangul conversion and sync unit tests (no device needed)
./gradlew :app:assembleDebug    # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:connectedDebugAndroidTest   # input capture tests (emulator or device)
```

Requires Android 9 (API 28) or later. The app has no internet permission.

### iPhone

Requires Xcode and XcodeGen.

```
brew install xcodegen
cd ios && xcodegen && open PhoneKey.xcodeproj
```

Set your Team under Signing & Capabilities in Xcode and run on an iPhone. Shared logic tests: `cd ios/PhoneKeyKit && swift test`.

iOS has no public API for acting as a HID device, so the app builds HID over GATT itself with CoreBluetooth and registers the service UUID in 128-bit form, which is an unofficial approach (details in `docs/feasibility.md`). Because it is Bluetooth LE HID, it connects to Android, Windows and Mac, but not to devices that do not support Bluetooth LE HID.

## Testing on real devices

1. Install the app on the sending phone → **Start keyboard mode** → allow the permissions.
2. **Allow discovery for 2 minutes** → on the receiving Galaxy, open Settings > Connections > Bluetooth, find this phone and pair.
3. On the receiving Galaxy, open a text field (for example in Samsung Notes).
4. In the sending app, press the **a** button → if `a` appears on the receiver, the first milestone works.
5. Set the receiver's input language to Korean, select the app's **한글** (Hangul) chip, then press the **한글** button → `한글` appears.
6. Tap the text field and type `안녕하세요` ("hello") on the sending phone's keyboard → it appears on the receiver as you type.
7. Check Backspace, mixed Korean and English (`Galaxy 갤럭시`) and Enter.

If the receiver's Korean/English state gets out of step with the app, use **Switch Korean/English on the receiver only**.
If another Bluetooth keyboard app (BLEK, Cordless, etc.) is running, registration is refused, so close it first.
