# AETHER 15X Browser

Experimental Android browser prototype with up to 15 tab activities, each declared in a separate Android process. AndroidX WebKit's ProxyController is process-wide, so separate processes are used to isolate each tab's proxy configuration.

## Build

Open in Android Studio with JDK 17 and Android SDK 35, or run `gradle assembleDebug`. GitHub Actions builds a debug APK on every push to `main`; download it from Actions → workflow run → Artifacts.

## Important limitations

- Proxy endpoints come from a public community list and can be offline, slow, reused, or malicious.
- Country screening checks the proxy endpoint's IP geolocation via ip-api.com; it does not independently prove the final exit IP seen by every destination website.
- Free geolocation service has rate limits and is subject to its own terms.
- Public proxies may monitor or alter traffic. Never use them for banking, passwords, email, or sensitive accounts.
- Proxy override depends on WebViewFeature.PROXY_OVERRIDE being supported by the installed Android System WebView.
- This is an experimental source scaffold and has not yet been verified on a physical Android device. A successful build alone does not prove proxy routing or isolation works correctly.
