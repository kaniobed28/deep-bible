# Deep Bible

Bible reader for **Android and iOS** (plus desktop for testing), built with Kotlin Multiplatform + Compose Multiplatform. All UI and logic is shared in `shared/`.

## Features
- **KJV built in, works offline**, tagged word-by-word with Strong's numbers.
- **Tap any KJV word** to see the Greek or Hebrew original: lemma, transliteration, pronunciation, meaning, how the KJV translates it, origin, and every verse that uses the word.
- **Tap a verse number** (in any version) to list all the original-language words in that verse.
- **Install more versions**: 1,500+ free translations in many languages from bible.helloao.org (no API key). They are stored in `user.db` on the device and can be removed.
- Book and chapter picker, text size, dark mode, and it remembers where you were reading.

## Layout
| Path | What |
|---|---|
| `shared/` | All app code (Compose UI, SQLDelight DB, Ktor downloads) |
| `shared/src/commonMain/sqldelight/.../Bible.sq` | DB schema + queries |
| `shared/src/commonMain/composeResources/files/core.db` | Bundled KJV + lexicon (generated) |
| `tools/build_core_db.py` | Rebuilds `core.db` from eBible.org + OpenScriptures |
| `androidApp/` | Android launcher |
| `iosApp/` | Xcode project (needs a Mac) |
| `desktopApp/` | Desktop runner for quick testing |

## Build
- **Android:** `./gradlew :androidApp:assembleDebug` → `androidApp/build/outputs/apk/debug/`
- **Desktop:** `./gradlew :desktopApp:run`
- **iOS (Mac only):** open `iosApp/iosApp.xcodeproj` in Xcode and run. Xcode calls Gradle to build the `shared` framework.
- **Tests and screenshots:** `./gradlew :shared:desktopTest` (PNGs go to `shared/build/screens/`)

## Rebuild the bundled database
`python tools/build_core_db.py`, then bump `CORE_VERSION` in `BibleRepository.kt` so installed apps refresh their copy.

## Data and licenses
- KJV with Strong's: eBible.org `eng-kjv2006`, public domain.
- Strong's Greek and Hebrew dictionaries: OpenScriptures, **CC-BY-SA**. Credit them in the app's About screen.
- Downloadable versions: bible.helloao.org. Each version has its own license, shown in the list. Some are non-commercial only.
