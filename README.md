# MinimalShell

[![Latest Release](https://img.shields.io/github/v/release/Dolananda/minimal-shell-launcher?style=flat-square&label=Download%20APK)](https://github.com/Dolananda/minimal-shell-launcher/releases/latest)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg?style=flat-square)](LICENSE)
[![Zero Internet Permission](https://img.shields.io/badge/Network-100%25%20Offline-2ea44f?style=flat-square)](#privacy--sideloading-trust)
[![Pure Kotlin](https://img.shields.io/badge/Built%20With-Pure%20Kotlin-7F52FF?style=flat-square)](#features)

A lightweight, distraction-free Android launcher built in **pure Kotlin with zero third-party dependencies**. Designed to look cohesive right out of the box with curated retro & industrial themes, bundled open-source vector icons, studio fonts, a universal command bar, a smart To-Do → Timeline Calendar, and built-in screen-time insights.

**[Download Latest APK (v1.6.4)](https://github.com/Dolananda/minimal-shell-launcher/releases/latest)**

---

## Screenshots

| Phosphor CRT | Nothing Dot | Month Timeline | Visual Insights |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/phosphor-crt-home.png" width="200" alt="Phosphor CRT Home" /> | <img src="docs/screenshots/nothing-dot-home.png" width="200" alt="Nothing Dot Home" /> | <img src="docs/screenshots/timeline-calendar.png" width="200" alt="Timeline Calendar" /> | <img src="docs/screenshots/insights.png" width="200" alt="Screen Time Insights" /> |

---

## Privacy & Sideloading Trust

- **Zero `INTERNET` Permission:** MinimalShell does not request internet access in `AndroidManifest.xml` — it is technically incapable of sending telemetry, analytics, or personal data off your device.
- **Transparent GitHub Actions Builds:** Every release `.apk` under [Releases](https://github.com/Dolananda/minimal-shell-launcher/releases) is compiled and signed automatically in CI directly from this public repository's source code.
- **No Ads, No Accounts, No Subscriptions:** Everything runs 100% locally and offline.

---

## Features

### Minimal Home Screen
- **Clean Header & Immersive Mode:** Current time (12h/24h, tap for alarms), date (tap for Timeline Calendar), battery percentage, and notification alert badge—with an optional **Hide top status bar** toggle in Settings.
- **Upcoming Event Banner:** Highlights your next scheduled event on Home with a live countdown (`NOW` / `in 9m`) and one-tap completion.
- **Adaptive Scrollable To-Do & Notes Cards:** Distinct **TO-DO** and **NOTES** cards with sticky theme-matched headers, independent smooth scrolling, and shrink-until-equal space budgeting so pinned apps always stay visible. Long entries neatly truncate to 2 lines with themed inline expand/collapse buttons, multi-line editing via long-press, inline scheduled time badges, and one-tap **Clear done**.
- **Drag-to-Rearrange Icon Grid:** Clean 3- or 4-column Home icon grid. Long-press any app for themed bottom sheets to **Rearrange Apps** (live drag-and-drop across rows), **Change Icon**, rename, unpin, hide, open App Info, or **Uninstall** directly.
- **Quick Action Chips:** One-tap shortcuts for All Apps, Timeline, Notification Hub, To-Do, Note, Focus timer, Torch, and Calculator.

### Smart To-Do → Timeline Calendar
- **Natural Time Parsing:** Type `- Meet Mr.Wick at 2pm`, `- Submit the audit report by 9pm`, `- Gym tomorrow 7am`, `- Standup in 30m`, or `- Doctor on Fri 4pm` in the command bar—MinimalShell extracts the schedule reliably with a live preview before saving.
- **Built-In Themed Month & Week Calendar:** Switch between a full **Month Calendar** (`MO`) and compact **Week Strip** (`WK`), swipe left/right directly across the calendar (or tap `‹` / `›`) to jump across months and weeks, see event dots, tap `TODAY` to return, and manage a chronological daily timeline with a live `NOW` line.

### Built-In Icons, Shapes & Studio Fonts (Zero Setup Required)
- **6 Built-In Minimalist Icon Styles** powered by bundled open-source vectors (**Arcticons**, **Lucide**, and **Pixelarticons**): **Arcticons Line**, **Outline Tile**, **Soft Fill**, **Sticker**, **Pixel 24×24**, and **Minimal Dots**—with generalized vector fallback icons for unmapped apps.
- **4 Icon Shapes:** *Theme Shape*, *Squircle*, *Circle*, and *Sharp*.
- **6 Bundled Studio Fonts + Custom Font Import:** Ships with *Outfit*, *Space Grotesk*, *Playfair Serif*, *JetBrains Mono*, *Barlow Condensed*, and *Silkscreen Pixel* with true variable font weights—plus import any `.ttf` or `.otf` font from your device.
- **6 Curated Themes & 100% Themed UI:** **Phosphor CRT**, **Nothing Dot**, **Editorial Ink**, **Kyoto Matcha**, **Cyber Amber**, and **Midnight Rose**—with balanced typography scaling across monospace/pixel themes, custom themed bottom sheets, animated toggles, and in-app toast banners (with one-tap **UNDO**).

### Notification Hub & Gestures
- **One-Handed Hub UX:** Swipe right from Home to read incoming alerts as calm plain text with live-updating timestamps (`now`, `2m ago`, `1h ago`); **swipe right on any notification card** to dismiss it, tap the **bottom-centered `✕`** to clear all notifications (automatically hidden when empty), long-press to mute noisy apps, or swipe left to return Home.
- **App Drawer & A–Z Bubble Scrubber:** Swipe up from Home for the A–Z drawer; slide along the right-side alphabet bar with a floating letter bubble and haptic ticks, or pull down at the top to jump into search.
- **Swipe Down:** Expand Android's notification shade and quick settings from anywhere on Home.
- **Double-Tap Empty Space:** Double-tap any empty area on Home to jump straight into the command bar and open the keyboard.

### Visual Insights (`TODAY · WEEK · MONTH · YEAR`)
Open from Settings (`⋯ → Insights`) or `/insights`:
- **Phone Time & Charts:** Hourly, daily, and monthly screen-time bar charts with comparison deltas against your usual pace.
- **Where It Went & Pickups:** Essentials vs. Non-essential split, Top Apps breakdown, unlocks chart, and **Impulses Paused** count.

---

## Command Bar Reference

| Command | Action |
| :--- | :--- |
| `<app name>` | Search apps (optional **Auto-Launch** on unique match) |
| `- <task [time]>` / `todo ...` | Add a To-Do (auto-scheduled into Timeline if a time/date is present) |
| `# <note>` / `note <note>` | Save a quick Note on Home |
| `!<duration> [label]` / `timer ...` | Start a timer (e.g. `!10m tea`, `!90s`) |
| `alarm <HH:MM[am/pm]> [label]` | Set an alarm directly |
| `focus [minutes]` / `pomo` | Start an in-launcher Focus countdown (silences Hub badge) |
| `call` / `msg` / `wa <target> [text]` | Open dialer, SMS, or WhatsApp chat with live contact lookup |
| `map <place>` / `maps <place>` | Search Maps |
| `torch` / `wifi` / `bt` / `dnd` | Toggle flashlight or open quick system settings |
| `? <query>` / `= <expression>` | Web search or inline calculator (tap `→` to copy) |
| `/cal` · `/hub` · `/insights` · `/settings` | Open Timeline Calendar, Hub, Insights, or Settings |

---

## Backup & Restore

Export and import your full setup—pinned apps, scheduled tasks, notes, custom icons, custom labels, and theme settings—as a local `.json` file directly from Settings.

## Open-Source Asset Credits & License

- **Source Code:** Licensed under the [GNU General Public License v3.0](LICENSE).
- **Icons:** [Arcticons](https://github.com/Arcticons-Team/Arcticons) (CC BY-SA 4.0), [Pixelarticons](https://github.com/halfmage/pixelarticons) (MIT), and [Lucide](https://github.com/lucide-icons/lucide) (ISC).
- **Fonts:** [Outfit](https://fonts.google.com/specimen/Outfit), [Space Grotesk](https://fonts.google.com/specimen/Space+Grotesk), [Playfair Display](https://fonts.google.com/specimen/Playfair+Display), [JetBrains Mono](https://fonts.google.com/specimen/JetBrains+Mono), [Barlow Condensed](https://fonts.google.com/specimen/Barlow+Condensed), and [Silkscreen](https://fonts.google.com/specimen/Silkscreen) via Google Fonts (SIL Open Font License 1.1).

---

*Development note: Built with AI coding assistance; UX, theming, testing, and maintenance are done by hand.*
