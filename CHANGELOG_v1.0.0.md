# PulseDial v1.0.0 — Release Notes

## Rebrand & Release Versioning
- Renamed the entire application, package (`com.mgxarnab.pulsedial`), services, resources, preferences, backup format, and CI artifacts to **PulseDial**.
- Reset app version to **v1.0.0** (`versionCode 100`) and replaced `Private Build` with `Release Build`.

## Critical Bug Fixes & Settings Audit
- Fixed a compile-breaking stray call-recording share handler inside `SuiteSheetsHelper.showPrivateSpaceSheet()`.
- Wired the previously orphaned **Auto-record unknown callers** setting into `Settings -> Calls, Audio & Haptics` so every active toggle in `DialerSettings` is user-controllable.
- Removed dead legacy Focus Mode preference methods from `DialerSettings`.
- Fixed AMOLED Black + System appearance switching in `ThemeManager` so switching back to System appearance restores Dynamic theme cleanly.
- Fixed Settings summary rows not refreshing after changing Preferred Calling SIM or Contact Sort Order, and refreshed state on resume.
- Added an `AtomicLong` async generation guard in `ContactProfileActivity` and downsampled `avatar.png` decoding in `AboutSheetHelper`.
- Removed unused imports, unused strings, and unreachable helper methods across activities and sheets.

## UI, Number Limits & Credits Upgrades
- **Plain-Text In-Call Status:** Removed frosted `HD`, `REC`, `HOLD`, audio route, caller tag, mode banner, and call note pills during calls; replaced them with clean plain text.
- **Fake Call & Number Input Rules:** Removed all hardcoded sample phone numbers (`+91 98765 43210`), set the default fake call number to `0000000000`, and enforced a maximum of 10 subscriber digits (excluding optional leading `+` E.164 country codes) across fake calls, keypad input, clipboard paste, speed dial, reminders, and private contacts.
- **Open Source Credits:** Upgraded the About & Credits sheet with direct attribution and GitHub links to **Secure Dialer** (`https://github.com/Secure-Phone-apps/Secure-Dialer`) and **Fossify Phone** (`https://github.com/FossifyOrg/Phone`).
- **Debloated Copy & Developer-Only Comments:** Cleaned buzzword UI copy and removed non-developer comments app-wide.
