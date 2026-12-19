# AETHER 15X Browser

Free Android multi-profile WebView browser prototype with 1–15 isolated tab processes.

## Updated stack
- AndroidX WebKit 1.18.0 stable.
- AndroidX Core compatibility helpers.
- Separate Android process and WebView data directory for each tab.
- Proxifly's public HTTP/HTTPS proxy lists as candidate sources.
- Candidate exit IP and country are checked through the candidate proxy before the WebView is unlocked.
- Periodic proxy route checks; on a detected failure or exit-IP change, the tab is locked and the page is blanked.
- GitHub Actions uses Android SDK setup action v4.0.4 and builds a debug APK.

## Important limitations
- Public proxies are untrusted and unstable. They are not guaranteed residential, private, or safe. Never use them for banking, passwords, email, or sensitive accounts.
- A proxy check and watchdog are best-effort safeguards, not a device-wide VPN kill switch or a guarantee of anonymity. Use a reputable VPN for device-wide protection.
- This project does not rotate device fingerprints or automate traffic/engagement on websites.
- Fifteen separate processes can consume substantial RAM. Test on the target Android phone and LDPlayer.
- A successful CI build does not replace real-device testing of proxy routing, leaks, disconnects, and tab switching.

## Build
Use JDK 17, Android SDK platform 35, build-tools 35.0.0, and run `gradle assembleDebug`.
