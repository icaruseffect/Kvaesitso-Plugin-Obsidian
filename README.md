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

Requires the Android SDK and a JDK supported by Gradle 9.6 (17+; very new JDKs like 27 work).
The plugin depends on the Kvaesitso plugin SDK (`de.mm20.launcher2:plugin-sdk`), published on
Maven Central.

### Troubleshooting: `sdkmanager` crashes with `NoClassDefFoundError: javax/xml/bind/...`

The cmdline-tools `sdkmanager` needs JAXB, which was removed from the JDK in Java 11, so it
crashes on modern JDKs. You don't need it: accept the licenses manually and let AGP download
missing SDK components during the build:

```bash
mkdir -p "$ANDROID_HOME/licenses"
printf '24333f8a63b6825ea9c5514f83c2829b004d1fee\nd56f5187479451eabf01fb78af6dfcb131a6481e\n8933bad161af4178b1185d1a37fbf41ea5269c55\n' \
  > "$ANDROID_HOME/licenses/android-sdk-license"
echo -n "84831b9409646a918e30573bab4c9c91346d8abd" \
  > "$ANDROID_HOME/licenses/android-sdk-preview-license"
```

## Change the package name

The application ID / authority (`dev.kvaesitso.plugin.obsidian`) is a placeholder. Change
`applicationId` in `app/build.gradle.kts` and the `android:authorities` of the provider in
`app/src/main/AndroidManifest.xml` to your own unique package name before publishing. The
authority must never change afterwards.
