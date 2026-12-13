# Kadrokur: Halı Saha Kadrosu

Android app (Kotlin, Jetpack Compose, Firebase) for amateur football: create a match, share its code on WhatsApp, collect answers – also from the web without the app – build balanced teams and keep statistics. Turkish and English.

- `app/` Android app, `docs/` GitHub Pages site (web answers, privacy, deletion), `firestore.rules` security rules
- `tools/strings.py` generates both language files from `tools/strings.tsv`, `tools/art.py` draws the icon and store pictures
- Unit tests: `gradlew testDebugUnitTest` (from a folder with a non-ASCII letter in its path add `-PoutDir=C:/some/ascii/path`)
