# AutoWidget Board (Android Auto)

A customizable **Android Auto parallel widget dashboard** built with Kotlin, Jetpack Compose, and `androidx.car.app`. It renders smooth, animated cards directly onto Android Auto's `NavigationTemplate` `Surface` — plus a **pixel-accurate live 16:9 preview** inside the phone companion app.

> **Distribution Note:** Because Android Auto enforces strict Play Store template restrictions, this app is designed for **personal / sideloaded use** (via Android Auto Developer Mode → *Unknown sources* or Desktop Head Unit).

## Features / Parallel Widgets

Choose from **5 layouts** (`Hero + 3`, `2×2 Grid`, `Wide + 2`, `50 / 50`, `Full Focus`) and assign **any** of these 6 widgets to any slot:

1. **Photo Frame (`PHOTO_SLIDESHOW`)** — Pick up to 20 gallery photos (stored locally via Android Photo Picker, no broad storage permission needed) with crossfade transitions, optional Ken Burns pan/zoom, and slide dots/counter.
2. **Weather & Clock (`WEATHER_CLOCK`)** — Free live weather via [Open-Meteo](https://open-meteo.com/) (zero API key!) with animated sun rays, drifting clouds, twinkling night stars, rain streaks, snow, and storm lightning flashes alongside a crisp clock & date.
3. **Now Playing Music (`MUSIC`)** — Syncs with **Spotify, YouTube Music, Apple Music**, or any active `MediaSession` via `NotificationListenerService`. Shows ambient tinted album art, animated equalizer bars, progress bar, and supports Play/Pause/Next from the Android Auto action strip or widget tap.
4. **Maps & Route (`MAP_NAV`)** — Google-Maps-styled live GPS mini-map rendered with lightweight CartoDB Voyager / Dark Matter / OSM tiles (auto Day/Night switching) plus:
   - **Live Google Maps Turn-by-Turn Banner** overlaid whenever Google Maps navigation is active (via `NotificationListenerService`).
   - **Share-from-Google-Maps Route Polyline:** Tap *Share → AutoWidget Board* on any Google Maps place/link (or paste a `maps.app.goo.gl` link / place name in the phone app) to draw the actual driving route polyline via **OSRM** + **Nominatim** (zero API key!).
   - *Note:* Android does not allow third-party apps to directly mirror Google Maps' live rendered video/route stream.
5. **Speed & Battery (`SPEED_BATTERY`)** — Animated GPS speedometer arc (`km/h` or `mph`), compass heading badge, phone battery level & charging indicator, and optional integrated **2.5D Car Spotlight**.
6. **My Car 2.5D (`CAR_SHOWROOM`)** — Ultra-lightweight pseudo-3D car showcase (**0 KB native 3D engine overhead**). Upload a transparent **PNG** of your car (or use the built-in stylized 3D-shaded silhouette) and get Android `Camera` perspective tilt, glowing showroom rings, breathing ground shadow, and headlight glow.

## Quick Setup

### 1. Build the APK
Open the project in Android Studio (Meerkat / Ladybug or newer) or run:
```bash
./gradlew assembleDebug
```
The APK will be generated at `app/build/outputs/apk/debug/app-debug.apk`.

### 2. Test Without a Car (Built-in Android Auto Simulator)
Don't have Android Auto connected right now?
- Tap **"Car Simulator"** at the top of the phone app (or on the live 16:9 preview card).
- Opens a **full-screen landscape Android Auto head-unit simulator** complete with Coolwalk rail dock, ActionStrip & MapActionStrip overlays, Day/Night toggle, **16:9 / 21:9 / Coolwalk Split** aspect modes, and a **Demo Drive Mode** toggle (simulated speed, sweeping heading, Google Maps turn-by-turn banner, music track, and weather cycle).

### 3. Enable Android Auto Unknown Sources
1. On your phone: **Settings → Connected devices → Connection preferences → Android Auto** (or search *Android Auto*).
2. Scroll down and tap **Version** 10 times to unlock Developer Mode.
3. Tap the **⋮ menu → Developer settings → Unknown sources** (enable).
4. Grant **Location** and **Notification Access** inside the *Setup* tab of AutoWidget Board.

### 3. Touch Interactions on Car Screen
- **Action Strip:** Cycle layout, Play/Pause, Next Track, Launch Google Maps.
- **Map Action Strip:** Next Photo, Map Zoom In/Out.
- **Tap Widgets Directly:**
  - *Photo Frame:* Next photo
  - *Now Playing:* Play / Pause
  - *Weather & Clock:* Refresh weather
  - *Maps & Route:* Launch Google Maps
  - *Speed & Battery / My Car 2.5D:* Toggle 2.5D tilt

## Tech Stack
- Kotlin 2.0 + Jetpack Compose (Material 3)
- `androidx.car.app:app:1.7.0` & `app-projected:1.7.0`
- Pure-Canvas shared `DashboardCanvasRenderer` (identical on Android Auto Surface & Phone preview)
- DataStore Preferences, Coroutines, Open-Meteo, CartoDB/OSM Slippy Tiles, Nominatim & OSRM
