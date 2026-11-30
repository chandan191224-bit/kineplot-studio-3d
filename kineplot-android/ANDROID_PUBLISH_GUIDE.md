# KinePlot Android App — Packaging & Publishing Guide

KinePlot (`studios/kineplot-android/`) is an offline-ready, mobile-native web application designed to run either as an installable Android PWA or compiled into a native `.apk` / `.aab` via **Capacitor** or **Android WebView**.

## Included App Shell & Offline Assets
- `index.html` — KinePlot Outer Hub (Projects, 12 Animated Templates, Shared IndexedDB Vault, Exports Preview/Share)
- `studio.html` — Internal 2D & 3D Board Studio (built from `build_mobile_studio.mjs` with touch gestures, pinch/pan/twist, contextual thumb bar, on-stage Z/Spin dial, NLE touch timeline, and WebCodecs MP4/WebM export)
- `vendor/mp4-muxer.js` — Offline H.264 MP4 muxer (works with zero internet access)
- `manifest.json` & `sw.js` — Full offline PWA support + app launcher shortcuts
- `icon-192.png`, `icon-512.png`, `icon-maskable-512.png`, `icon.svg` — Launcher & Android adaptive maskable icons
- `capacitor.config.json` — Pre-configured for `com.kineplot.studio`

---

## Option 1: Instant Install on Your Android Phone (PWA over Wi-Fi)
1. Connect your PC and Android phone to the same Wi-Fi network.
2. Double-click **`Open On Phone.cmd`**.
3. Open the printed `Phone: http://<ip>:7490/?app=1` URL in Chrome on Android.
4. Tap Chrome's **⋮ Menu → Install app** (or **Add to Home screen**). KinePlot launches full-screen with its own icon and works offline via `sw.js`.

---

## Option 2: Build a Native Android `.apk` / Play Store `.aab` with Capacitor
1. Ensure **Node.js** and **Android Studio** (with Android SDK) are installed.
2. Inside `studios/kineplot-android/`, install Capacitor core & Android platform:
   ```bash
   npm install @capacitor/core @capacitor/cli @capacitor/android
   npx cap add android
   npx cap sync android
   npx cap open android
   ```
3. Before syncing after any studio update, run:
   ```bash
   npm run build:studio
   npx cap sync android
   ```
4. In Android Studio:
   - Use **Build → Build Bundle(s) / APK(s) → Build APK(s)** to test on a phone, or **Generate Signed Bundle / APK** for Google Play Store release.

---

## Option 3: Custom Android Studio WebView Wrapper Requirements
If embedding `studios/kineplot-android/` inside your own Kotlin/Java `WebView` (`https://appassets.androidplatform.net/assets/...` via `WebViewAssetLoader`):
- `webSettings.javaScriptEnabled = true`
- `webSettings.domStorageEnabled = true` (required for `localStorage` and `IndexedDB`)
- `webSettings.databaseEnabled = true`
- `webSettings.allowFileAccess = true`
- `webSettings.mediaPlaybackRequiresUserGesture = false` (required for voiceover & video clip playback)
- Override `WebChromeClient.onShowFileChooser(...)` so photo, video, audio voiceover, and `.json` file pickers open Android's native media selector.
- Override `WebView.setDownloadListener(...)` / Blob download handler so `.mp4`, `.webm`, `.png`, and `.json` downloads save to Android `Downloads/`.
- Forward Android's Back button (`OnBackPressedCallback`) into the page via `history.back()` or `window.dispatchEvent(new PopStateEvent('popstate'))` so KinePlot closes open drawers, sheets, and tools cleanly before exiting.
