<div align="center">

<h1>PulseDial</h1>

<p>
  <strong>Offline-first Android dialer built in pure Java and XML with Material 3 Expressive UI.</strong>
</p>

<p>
  <a href="https://github.com/MGXARNAB/PulseDial/releases/latest">
    <img src="https://img.shields.io/github/v/release/MGXARNAB/PulseDial?style=for-the-badge&color=6D28D9&label=Release" alt="Release" />
  </a>
  <a href="https://github.com/MGXARNAB/PulseDial/blob/main/LICENSE">
    <img src="https://img.shields.io/github/license/MGXARNAB/PulseDial?style=for-the-badge&color=3B82F6&label=License" alt="License" />
  </a>
  <img src="https://img.shields.io/badge/Android-6.0%2B%20(API%2023--35)-34D399?style=for-the-badge&logo=android&logoColor=042D20" alt="Android 6.0+" />
  <img src="https://img.shields.io/badge/Java%2011-XML-F59E0B?style=for-the-badge&logo=openjdk&logoColor=111111" alt="Java 11 and XML" />
  <img src="https://img.shields.io/badge/Network-100%25%20Offline-10B981?style=for-the-badge&logo=adguard&logoColor=white" alt="100% Offline" />
</p>

<p>
  <a href="https://github.com/MGXARNAB/PulseDial/releases/latest">Download</a>
  &nbsp;&middot;&nbsp;
  <a href="#features">Features</a>
  &nbsp;&middot;&nbsp;
  <a href="#installation">Installation</a>
  &nbsp;&middot;&nbsp;
  <a href="#build-from-source">Build</a>
  &nbsp;&middot;&nbsp;
  <a href="#open-source-credits">Credits</a>
</p>

</div>

---

PulseDial is a privacy-focused replacement for the default Android phone app. It requests zero `INTERNET` permissions, runs completely on-device using native Android Telecom APIs, and combines standard calling features with full-screen calling cards, automated Focus Modes, call recording, and call screening.

---

## Features

### Dialer, Recents & Contacts
- **Keypad & T9 Search:** Dial numbers with live contact matching by name, initials, or digits. Enforces a 10-digit subscriber cap while allowing `+` international country codes and `*`/`#` USSD codes.
- **Speed Dial:** Long-press keypad digits `2`–`9` to dial assigned contacts immediately.
- **Clipboard & Direct WhatsApp:** Detects copied phone numbers for one-tap pasting and lets you open a WhatsApp chat directly from an unsaved number on the keypad.
- **Recents & Filtering:** Merges consecutive same-day calls per contact and filters history by `All`, `Missed`, `Incoming`, `Outgoing`, `Unknown`, and `Tagged`.
- **Swipe Gestures:** Swipe right on any recent call or contact to call immediately, or swipe left to message on WhatsApp.
- **Contact Profiles:** Dedicated full-screen contact page showing call history, total talk time, caller tags, call notes, favourites toggle, speed dial assignment, and quick Call/WhatsApp/SMS actions.
- **Per-Contact Dual-SIM Memory:** Automatically remembers which SIM card you last picked for each contact, or follows a global default SIM preference.

### Calling Cards & In-Call Screen
- **Photo & Video Calling Cards:** Set a default card or customize per contact using the built-in pinch-to-zoom photo cropper or muted looping video trimmer (audio tracks are stripped losslessly on import).
- **Battery-Safe Video Handoff:** Video cards play only while ringing and smoothly crossfade into a blurred frame once a call is answered or dialed.
- **Card Customization:** Choose from 3 text layouts (`Top Poster`, `Center Glass`, `Editorial`), 4 fonts, 6 color filters, 4 name animations, contrast dimming, per-contact accent colors, custom ringtones, custom vibration patterns, and per-contact auto-speaker on answer.
- **Incoming & Active Call Controls:** Answer or decline via a directional frosted-glass swipe bar or single-tap buttons, with quick-reply SMS decline and 4 selectable answer animations. Active calls display clean plain-text status metadata (`HD · Recording · On hold · Speaker`) alongside mute, DTMF keypad, audio route switching (Earpiece, Speaker, Headset, Bluetooth), hold, add/swap/merge conference calls, and double-tap dim mode.
- **Call Sensors & Alerts:** Optional flip face-down to silence, auto-speaker when moved away from your ear, 5-minute haptic pulse, camera flashlight blink on ring, spoken caller name announcer, connect/disconnect vibration, and a post-call quick action sheet.

### Calling Tools
- **Focus Modes:** Includes `Study`, `Work`, and `Sleep` plus unlimited custom modes. Automatically answers incoming calls after a configurable ring delay, speaks a custom Text-to-Speech script or recorded human voice clip over the speakerphone audio bridge, optionally sends a follow-up SMS, and disconnects cleanly. Favourites can be allowed to ring through.
- **Fake Call:** Triggers a realistic incoming call over any app or the lockscreen via a dedicated `phoneCall` ForegroundService. Supports custom caller name, number (defaults to `0000000000`), ring delay, call duration, and TTS or recorded/picked audio playback. Automatically aborts if a real call arrives.
- **Call Recording:** Multi-source audio recorder (`VOICE_CALL`, `VOICE_RECOGNITION`, `MIC`, `VOICE_COMMUNICATION`) with an in-app player, delete option, safe `FileProvider` sharing, and optional auto-recording for unknown callers.
- **Blocked & Rules:** Rejects calls before ringing via `CallScreeningService` using exact numbers, prefix rules (such as `140*`), unknown/private ID blocking, or non-contact blocking. Includes a built-in rule tester and offline number classification (`Telemarketer`, `Service Call`, `Toll-Free`, `Shortcode`, `International`).
- **Private Space:** Biometric or fallback PIN-locked space to hide sensitive contacts and private notes from the main phonebook and T9 search.
- **Call Notes, Tags & Quick Replies:** Save per-number notes that appear live during calls, label callers with preset or custom tags, and edit decline-with-SMS templates.
- **Reminders & Call Insights:** Schedule timed callback notifications with a one-tap `Call now` action, and view local call statistics (total calls, talk time, longest call, incoming/outgoing/missed split, and top contacts).
- **Backup & Export:** Export and restore settings, speed dials, quick replies, block rules, focus modes, caller tags, call notes, and SIM preferences as a single JSON file, or export call logs as JSON/CSV.

### Appearance & Customization
- **Themes:** Material 3 Expressive Dynamic Colors (Monet) plus 5 built-in palettes (`Mint`, `Rose`, `Indigo`, `Amber`, and pure `#000000` `AMOLED Black`) with `System`, `Light`, and `Dark` modes.
- **Dialpad & App Icons:** Switch between 4 dialpad key shapes and 5 adaptive launcher icons without restarting the app.

---

## Installation

1. Download **`PulseDial-v1.0.0.apk`** from [**Releases**](https://github.com/MGXARNAB/PulseDial/releases/latest).
2. Install the APK on any device running Android 6.0 (API 23) or higher.
3. Open PulseDial and tap **Set** to assign it as your default Phone app.

> **Android 13–16 Note:** If Android blocks setting a sideloaded dialer as default, open **App Info &rarr; `⋮` menu &rarr; Allow restricted settings**, then return to PulseDial and tap **Set**.

---

## Build from Source

Requires JDK 17 and Android SDK 35.

```bash
git clone [https://github.com/MGXARNAB/PulseDial.git](https://github.com/MGXARNAB/PulseDial.git)
cd PulseDial
./gradlew assembleDebug
```

To build a release APK:

```bash
./gradlew assembleRelease
```

Optional: place an `avatar.png` file in `app/src/main/assets/avatar.png` before building to show a custom avatar in the Credits sheet.

---

## Open Source Credits

Some base architecture and features were forked from:

- [**Secure Dialer**](https://github.com/Secure-Phone-apps/Secure-Dialer) — Lockscreen call presentation policy, haptics, and sensor foundations (`GPL-3.0`)
- [**Fossify Phone**](https://github.com/FossifyOrg/Phone) — Core dialer and phonebook foundations (`GPL-3.0`)

---

<div align="center">

Developed by **Arnab** (`@mgxarnab`)

<p>
  <a href="https://github.com/MGXARNAB">
    <img src="https://img.shields.io/badge/GitHub-MGXARNAB-181717?style=for-the-badge&logo=github&logoColor=white" alt="GitHub" />
  </a>
  <a href="https://instagram.com/aosp_arnab">
    <img src="https://img.shields.io/badge/Instagram-@aosp__arnab-E4405F?style=for-the-badge&logo=instagram&logoColor=white" alt="Instagram" />
  </a>
</p>

<sub>Licensed under <a href="https://github.com/MGXARNAB/PulseDial/blob/main/LICENSE">GNU GPL-3.0</a></sub>

</div>
