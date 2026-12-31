<div align="center">

<br />

<h1>PulseDial</h1>

<p>
  <strong>An offline-first Material 3 Expressive Android dialer built in pure Java &amp; XML.</strong><br />
  <sub>Full-screen calling cards, swipe-dock call controls, Focus Modes, Fake Calls, and zero bloat.</sub>
</p>

<br />

<p>
  <a href="https://github.com/MGXARNAB/PulseDial/releases/latest">
    <img src="https://img.shields.io/github/v/release/MGXARNAB/PulseDial?style=for-the-badge&color=6D28D9&label=Release" alt="Latest Release" />
  </a>
  <a href="https://github.com/MGXARNAB/PulseDial/releases">
    <img src="https://img.shields.io/github/downloads/MGXARNAB/PulseDial/total?style=for-the-badge&color=EC4899&label=Downloads" alt="Downloads" />
  </a>
  <a href="https://github.com/MGXARNAB/PulseDial/blob/main/LICENSE">
    <img src="https://img.shields.io/github/license/MGXARNAB/PulseDial?style=for-the-badge&color=3B82F6&label=License" alt="GPL-3.0 License" />
  </a>
</p>

<p>
  <img src="https://img.shields.io/badge/Android-6.0%2B%20(API%2023--35)-34D399?style=for-the-badge&logo=android&logoColor=042D20" alt="Android 6.0+" />
  <img src="https://img.shields.io/badge/Java-11%20%2B%20XML-F59E0B?style=for-the-badge&logo=openjdk&logoColor=111111" alt="Java 11 + XML" />
  <img src="https://img.shields.io/badge/Material%203-Expressive-C9B2FF?style=for-the-badge&logo=materialdesign&logoColor=280066" alt="Material 3 Expressive" />
  <img src="https://img.shields.io/badge/Network-100%25%20Offline-10B981?style=for-the-badge&logo=adguard&logoColor=white" alt="100% Offline" />
</p>

<br />

<p>
  <a href="https://github.com/MGXARNAB/PulseDial/releases/latest"><strong>Download APK</strong></a>
  &nbsp;&middot;&nbsp;
  <a href="#features"><strong>Features</strong></a>
  &nbsp;&middot;&nbsp;
  <a href="#installation"><strong>Installation</strong></a>
  &nbsp;&middot;&nbsp;
  <a href="#build-from-source"><strong>Build</strong></a>
  &nbsp;&middot;&nbsp;
  <a href="#open-source-credits"><strong>Credits</strong></a>
</p>

</div>

<br />

---

## Why PulseDial?

PulseDial replaces bloated stock phone apps with a fast, private, and expressive dialer that stays **100% offline**—it does not even request the `INTERNET` permission. Every feature runs locally on-device with native Android Telecom APIs, spring-physics motion, and Monet theming.

---

## Features

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>Material 3 Expressive UI</h3>
      <ul>
        <li><strong>Dynamic Monet + 5 Palettes:</strong> Dynamic wallpaper colors, Mint, Rose, Indigo, Amber, and pure <code>#000000</code> AMOLED Black.</li>
        <li><strong>Custom Keypad &amp; Icons:</strong> 4 dialpad key styles (Rounded Pills, Circles, Minimal, Squircle) and 5 switchable launcher icons.</li>
        <li><strong>Tactile Feedback:</strong> Velocity-preserving spring animations and cooldown-throttled haptics.</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>Full-Screen Calling Cards</h3>
      <ul>
        <li><strong>Photo &amp; Looping Video Cards:</strong> Built-in pinch-to-zoom cropper and lossless audio-stripped video trimmer.</li>
        <li><strong>Seamless Call Handoff:</strong> Ringing video cards automatically capture and crossfade into a blurred backdrop on answer to save battery.</li>
        <li><strong>Per-Contact Styling:</strong> Custom layout, typography, color filter, name animation, vibration pattern, ringtone, and auto-speaker override.</li>
      </ul>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>Clean In-Call Controls</h3>
      <ul>
        <li><strong>Swipe Dock or Single-Tap:</strong> Directional soft-glass incoming swipe bar with optional single-tap mode.</li>
        <li><strong>Uncluttered Status Line:</strong> Plain-text live metadata (<code>HD · Recording · Speaker</code>) without visual pill clutter.</li>
        <li><strong>Smart Gestures:</strong> Flip face-down to silence, auto-speaker away from ear, 5-minute call pulse, flashlight ring blink, and caller name announcer.</li>
      </ul>
    </td>
    <td width="50%" valign="top">
      <h3>Calling Tools &amp; Privacy</h3>
      <ul>
        <li><strong>Focus Modes:</strong> Study, Work, Sleep, and custom modes with auto-answer TTS or recorded human voice replies and optional follow-up SMS.</li>
        <li><strong>Fake Call Engine:</strong> System-wide <code>phoneCall</code> ForegroundService with custom delay, duration, voice script/audio, and automatic real-call priority.</li>
        <li><strong>Call Recording &amp; Private Space:</strong> Multi-source recorder with in-app playback and <code>FileProvider</code> sharing, plus a biometric/PIN-locked hidden contact vault.</li>
      </ul>
    </td>
  </tr>
</table>

<details>
<summary><strong>More Built-In Utilities</strong></summary>
<br />

- **Call Screening & Rule Tester:** Block exact numbers, prefixes, unknown/private IDs, or non-contacts via `CallScreeningService`, plus an instant rule tester and offline number classification.
- **Per-Contact Dual-SIM Memory:** Automatically remembers which SIM you use for each contact.
- **Fast Navigation:** T9 keypad search, Speed Dial (<kbd>2</kbd>–<kbd>9</kbd>), Swipe-Right to Call / Swipe-Left for WhatsApp, clipboard phone number paste, inline call notes, caller tags, callback reminders, and call insights.
- **Portable Backup & Export:** One-tap JSON backup/restore for rules, notes, tags, focus modes, speed dials, and settings, plus CSV/JSON call log export.

</details>

---

## Tech Stack

| Layer | Details |
| :--- | :--- |
| **Language** | Java 11 & XML (Zero Kotlin/Compose overhead) |
| **SDK Targets** | `minSdk 23` (Android 6.0) &rarr; `compileSdk 35` / `targetSdk 35` (Android 15/16) |
| **UI & Motion** | Material Components `1.14.0`, AndroidX `DynamicAnimation` |
| **Media & Security** | Media3 `ExoPlayer 1.6.1`, AndroidX `Biometric 1.1.0`, `FileProvider` |
| **Telephony** | Native `InCallService`, `CallScreeningService`, `TelecomManager` |

---

## Installation

1. Download **`PulseDial-v1.0.0.apk`** from the [**Latest Release**](https://github.com/MGXARNAB/PulseDial/releases/latest) page.
2. Install the APK on your Android device.
3. Open **PulseDial** and tap **Set** to make it your default Phone app.

> **Android 13–16 Note (Restricted Settings):**  
> If Android restricts setting a sideloaded dialer as default, go to **App Info &rarr; `⋮` (top-right menu) &rarr; Allow restricted settings**, then return to PulseDial and set it as default.

---

## Build from Source

```bash
git clone [https://github.com/MGXARNAB/PulseDial.git](https://github.com/MGXARNAB/PulseDial.git)
cd PulseDial
./gradlew assembleDebug
```

For a release build:
```bash
./gradlew assembleRelease
```

> **Optional Custom Avatar:** Place an `avatar.png` inside `app/src/main/assets/avatar.png` before building to bundle a custom developer avatar in the Credits sheet.

---

## Open Source Credits

Some base architecture and features in PulseDial were forked from these open-source projects:

| Project | Contribution | License |
| :--- | :--- | :---: |
| [**Secure Dialer**](https://github.com/Secure-Phone-apps/Secure-Dialer) | Lockscreen call presentation policy, haptics & sensor foundations | `GPL-3.0` |
| [**Fossify Phone**](https://github.com/FossifyOrg/Phone) | Core dialer & phonebook foundations | `GPL-3.0` |

---

<div align="center">

### Developer

**Arnab** (`@mgxarnab`)

<p>
  <a href="https://github.com/MGXARNAB">
    <img src="https://img.shields.io/badge/GitHub-MGXARNAB-181717?style=for-the-badge&logo=github&logoColor=white" alt="GitHub" />
  </a>
  <a href="https://instagram.com/aosp_arnab">
    <img src="https://img.shields.io/badge/Instagram-@aosp__arnab-E4405F?style=for-the-badge&logo=instagram&logoColor=white" alt="Instagram" />
  </a>
</p>

<sub>Licensed under the <a href="https://github.com/MGXARNAB/PulseDial/blob/main/LICENSE">GNU General Public License v3.0</a></sub>

</div>
