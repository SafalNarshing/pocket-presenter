<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="assets/logo-light.svg">
  <img src="assets/logo.svg" alt="Pocket Presenter logo" width="120" height="120">
</picture>

# Pocket Presenter

**Your Android phone becomes a Bluetooth presentation remote, with an air-mouse laser pointer.**

![Android 9+](https://img.shields.io/badge/Android-9%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![Bluetooth HID](https://img.shields.io/badge/Bluetooth-HID-0082FC?logo=bluetooth&logoColor=white)
![Laser overlay](https://img.shields.io/badge/Laser-Hyprland%20%2F%20Wayland-58E1FF)
[![Release](https://img.shields.io/github/v/release/SafalNarshing/pocket-presenter?label=Download%20APK)](https://github.com/SafalNarshing/pocket-presenter/releases/latest)

<br>

<img src="assets/screenshots/remote-dark.png" alt="Remote, dark theme" width="200">&nbsp;
<img src="assets/screenshots/remote-light.png" alt="Remote, light theme" width="200">&nbsp;
<img src="assets/screenshots/laser.png" alt="Holding the laser" width="200">&nbsp;
<img src="assets/screenshots/settings.png" alt="Settings sheet" width="200">

<sub>Remote (dark) · Remote (light) · Laser held · Settings</sub>

</div>

---

Pocket Presenter turns your phone into a **Bluetooth keyboard and mouse** using Android's
`BluetoothHidDevice` API. The laptop sees an ordinary input device, so you **pair once and you're done:
no software, no Wi-Fi, no drivers**. It works with PowerPoint, Google Slides, Canva, LibreOffice
Impress, PDF viewers, and anything else that turns pages with the arrow keys, on Windows, macOS
and Linux.

## ✨ Features

| | |
|---|---|
| ▶️ **Next / Back** | A large NEXT button and a BACK button send <kbd>→</kbd> and <kbd>←</kbd> |
| 🔊 **Volume keys** | Volume Down = next, Volume Up = back (you can swap them), so you can present without looking at the phone |
| 🔴 **Laser (hold)** | The gyroscope turns into an air mouse. On a Hyprland laptop running the [overlay](#-laser-pointer-for-the-laptop), it draws a red dot instead of moving the cursor |
| 🎬 **Start / Black** | <kbd>F5</kbd> starts the slideshow; <kbd>B</kbd> blacks the screen (PowerPoint and LibreOffice) |
| ⏱️ **Talk timer** | Vibrates 2 minutes before your time is up and again at the end |
| 🔢 **Slide counter** | Keeps track of which slide you're on |
| 📳 **Haptics** | A tick for every action you send, and a distinct buzz when one fails |
| 🔁 **Auto-reconnect** | Reconnects to the last laptop and backs off when a host is slow to respond |
| 🌗 **Themes** | Minimal dark and light UI that follows the system theme. The screen stays on while the app is open |

## 📦 Project structure

```
pocket-presenter/
├── app/                                   # Android app (Kotlin + Jetpack Compose)
│   ├── build.gradle.kts                   # minSdk 28 (Android 9), targetSdk 35
│   └── src/main/
│       ├── AndroidManifest.xml            # Bluetooth, vibration, foreground-service permissions
│       ├── java/com/presenterremote/app/
│       │   ├── MainActivity.kt            # Entry point, permissions, volume-key handling
│       │   ├── RemoteUi.kt                # Compose UI: remote, status pill, timer, settings
│       │   ├── Remote.kt                  # Actions (next/back/laser/…), settings, haptics
│       │   ├── HidController.kt           # Bluetooth HID keyboard + mouse, connect/reconnect
│       │   ├── Laser.kt                   # Gyroscope → relative mouse movement (air mouse)
│       │   └── RemoteService.kt           # Foreground service that keeps the link alive
│       └── res/                           # Launcher icon, light/dark themes
├── laptop/                                # Optional laser overlay for a Linux/Hyprland laptop
│   ├── pocket-laser.py                    # GTK4 layer-shell red-dot overlay
│   ├── 70-pocket-presenter.rules          # udev rule: lets you read the phone's BT mouse
│   └── hyprland-laser.lua                 # Hyprland key binds for Scroll Lock show/hide
├── assets/                                # Logo (SVG / PNG, dark and light) + screenshots/
├── install.sh                             # Build + install the APK to a USB-connected phone
├── keystore.properties                    # (gitignored) release signing config
├── PLAN.md                                # Design notes and behaviour spec
└── build.gradle.kts, settings.gradle.kts, gradlew …
```

## 📱 Install the app

### Requirements

- An Android **9 (Pie) or newer** phone with Bluetooth. The laser also needs a **gyroscope**.
- To build: **JDK 17+** (21 works), the **Android SDK** (platform 35 and build-tools), and `adb`.

> [!NOTE]
> Some phone makers strip the Bluetooth HID Device profile from their builds. If the app never
> shows up as a keyboard on the laptop, your phone probably doesn't support it.

### Quickest: download the release

Download **`pocket-presenter-1.0.apk`** from the
[latest release](https://github.com/SafalNarshing/pocket-presenter/releases/latest) on your phone,
open it, and allow **Install unknown apps** when Android asks. To build it yourself, use one of the
options below.

### Option A: one command (USB)

1. On the phone, enable **Developer options → USB debugging** and plug it in.
2. Run:

   ```bash
   ./install.sh
   ```

   The script builds the debug APK, installs it with `adb`, and launches it.
   It expects the JDK at `~/Android/jdk` and the SDK at `~/Android/Sdk`. Edit the two `export`
   lines at the top if yours are somewhere else.

### Option B: build and install manually

```bash
export JAVA_HOME=/path/to/jdk ANDROID_HOME=/path/to/Android/Sdk
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Option C: sideload the APK

Copy the APK (the release `pocket-presenter-1.0.apk`, or `app-debug.apk`) to the phone, open it,
and allow **Install unknown apps** for your file manager when Android asks.

> [!IMPORTANT]
> The debug and release builds are signed with different keys. If you switch from one to the other,
> uninstall the old app first.

## 🚀 Release build (APK + AAB)

Release builds are signed with the key described in `keystore.properties`, which git ignores:

```properties
storeFile=/absolute/path/to/pocket-presenter-release.jks
storePassword=…
keyAlias=pocket-presenter
keyPassword=…
```

If you don't have a key yet, create one (and **back it up**: Android only installs updates signed
with the same key):

```bash
keytool -genkeypair -keystore pocket-presenter-release.jks -storetype PKCS12 \
  -alias pocket-presenter -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Pocket Presenter"
```

Then build:

```bash
./gradlew assembleRelease bundleRelease
```

| Output | Path | Use it for |
|---|---|---|
| **APK** | `app/build/outputs/apk/release/app-release.apk` | Installing directly on a phone, or a GitHub Release |
| **AAB** | `app/build/outputs/bundle/release/app-release.aab` | Uploading to Google Play |

If `keystore.properties` is missing, `assembleRelease` produces an unsigned APK, which Android won't
install. Bump `versionCode` and `versionName` in `app/build.gradle.kts` for each release.

## 🔗 Pair with a laptop

1. Open **Pocket Presenter** and grant the Bluetooth (and notification) permissions.
2. Tap ⚙️ → **Make phone visible**.
3. On the laptop, open **Bluetooth settings** and pair with your phone. It shows up as a keyboard/mouse.
4. The status pill turns **connected · _laptop name_**. Open your deck and press **Start**.

The phone reconnects to the last laptop it used. To use a new one, repeat steps 2–3.

## 🔴 Laser pointer for the laptop

When you hold **LASER**, the phone does two things:

1. It holds down <kbd>Scroll Lock</kbd>.
2. It sends gyroscope movement as mouse movement.

What you see depends on the laptop:

| Laptop | Result |
|---|---|
| **Any OS, no extra setup** | The phone moves the normal mouse cursor. This works everywhere, and many presentation apps can show the cursor as a laser pointer (for example, <kbd>Ctrl</kbd>+<kbd>L</kbd> in PowerPoint). |
| **Linux + Hyprland, with `pocket-laser.py`** | A glowing **red dot** appears in the centre of the presentation screen and follows the phone. It is independent of your real cursor, click-through, and hidden when you let go. Your touchpad keeps working normally. |

### Set up the overlay (Arch Linux / Hyprland)

**1. Install the dependencies**

```bash
sudo pacman -S python-gobject python-cairo gtk4 gtk4-layer-shell
```

**2. Let your user read the phone's Bluetooth mouse**

The kernel names the device after the phone's Bluetooth name plus ` Mouse`. Find it while the phone
is connected:

```bash
grep -h '^N: Name=' /proc/bus/input/devices | grep -i mouse
```

Edit `ATTRS{name}` in `laptop/70-pocket-presenter.rules` to match (the default is
`Redmi Note 9 Pro Max Mouse`), then install the rule:

```bash
sudo cp laptop/70-pocket-presenter.rules /etc/udev/rules.d/
sudo udevadm control --reload
sudo udevadm trigger --subsystem-match=input
```

**3. Add the Hyprland binds and autostart**

Copy the contents of `laptop/hyprland-laser.lua` into `~/.config/hypr/hyprland.lua`. The binds
show the dot when Scroll Lock (keycode 78) is pressed and hide it on release. Then start the overlay
with Hyprland:

```lua
hl.on("hyprland.start", function()
  hl.exec_cmd("$HOME/Projects/pocket-presenter/laptop/pocket-laser.py")
end)
```

**4. Run it now** (no need to log out):

```bash
# Use your phone's Bluetooth name, without the " Mouse" suffix
POCKET_PHONE="Pixel 8" ./laptop/pocket-laser.py
# or
./laptop/pocket-laser.py "Pixel 8"
```

You should see `pocket-laser: holding … Mouse`. Hold **LASER** on the phone and a red dot appears.

<details>
<summary><b>How the overlay works</b></summary>

- It finds `/dev/input/event*` whose name starts with the phone's name and ends in `Mouse`, then
  takes an exclusive **`EVIOCGRAB`** on it. The gyro movement never reaches the system cursor.
- It writes its PID to `$XDG_RUNTIME_DIR/pocket-laser.pid`. The Hyprland binds send **`SIGUSR1`**
  (show) and **`SIGUSR2`** (hide).
- The dot is a GTK4 **layer-shell overlay** on the focused monitor. Its input region is empty, so
  clicks pass through to the app underneath.
- When the phone disconnects, the overlay releases the device and checks for it again every 2 seconds.
- When the overlay isn't running, the phone acts as an ordinary mouse.

</details>

### Troubleshooting

| Symptom | Fix |
|---|---|
| `cannot grab … Permission denied` | The udev rule isn't installed or the name doesn't match. Check step 2, then reconnect the phone. |
| The cursor moves but no dot appears | The overlay isn't running, or the Scroll Lock binds are missing. |
| The dot is on the wrong screen | Focus the presentation monitor first. The dot opens on the focused monitor. |
| The laser is too fast or too slow | Change **Laser speed** in the app's settings. |

## ⚙️ Settings

Open them with ⚙️ in the corner of the remote:

- **Laser speed**
- **Swap volume buttons** (by default, Volume Down = next)
- **Talk length** (vibrates 2 minutes before the end and again at the end)
- **Theme**: system, dark or light
- **Paired laptops / Make phone visible**

> [!TIP]
> Tap the timer to start or pause it. Long-press it to reset both the timer and the slide count.

## 🛠️ How it works

```
┌──────────── Phone ────────────┐   Bluetooth HID   ┌──────────── Laptop ────────────┐
│ Compose UI ─► Remote          │  keyboard report  │ → ← F5 B   → slides app        │
│ Gyroscope  ─► Laser ─► HidCtl ├──────────────────►│ mouse report → cursor          │
│ Volume keys ─┘                │   mouse report    │   or pocket-laser.py → red dot │
└───────────────────────────────┘                   └────────────────────────────────┘
```

The app registers one HID device with two report IDs: **keyboard** (1) and **mouse** (2).
Buttons send short key taps. The laser holds Scroll Lock and streams relative mouse movement made
from the gyroscope's yaw and pitch. About 35° of rotation crosses a 1080p screen at laser speed 1×.

---

<div align="center">
<sub>Made with Kotlin, Jetpack Compose, and a gyroscope.</sub>
</div>
