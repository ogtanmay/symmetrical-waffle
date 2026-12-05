# Neon District

An offline-first Android action-sandbox prototype built with Kotlin, Jetpack Compose, Room, and a locally packaged Three.js WebView scene.

## Build

Open the project in Android Studio or run `./gradlew :app:assembleDebug` with JDK 17 and Android SDK platform 35 installed.

## Included

- Four connected procedural districts, roads, palms, harbor containers, industrial props, ramps, traffic, pedestrians, police pursuit, and pooled shot/explosion effects.
- Free Roam, Story, Street Race, Rampage, and Gang Brawl selections with shared driving/shooting mechanics.
- Compose title screen/HUD, touch controls, quality presets, and Room persistence for cash, chapter progress, stars, garage/arsenal purchases, settings, and best score.
- Offline Three.js assets, a low-quality preset (1× pixel ratio, no shadows, short fog distance, reduced traffic), and WebView renderer-process recovery.

City assets and characters are procedural low-poly fallbacks; this prototype does not yet include external GLB assets, a full five-mission narrative, or the complete weapon/vehicle-specific content of a production game.
