# Presenter Remote — build plan (agreed 2026-12-07)

Android app that turns the phone into a Bluetooth presentation remote.
Phone acts as a Bluetooth HID keyboard + mouse (BluetoothHidDevice API,
Android 9+), so the laptop needs no software: pair once, works with
PowerPoint, Canva, LibreOffice, PDFs, any OS, over HDMI/projector.

## Status
BUILT 2026-12-07: app-debug.apk compiles. Not yet tested on a phone.

## Stack
- Kotlin, single-activity app, Jetpack Compose UI
- Toolchain (in ~/Android): JDK 21, Android SDK cmdline-tools,
  platform + build-tools, Gradle wrapper, adb
- Install to phone via USB (adb) once

## Behaviour
- Connect: register HID device (keyboard + mouse descriptor), discoverable
  as "Presenter Remote"; auto-reconnect to last host
- NEXT = Right arrow, BACK = Left arrow
- LASER (hold) = gyroscope tilt -> relative mouse movement; double-tap recentres
  - option: send Ctrl+L on press (PowerPoint laser dot)
- F5 = start slideshow, Black = B key (PowerPoint/LibreOffice only; Canva ignores)
- Volume Down = next, Volume Up = back (swappable)
- Haptic tick on each action, keep screen on, talk timer with vibration alert,
  tap-count slide counter

## UI
Modern minimalist remote, dark AND light (white) theme, follows system.
Big NEXT button (~60% of screen), BACK + LASER(hold) row, small bottom row
F5 / Black / settings. Status pill (connected · host name), timer, slide count.

## Settings
Laser sensitivity, swap volume keys, timer alert time, laser Ctrl+L toggle,
theme (system/dark/light).
