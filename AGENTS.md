# AGENTS.md

This file provides guidance to AI coding agents (e.g. Claude Code) when working with code in this repository.

## Project

Sdigga is an Android sticker maker: it cuts the subject out of a photo, adds an outline, filters and text, stores the stickers in packs and shares them as 512×512 transparent PNGs. It is written in Kotlin with Jetpack Compose (single module `:app`, minSdk 29, compileSdk 36). Licensed GPL-3.0-or-later.

Naming history: the app was renamed (Schdigga → Sdigga), and internal identifiers still use an older working name (`SnippApp`, `SnippTheme`, `Snipp` palette, `Theme.Snipp`). The package and applicationId `com.kaiec.stickerapp` is fixed because it is the published Play Store ID, so never change it. Everything stays on the device; the only network use is Google Play services downloading the ML model.

## Build & run

Gradle 8.13 / AGP 8.11 needs JDK 17 or 21. The default `java` and Android Studio's bundled JBR (Java 25) don't work:

```sh
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew :app:installDebug       # build + install on connected device/emulator
./gradlew :app:assembleRelease    # minified release APK
./gradlew :app:bundleRelease      # AAB for Play upload
./gradlew :app:lint
```

There are no unit or instrumented tests. To verify a change, install it on the emulator and look at it. The magic cut-out needs Google Play services, so use an emulator image "with Google Play". Without Play services the model can't be downloaded: `Segmenter` shows a "Downloading…" status, retries for about 30 s and then fails.

Release signing: if `STICKER_UPLOAD_*` properties are set in `~/.gradle/gradle.properties`, release builds use the Play upload key; otherwise they fall back to the debug key. Bump `versionCode` for every Play upload. `dist/` is gitignored.

Third-party licenses: the `oss-licenses` Gradle plugin (root `build.gradle.kts` buildscript) collects library licenses at build time, and debug builds only get a placeholder. Fonts are credited by hand in `ui/AboutSheet.kt` (`FontCredit` list, texts in `res/raw`), so update that list when you add a font.

## Languages

The app is available in English (default, `res/values/strings.xml`) and German (`res/values-de/strings.xml`). It follows the phone's language; from Android 13 on, users can also choose it per app in the system settings (`res/xml/locales.xml`). There is no language switch in the app itself.

- Never hard-code UI text in Kotlin. Use `stringResource` in composables and `context.getString` elsewhere. Enums, `EditorViewModel` and `Segmenter` pass `@StringRes` IDs, which the UI resolves. Use `<plurals>` for counts.
- Every new string goes into all languages; lint reports missing ones (`MissingTranslation`).
- To add a language, create `values-xx/strings.xml` and add an entry to `res/xml/locales.xml`. The `captions` array (quick texts for stickers) is meant to be written freshly per language, not translated word for word.
- The "sdigga" wordmark, messenger names, font credits and license names are not translated.

## Architecture

**Navigation:** `MainActivity` sets up a `NavHost` with two routes, `home` and `editor?uri=…`. An `ACTION_SEND` image intent (sharing to Sdigga from the gallery) opens the editor directly. `com.kaiec.stickerapp.action.PICK_STICKER` (used by Klappe) starts the app for a result: tapping or saving a sticker returns its content URI and finishes. After saving, the editor pops back and either shows a toast-style message or tells `HomeScreen` to open the new sticker's share sheet (`openStickerId`).

**Editor = immutable document + ViewModel history.**
- `editor/Model.kt` defines `EditorDoc`, an immutable data class holding everything about one sticker: cut mode, mask, filter, outline, shadow, subject transform and text/emoji `TextLayer`s. Positions are in **sticker units** on a 512×512 canvas (`STICKER_SIZE`).
- `EditorViewModel` holds `EditorUi` (doc + tool/brush/selection state) in a `StateFlow`. Every user change goes through `commit { doc -> doc' }`, which pushes the previous doc onto an undo stack (capped at 40). Continuous gestures and sliders push history only once per gesture.
- Masks are `ALPHA_8` bitmaps at **source-photo resolution** and are treated as immutable snapshots. Because bitmap identity is not a reliable change signal, `maskRev` is bumped whenever the mask is replaced. While the user is brushing, the old `maskRev` is kept so the expensive re-render only runs when the stroke ends. If a second finger lands mid-stroke, the stroke is undone (`strokeCancel`) and the touch is treated as a zoom.

**Two-stage rendering:**
1. `ImageOps.renderSubject(source, mask, SubjectKey)` is expensive. It cuts the subject out, scales it, applies the filter and adds the outline (an exact Euclidean distance field, Felzenszwalb) and the shadow. It runs only when `SubjectKey` changes (`maskRev`, filter, outline, colour, width, shadow), not when the subject is moved or text is edited. The output is rendered at 1.6 px per sticker unit with padding for the outline to grow into, so zooming stays sharp.
2. `SceneRenderer.draw` is cheap. It places the rendered subject via `subjectMatrix` and draws the text layers. **The same code renders the live preview and the exported 512×512 PNG** (`SceneRenderer.export`), so keep the two paths identical. Hit-testing for gestures (`hit`, `hitSubject`) also lives here.

`ImageOps` gotcha: to paint a source through an `ALPHA_8` mask, use `maskedPaint` (draw the mask with a bitmap shader). `PorterDuff DST_IN` with an `ALPHA_8` bitmap does **not** clear pixels outside the mask.

**Cut-out:** `editor/Segmenter.kt` wraps ML Kit Subject Segmentation from Play services (the model is requested at install time via manifest `com.google.mlkit.vision.DEPENDENCIES`). It turns the foreground confidence buffer into an `ALPHA_8` mask (`ImageOps.maskFromConfidence`, with a smoothstep to sharpen edges), and `maskCoverage` detects "no subject found". The shape cut modes (circle, heart, star, …) are generated in `ImageOps.shapeMask`.

**Turned and large screens:** the app turns with the device, phones included. `EditorScreen` puts canvas and tools side by side where the window is wider than high. `barsPadding` / `topBarPadding` (`ui/Widgets.kt`) clear system bars and camera hole. `lowWindow` marks phones held sideways, where dialogs need a compact form. The activity isn't recreated when turned.

**Changing scale, opacity or rotation:** use `zoom`, `fade` and `spin` from `ui/Widgets.kt`, not `Modifier.scale/alpha/rotate`. Those have no layer at their neutral value, so a button can vanish when an animation arrives there.

**Storage:** `data/StickerRepository` is a process-wide `object`, initialised in `SnippApp.onCreate`. Stickers are stored as `<id>.png` in `filesDir/stickers/`, with one JSON index `filesDir/library.json` (`Library`: stickers, packs, favourites, recently used), exposed to the UI as a `StateFlow`. All mutations go through `mutate { }` (mutex + `Dispatchers.IO`), which rewrites the index. Deleting a pack keeps its stickers as unsorted unless `withStickers` is set.

**Sharing** (`util/Sharing.kt`): stickers are shared via `FileProvider` (authority `${applicationId}.files`, paths in `res/xml/file_paths.xml`). One-tap buttons appear for installed messengers listed in `Sharing.kt`. Those packages must also be declared in the manifest's `<queries>` block, or package visibility hides them. Other features: save to gallery (`Pictures/Sdigga`), and pack export as WebP files in `Download/Sdigga/<pack>/`, compressed to ≤100 KB each so desktop sticker-pack upload tools accept them.

## Store assets

`store/` holds the Play listing (`listing.md`, en-US + de-DE), icon and feature graphics (sources in `store/src/`) and screenshots: `screens/raw` are the source photos, `screens/shots` the raw emulator captures (German ones in `shots/de`), and `screens/en|de` the framed results. `store/frame.sh <shot.png> "Caption" [out]` frames a capture into a 1080×1920 store image. It needs headless Google Chrome and ImageMagick.
