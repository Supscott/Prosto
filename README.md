<div align="center">

**English** · [Русский](README.ru.md) · [Español](README.es.md) · [Deutsch](README.de.md) · [Français](README.fr.md) · [Português (Brasil)](README.pt-BR.md) · [Türkçe](README.tr.md)

<picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/hero.png"><img src="assets/readme/light/hero.png" alt="Prosto, a browser for Android: your tabs always in sight. One-handed, fast, private." width="100%"></picture>

# Prosto

**A free, open-source Android browser that keeps your tabs in sight, with a Material 3 interface.**

<p align="center">
  <a href="https://github.com/Supscott/Prosto/releases/latest/download/prosto.apk"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/download-apk.svg"><img src="assets/readme/light/download-apk.svg" alt="Download prosto.apk" width="31%"></picture></a>
  <a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Supscott/Prosto"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/obtainium.svg"><img src="assets/readme/light/obtainium.svg" alt="Get it on Obtainium" width="31%"></picture></a>
  <a href="https://prostobrowser.com/testers"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/google-play.svg"><img src="assets/readme/light/google-play.svg" alt="Join the closed test on Google Play" width="31%"></picture></a>
  <br>
  <a href="https://prostobrowser.com"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/website.svg"><img src="assets/readme/light/website.svg" alt="Website: prostobrowser.com" width="31%"></picture></a>
  <a href="https://ko-fi.com/jestk"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/ko-fi.svg"><img src="assets/readme/light/ko-fi.svg" alt="Support on Ko-fi" width="31%"></picture></a>
  <a href="https://github.com/Supscott/Prosto/issues"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/report-issue.svg"><img src="assets/readme/light/report-issue.svg" alt="Report an issue" width="31%"></picture></a>
</p>

[![Release](https://img.shields.io/github/v/release/Supscott/Prosto?style=flat-square&color=0B57D0&label=Release)](https://github.com/Supscott/Prosto/releases)
[![License: GPL v3](https://img.shields.io/badge/License-GPL_v3-3B82F6.svg?style=flat-square)](https://www.gnu.org/licenses/gpl-3.0)
[![Android Min SDK](<https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-34D399.svg?style=flat-square>)](https://developer.android.com/about/versions/oreo)
[![Material 3](https://img.shields.io/badge/Material-3-0B57D0.svg?style=flat-square&logo=materialdesign&logoColor=white)](https://m3.material.io)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202025.12-4285F4.svg?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![PRs Welcome](https://img.shields.io/badge/PRs-welcome-brightgreen.svg?style=flat-square)](CONTRIBUTING.md)

[Screenshots](#screenshots) · [Features](#features) · [Install](#install) · [Privacy](#privacy) · [Known limitations](#known-limitations) · [Build](#build-from-source) · [Contributing](#contributing)

<sub>If Prosto is useful to you, a ⭐ helps others find it.</sub>

</div>

**Prosto is for people who keep many tabs open.** The dock at the bottom of the screen shows them all, so you switch with one tap or swipe, with one hand. Ads and trackers are blocked by a real engine with standard filter lists, and the app sends no telemetry. It has no AI features.

❄️ **The New Year theme is on through 10 January.** Snow falls on the home page and behind the dock, a garland hangs under the active tab, and your other tabs become ornaments. Tap the snowflake on the home page to turn it off or back on.

---

## Quick facts

|                         |                                                                               |
| :---------------------- | :---------------------------------------------------------------------------- |
| **Platform**            | Android 8.0+ (API 26), phones                                                 |
| **Engine**              | Android System WebView                                                        |
| **Interface**           | Jetpack Compose, Material 3, light and dark themes, colour per workspace or from the wallpaper |
| **Ad & tracker blocking** | [adblock-rust](https://github.com/brave/adblock-rust) with EasyList, EasyPrivacy, uBlock Origin and AdGuard lists, plus filters for 30 languages |
| **Telemetry**           | None                                                                          |
| **AI**                  | None                                                                          |
| **Languages**           | English, Russian, Spanish, German, French, Portuguese (Brazil), Turkish       |
| **Price and license**   | Free, GPL-3.0                                                                 |

---

## Screenshots

<table>
  <tr>
    <td align="center" width="33%">
      <img src="assets/home-light.png" alt="Home page in the light theme: protection statistics, favorites and the tab dock" width="240" /><br/><sub>Light theme</sub>
    </td>
    <td align="center" width="33%">
      <img src="assets/home-dark.png" alt="Home page in the dark theme: protection statistics, favorites and the tab dock" width="240" /><br/><sub>Dark theme</sub>
    </td>
    <td align="center" width="33%">
      <img src="assets/settings-dark.png" alt="Settings: quick-toggle tiles and the category list" width="240" /><br/><sub>Settings</sub>
    </td>
  </tr>
</table>

---

## Features

<table>
  <tr>
    <td valign="top" width="33%">
      <h4>Your tabs are always on the dock</h4>
      Tap a tab to switch, swipe the dock up for the menu. Drag to reorder with spring physics, or drag a tab up off the dock to close it, with Undo. The dock hides while you scroll down and returns on a slight upward flick.
    </td>
    <td valign="top" width="33%">
      <h4>Workspaces keep your contexts apart</h4>
      Each workspace has its own tabs, favorites and history, with isolated cookies and logins. Pick a color per workspace, or take the colors of your wallpaper (Material You, Android 12+), and the whole interface is tinted to match. Pull the dock up and let go to choose one from a carousel, like Android Recents.
    </td>
    <td valign="top" width="33%">
      <h4>Folders open in place</h4>
      Group tabs into folders in the dock and in the tab grid. In the grid a folder opens right there, not in a modal dialog. When three or more tabs are open on the same site, Prosto offers to group them.
    </td>
  </tr>
  <tr>
    <td align="center">
      <a href="assets/dock.gif"><img src="assets/dock.gif" alt="Switching, reordering and closing tabs in the dock" width="240" /></a>
    </td>
    <td align="center">
      <a href="assets/workspaces.gif"><img src="assets/workspaces.gif" alt="Pulling the dock up and letting go to pick a workspace from the carousel" width="240" /></a>
    </td>
    <td align="center">
      <a href="assets/folders.gif"><img src="assets/folders.gif" alt="Opening and closing a folder in the tab grid" width="240" /></a>
    </td>
  </tr>
</table>

### More

<p align="center">
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/dock-layouts.png"><img src="assets/readme/light/dock-layouts.png" alt="Your dock, where your thumb is: the four dock layouts, with the address in the tab, on top, the dock on top, and the address at the bottom" width="100%"></picture>
  <br><br>
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/mini-player.png"><img src="assets/readme/light/mini-player.png" alt="Mini-player in the tab menu: long-press a tab with sound to get play, pause and track buttons" width="100%"></picture>
  <br><br>
  <picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/user-scripts.png"><img src="assets/readme/light/user-scripts.png" alt="Your own scripts: add a user script in Settings, typed in or from a file, and choose where it runs" width="100%"></picture>
</p>

### And also

- **Home page:** a search field under your favorites and up to eight frequently visited sites. Give each workspace up to 10 wallpapers, which new tabs take in turn. A finished download and an app update appear there as cards. Once a day at most, a card can point out a feature you have not tried; turn these tips off on the card or in Settings.
- **Tab menu:** long-press a tab to close or reload it from the top row, copy or share its link, find text in the page, add it to favorites or to your home screen, freeze it in the background, change its site settings, put it in a folder, move it to another workspace or mute it. When a tab plays sound, a button appears next to “+” on the dock: it opens a mini-player with play, pause, track buttons and a seek bar.
- **Camera, microphone and location:** Prosto asks before a site can use them. Allow once, always or block, and revoke access in Settings.
- **History:** open it from the dock menu, by day or by site. Each workspace keeps its own.
- **Certificate errors:** a page with an invalid certificate is not opened. Prosto says why the certificate was refused and who issued it, offers a way back, and can reload on another network or point you to Android's Private DNS setting.
- **Crashes:** a page whose renderer crashes does not take the browser down. If it keeps crashing, a screen replaces the endless reload.
- **Passkeys:** sign in with passkeys through your phone's credential provider. Some managers ask you to trust the browser the first time (Bitwarden does). Google Password Manager does not accept Prosto yet.
- **Incognito tabs:** long-press "+" and pick an incognito tab. It runs in a separate profile, keeps its cookies and storage apart, saves no history, blocks screenshots and is wiped when you close it. A violet dock and a mask badge show you are in one.
- **Fresh start:** come back after 30 minutes away and a new tab is waiting, with a pill that takes you back to the last one.
- **Instant loading:** a warm engine and preconnect start pages right away. Tab history is restored, a back/forward cache makes Back instant, and the previous frame stays on screen until the new page paints, so there is no blank flash.
- **Search:** fling across search engines in the omnibox, or switch as you type with a prefix (`g <query>`, `d <query>`, `k <query>`). Autocomplete comes from your history, with a shortcut to a tab that already has the page open. If you turn them on, your search engine adds its own suggestions. You can add providers with your own URL templates.
- **Ad and tracker blocking:** requests are filtered by [adblock-rust](https://github.com/brave/adblock-rust), the engine behind Brave, compiled into the app. It uses EasyList, EasyPrivacy, uBlock Origin filters, AdGuard mobile and tracking lists, updated in the background. Filters for sites in 30 other languages, such as RU AdList and EasyList Germany, are downloaded for the language of your phone or picked in Settings. You can add a filter list of your own by its address.
- **Cosmetic filtering and scriptlets:** ad containers are hidden without layout shifts, and uBlock Origin scriptlets run on the sites that need them.
- **Popups, cookie banners, allowlist:** popups and popunders are blocked, with a one-tap "Allow for this site". Cookie banners are dismissed by rejecting tracking cookies (you can turn this off). Each workspace has a per-site allowlist, and the Home screen shows live statistics of blocked ads and trackers.
- **Sites still work:** sign-ins and Cloudflare security checks are never touched by blocking or injected scripts.
- **Video:** open a YouTube video in the Clean YouTube Player, without distractions or ads. Audio and video keep playing with the screen off; background playback can be turned off in Settings. Fullscreen video continues in picture-in-picture when you leave the app, and turns to landscape on its own.
- **Shortcuts and links from apps:** a home-screen shortcut, or a link from an app that asks for an in-app tab, opens without the dock.
- **Open in app:** links that have an app (Telegram, Instagram and others) offer to open it. You can turn the offer off per site.
- **Downloads:** a download started by a page waits for your confirmation. Pause, resume and cancel. Interrupted transfers resume via HTTP `Range`. Search and sort the list, and choose the folder new files go to. Prosto asks before downloading a file you already have, and a failed download says so in an in-app pill.
- **Dock layouts:** choose where the dock sits, at the bottom or the top of the screen, with the address bar in it or a strip of circles only. Switches in Settings turn the search button, the close button and the address on or off. You can also add a button for the tab overview, and turn on tab previews: page cards over the tabs while the dock menu is open.
- **Per-tab and per-workspace switches:** turn JavaScript and the desktop User-Agent on or off for one tab or for a whole workspace.
- **Material 3 design:** light, dark or system theme, and the interface takes the color of the current workspace. On Android 12 and newer that color can be your wallpaper's (Material You); a new install starts with it.
- **User scripts:** add your own scripts in Settings → Advanced, typed in or from a `.js` or `.txt` file. They need a recent Android System WebView. They do not run on sign-in sites or on pages that show a password or card field.
- **Site data and text size:** clear cookies, site data and cache for one workspace in Settings, and set the text size of pages with a slider.
- **Zoom and clearing on exit:** a switch allows pinch zoom on pages that forbid it. Two more delete cookies with other site data, or the history, once you have closed the app. All are off by default.
- **Export and import:** save workspaces, folders, tabs, favorites, history, settings and user scripts to one file in Settings → Advanced, and add them back after a reinstall or on another phone. No account, no server. The file is not encrypted and leaves out incognito tabs and sign-ins.
- **Settings and tour:** settings are grouped into categories with their own screens, plus quick-toggle tiles for the switches you use most. A Hints category has a switch for each hint and a master switch. A short stories-style tour shows the gestures; start it from the Home screen card or from Settings → About.

---

## Install

| Source         | Link                                                                                 | Notes                                                                                                                       |
| -------------- | ------------------------------------------------------------------------------------ | --------------------------------------------------------------------------------------------------------------------------- |
| GitHub release | [prosto.apk](https://github.com/Supscott/Prosto/releases/latest/download/prosto.apk) | Android 8.0+ (API 26+). All versions and checksums are on the [Releases page](https://github.com/Supscott/Prosto/releases). |
| Obtainium      | [Add to Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/Supscott/Prosto) | Installs Prosto and its updates from GitHub Releases.                                                                       |
| Google Play    | Closed test, [join below](#join-the-closed-test)                                     | Not public yet.                                                                                                             |
| Source         | [Build from source](#build-from-source)                                              | No Rust needed.                                                                                                             |

### Join the closed test

Prosto is in a closed test on Google Play, and Google requires 12 testers for 14 days before it can be public. Anyone with Android 8.0+ can join by themselves:

1. Join the [prostotesters group](https://groups.google.com/g/prostotesters).
2. Press **Become a tester** on the [opt-in page](https://play.google.com/apps/testing/com.jestk.browser).
3. Install Prosto from Google Play and stay in the test for 14 days.

Use the same Google account in all three steps: the one that is signed in to Play on your phone.

The same steps are on one page you can share: [prostobrowser.com/testers](https://prostobrowser.com/testers).

---

## Privacy

Prosto has no analytics and no telemetry, and no AI features: the pages you read are not sent to an AI service. Your tabs, history, favorites and settings stay on your phone. These are the network requests Prosto makes besides loading the pages you open:

| What         | Goes to                                                                                                                                                   | When                                                                                                                                                                                                                                                                                                                            |
| ------------ | --------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Filter lists | The list publishers: `easylist.to`, `ublockorigin.github.io`, `filters.adtidy.org` (AdGuard), `secure.fanboy.co.nz`, `easylist-downloads.adblockplus.org`; for some languages also `raw.githubusercontent.com`, `cdn.jsdelivr.net`, `ubo-et.lepik.io`, `www.void.gr`; and the address of any list you add | About once a day on an unmetered connection, on any connection for lists not checked for 4 days, or when you tap "Update filter lists now". The lists also ship inside the APK.                                                                                                                                                                                                     |
| Site icons   | The site itself (`/apple-touch-icon.png`, then `/favicon.ico`)                                                                                            | When a page gives no icon of its own, for example on a favorite you have not opened lately. The request carries no cookies. Google is not contacted: the default search engines use icons bundled in the app, and a site with no icon gets a letter tile. Local addresses (`localhost`, `192.168.x.x` and similar) are skipped. |
| Search suggestions | The selected search engine (`suggestqueries.google.com`, `duckduckgo.com`, `search.brave.com`, `kagisuggest.com`, `ac.ecosia.org`, `www.startpage.com`) | Only after you turn them on: what you type on the search page is sent as you type. Never from incognito tabs, never for addresses, without cookies. Search engines you added get nothing. |

Also good to know:

- Prosto asks for the list of installed apps, only to find an app that can open a link ("Open in app").
- Plain HTTP pages are allowed. Prosto warns you when a connection is not encrypted.
- Incognito tabs save no history and are wiped when you close them. The sites you visit still see your connection, as in any browser.

---

## Known limitations

- **The engine is Android WebView, not our own Chromium.** Page compatibility and speed follow the WebView version on your phone. Keep Android System WebView updated.
- **No extensions.** Ad blocking is built in, with the standard lists, and you can add your own user scripts. Add-ons are [planned](#planned).
- **No sync.** Tabs, favorites and settings live on one phone. Cross-device sync is [planned](#planned).
- **Android 8.0 (API 26) and newer only.** There is no iOS or desktop version.
- **Google Play is a closed test for now.** [Join it](#join-the-closed-test), or install the APK from GitHub. The app does not check for updates itself: use Obtainium, or download the new APK from GitHub Releases.
- **The APK supports three ABIs:** `arm64-v8a`, `armeabi-v7a` and `x86_64`. It does not support 32-bit `x86` devices and emulators.
- **Blocking is not perfect.** A filter can break a site or miss an ad. Use "Allow for this site" when a page does not work.
- **Prosto is at version 0.x.** Things still change between releases.

---

## Build from source

You need:

- **JDK:** JDK 23, the version the Gradle daemon is pinned to (the code targets Java 17)
- **Android SDK:** Compile SDK 36, Min SDK 26
- **Gradle:** the wrapper is included
- **Rust:** not needed. The native blocking library ships prebuilt for `arm64-v8a`, `armeabi-v7a` and `x86_64`; see [`native/adblock-jni/README.md`](native/adblock-jni/README.md) to rebuild it.

```bash
# Build debug APK
./gradlew assembleDebug

# Build optimized release APK (with R8 minification)
./gradlew assembleRelease

# Run unit and Robolectric tests
./gradlew :app:testDebugUnitTest

# Check architectural invariants (domain purity, script stealth, file size)
python3 tools/check_invariants.py
```

### Tech stack

Prosto follows Clean Architecture principles with Jetpack Compose.

| Layer            | Choice                                                                                                                                       |
| ---------------- | -------------------------------------------------------------------------------------------------------------------------------------------- |
| UI               | Jetpack Compose with Material 3 (BOM `2025.12.00`)                                                                                           |
| Engine           | Android WebView (AndroidX WebKit) with a warm WebView pool, separate profiles per workspace and for incognito, and nested scroll integration |
| Content blocking | [adblock-rust](https://crates.io/crates/adblock) `0.13.9` through a JNI bridge (`native/adblock-jni`)                                        |
| Database         | AndroidX Room 2.6                                                                                                                            |
| Networking       | OkHttp 4.12 and Coil 2.7                                                                                                                     |
| Concurrency      | Kotlin Coroutines and `StateFlow`                                                                                                            |
| Domain           | The `domain/` layer is pure Kotlin with zero Android framework dependencies                                                                  |

---

## Planned

- [ ] **Smart tab auto-grouping** _(partly done)_: Prosto already suggests a folder for tabs of one site; automatic grouping by topic is next.
- [ ] **Cross-device sync:** secure cloud synchronization for open tabs, favorites and settings.
- [ ] **Plugins and mods:** community add-ons on top of user scripts.

---

## Contributing

Bug reports, ideas and pull requests are welcome. No GitHub account? [Send a message from the website](https://prostobrowser.com/feedback). Check the existing [issues](https://github.com/Supscott/Prosto/issues) or open a new one. [CONTRIBUTING.md](CONTRIBUTING.md) covers the dev setup, tests, commit style and how to report a bug. To report a security problem, follow [SECURITY.md](SECURITY.md) instead of opening a public issue.

---

## License

Prosto Browser is licensed under the [GNU General Public License v3.0 (GPL-3.0)](LICENSE).

The native content-blocking library (`native/adblock-jni`) statically links [adblock-rust](https://crates.io/crates/adblock/0.13.9) (Brave Software), licensed under the [Mozilla Public License 2.0](LICENSES/MPL-2.0.txt). Its exact source is the crates.io release `adblock 0.13.9`. The bundled filter lists and their licences are listed in [`LICENSES/filter-lists.md`](LICENSES/filter-lists.md).
