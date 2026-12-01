# Leonida Guide for Android

An unofficial, offline fan guide and map for Grand Theft Auto VI. The app shows the web guide in a
WebView and serves every file from inside the APK, so it works without internet.

## Install
Download `LeonidaGuide.apk` from this repository's **Releases** page, open it on an Android phone
(Android 7 or later) and allow installing unknown apps when asked.

## Build
The app source does not include the guide pages or map. `build.sh` takes them from a guide folder that
contains `index.html`, `atlas.html`, `assets/` and `map/`, such as a clone of the `leonida-guide` site.

On Ubuntu 24.04 or Windows Subsystem for Linux:

```bash
sudo apt install default-jdk-headless aapt android-sdk-platform-23 apksigner zipalign dalvik-exchange zip python3 python3-pil
bash build.sh /path/to/leonida-guide
```

The app is written to `out/LeonidaGuide.apk`.

### Signing key
Android installs an update only if it is signed with the same key as the installed app. Put your own
`leonida.keystore` and `password.txt` in `signing/` before building. If that folder is empty, the build
creates a new key. **Never commit the signing folder.**

## Credits
- Map tiles and landmarks: [gtadb.org](https://map.gtadb.org) and contributors,
  [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Tiles are re-compressed for the app.
- Location data: [GTAVIMap](https://jeanropke.github.io/GTAVIMap/) by jeanropke.
- Advanced map: [Isolative Map](https://github.com/BOUADEIKHEIREDDINE/isolative-map), MIT licence.
- Map library: [Leaflet](https://leafletjs.com), BSD 2-Clause.
- Fonts: SIL Open Font License; licence files are included with the fonts.

This is a non-commercial fan project, not affiliated with or endorsed by Rockstar Games or
Take-Two Interactive. Game names and the game world belong to their owners.
