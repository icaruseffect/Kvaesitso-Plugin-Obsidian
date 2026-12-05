# Kvaesitso Plugin for Obsidian

A [Kvaesitso](https://github.com/MM2-0/Kvaesitso) file-search plugin that searches the notes
(`.md` files) of your [Obsidian](https://obsidian.md) vaults directly from the launcher's search.

## How it works

Obsidian vaults are regular folders full of Markdown files. Because Android's scoped storage
prevents apps from reading arbitrary folders, the plugin uses the Storage Access Framework
(SAF): you grant it access to your vault folder(s) once, and it keeps a persistent read
permission.

- **Search**: walks the granted vault folders (skipping hidden folders such as `.obsidian` and
  `.trash`) and matches the query against note titles and, for a bounded number of files, note
  content.
- **Open**: results are opened in Obsidian via `obsidian://open?vault=...&file=...` URIs.
- **Storage strategy**: `StoreReference` — results are restored on-device by ID without any
  network access.

## Setup

1. Install the plugin APK on your Android device and enable it in Kvaesitso
   (Settings → Plugins). Kvaesitso will ask for permission to use the plugin — grant it.
2. Open the plugin's settings screen (or tap the setup prompt) and tap **Add vault folder**.
   Select the root folder of an Obsidian vault. Repeat for additional vaults.
3. Type in the Kvaesitso search bar — matching notes appear as file results.

## Build

```bash
./gradlew :app:assembleRelease
```

Requires the Android SDK. The plugin depends on the Kvaesitso plugin SDK
(`de.mm20.launcher2:plugin-sdk`), published on Maven Central.

## Change the package name

The application ID / authority (`dev.kvaesitso.plugin.obsidian`) is a placeholder. Change
`applicationId` in `app/build.gradle.kts` and the `android:authorities` of the provider in
`app/src/main/AndroidManifest.xml` to your own unique package name before publishing. The
authority must never change afterwards.
