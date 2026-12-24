# Sdigga – sticker maker for Android

Turn any photo into a die-cut sticker, keep your stickers organised in packs, and send them to Signal (or any app) in two taps.

## Features

- **Magic cut-out** – on-device subject detection (ML Kit Subject Segmentation, delivered via Google Play services).
- **Shapes** – circle, rounded square, heart, star, or the whole photo.
- **Touch-up brush** – erase / restore with pinch-zoom for precise edges; undo/redo for everything.
- **Outlines** – Classic (white die-cut), Double, Neon glow; solid colours or gradients (rainbow, holo, sunset, …), adjustable thickness, drop shadow.
- **Filters** – Vivid, Pop, Warm, Cool, Fade, B&W, Noir, Retro, Cyber/Sunset/Candy duotones, Comic, Pixel, Glitch, Invert.
- **Text & emoji** – 9 fonts, fill + outline colours (incl. gradients), quick captions; drag / pinch / rotate every layer.
- **Library** – packs, favourites, recently sent, multi-select (send / move / fav / delete).
- **Sharing** – one-tap buttons for installed messengers (Signal, WhatsApp, Telegram, Instagram) plus the system share sheet; stickers are 512×512 transparent PNGs.
- **Export for Signal Desktop** – a pack's stickers as ≤100 KB WebP files in `Download/Sdigga/<pack>/`, ready for *File → Create/Upload Sticker Pack*.
- **Share → Sdigga** from the gallery opens a photo directly in the editor.
- **Languages** – English and German; follows the phone's language or the per-app language setting (Android 13+).

## Build

Requires the Android SDK (API 36) and JDK 17+.

```sh
./gradlew :app:installDebug      # build + install on a connected device/emulator
```

The cut-out model is downloaded by Google Play services, so the device needs Play services (any normal phone, or an emulator image "with Google Play").

## Code map

| Path | What |
|---|---|
| `editor/ImageOps.kt` | decoding, masks, outline (exact distance field), filters |
| `editor/SceneRenderer.kt` | draws the sticker – same code for preview and export |
| `editor/Segmenter.kt` | ML Kit subject segmentation wrapper |
| `editor/EditorViewModel.kt` | editor state, undo/redo, gestures, brush |
| `editor/EditorScreen.kt`, `SaveSheet.kt` | editor UI |
| `ui/HomeScreen.kt` | library, packs, share sheet |
| `data/StickerRepository.kt` | stickers as PNGs + JSON index in app storage |
| `util/Sharing.kt` | share intents, gallery save, Signal Desktop export |
| `ui/AboutSheet.kt` | about sheet, open-source licenses |

Fonts in `res/font` are from Google Fonts (SIL Open Font License / Apache 2.0); their license texts live in `res/raw`.

## Third-party licenses

The ⓘ button on the home screen opens *About → Open-source licenses*. Fonts are listed by hand in `ui/AboutSheet.kt`; all libraries (including the third-party notices shipped with ML Kit / Google Play services) are collected at build time by Google's `oss-licenses` Gradle plugin. Debug builds only contain a placeholder entry – check the list in a release build.

## License

Copyright © 2026 Kai Eckert

Sdigga is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. See [LICENSE](LICENSE) for the full text.
