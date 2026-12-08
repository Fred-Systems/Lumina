# Lumina Launcher

> The launcher that does it all. Beautiful by default, powerful when you want it,
> and usable on everything from large phones to the 2.8″ Duoqin F21 Pro.

Lumina is a complete Android launcher written in Kotlin with Jetpack Compose. It ships with its
own full settings app, a locked/hidden apps area with password or biometrics, a large widget library,
AI chat with assistant actions, deep customization, usage statistics, and GitHub release updates.

## Build & install

1. Open the project folder in **Android Studio (Ladybug or newer)**.
   It will generate the Gradle wrapper if it is missing.
2. Let Gradle sync, then choose **Run → app** on a device or emulator.
3. To make Lumina your default launcher, press Home and select **Lumina** as the default.

Requirements: JDK 17+, Android SDK 35, Kotlin 2.0. `minSdk = 23`.

```bash
# once the wrapper is generated
./gradlew assembleDebug
```

## First-run setup (welcome tour)

The guided tour appears on first launch and explains:

- swipe up for search with recents, suggestions, contacts, messages and files;
- long-press any app to rename it, change its icon, pick a category, add it to home/dock, hide it;
- setting a **locked apps password** (or choosing **No password**);
- why your phone's built-in Settings app **cannot** hide apps from Lumina, and why you should hide
  that app in Lumina and use **Lumina Settings** for phone settings instead;
- adding widgets and an AI key.

## Feature map

### Home & drawer
- Multiple home pages with optional looping; configurable apps per row and rows per page.
- App drawer with **All apps**, **Categories**, **Custom grid** and **Favorites** layouts.
- Sorting: alphabetical, most used (auto-updating), recently used, newest installed, custom, by category.
- Presets (Default, Minimal, Power user), custom category names and emoji icons.
- Configurable dock: apps per row, multiple pages, looping, glass styling.
- Smooth animations, configurable scroll feel, haptics.

### Hidden / locked apps
- Long-press → **Hide app**. Hidden apps are excluded from drawer, home, search, suggestions,
  recents, widget pickers and shortcut creation.
- Password setup with **set + confirm** validation, or explicitly continue with no password.
- Optional fingerprint/face unlock, auto-lock timeout, lock-on-exit.
- Important note shown in-app: the stock phone Settings app will not hide apps from Lumina.

### Widgets
Analog clock, digital clock, weather (open-meteo, no key), Jewish zmanim (NOAA sun calculations:
sunrise, sunset, candle lighting, shacharit, mincha, havdalah), notifications (notification listener),
status bar, battery, calendar, notes, to-do, music, steps, AI assistant, search, shortcuts,
countdown, daily quote, network, world clock, and more.

### Search & T9
Swipe up for search across apps, contacts, message threads, files and the web, with recents and
suggestions. On T9 / QWERTY phones, typing digits searches names by keypad mapping and automatically
opens the dialer.

### AI
Provider presets: Gemini, ChatGPT (OpenAI), NVIDIA, Claude, OpenRouter, DeepSeek, Mistral, Groq,
Ollama (local, no key) and custom OpenAI-compatible endpoints. Temporary chats, saved chats,
saved memory, system prompt and temperature. Assistant actions from natural language:
“open WhatsApp”, “call Mom”, “search weather”.

### Icons, wallpapers & themes
- 16 icon shapes (circle, squircle, teardrop, hexagon, star, 3D, glass, neon, …) with separate
  shapes for home, drawer and dock.
- Per-app icon replacement from the gallery or from a free, no-signup image generator
  (pollinations.ai) by describing the icon.
- Separate wallpapers for home, drawer and lock screen; built-in weather-aware gallery;
  static, daily, weather-matched, slideshow and time-of-day modes.
- 11 themes including auto-by-time and auto-by-weather.

### Shortcuts & gestures
Single/double/triple click, long press, swipes, two-finger tap, shake and hardware key combinations
(accessibility service). Locked apps are excluded from shortcuts unless enabled per app.

### Settings, stats & updates
A full settings app with Home, Drawer, Dock, Appearance, Icons, Widgets, Privacy, AI, Search,
Shortcuts, Usage, Updates, Permissions and About sections. Usage tracking keeps on-device stats:
daily trends, per-app time, category breakdown and a focus score. Update checks use the GitHub
releases API; with consent, the APK is downloaded straight to the device and installed.

## Privacy

Settings, password hashes, chats and usage statistics are stored locally (DataStore + Room).
Contacts, SMS and files are only read when you enable each search source. AI requests go to the
provider you choose. Weather and generated icons use free public services without accounts.

## Repository notes

This folder is ready to be pushed to GitHub as `lumina-launcher/Lumina` (the default repo used by
the in-app updater). Change it in **Settings → Updates** if you fork it. Release APKs attached to
GitHub releases are picked up automatically by the updater.

MIT license.
