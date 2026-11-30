# MinimalShell

A lightweight, fast, distraction-free Android launcher built with pure Kotlin and zero third-party libraries. Curated themes, studio fonts, 6 built-in minimalist icon styles, a universal command bar, a smart Timeline Calendar, and visual screen-time insights—all working right out of the box.

## Features

### Minimal Home Screen
- **Clean Header & Immersive Mode:** Displays the current time (12h/24h, tap for alarms), date (tap for Timeline Calendar), battery percentage, and notification alert badge—with an optional **Hide top status bar** toggle in Settings.
- **Upcoming Event Banner:** Automatically highlights your next scheduled event on Home with a live countdown (`NOW` / `in 20m`) and one-tap completion.
- **Adaptive Scrollable To-Do & Notes Cards:** Distinct **TO-DO** and **NOTES** cards on Home with sticky theme-matched headers, independent smooth scrolling, and shrink-until-equal space budgeting so pinned apps always stay visible on Home—with untruncated text wrapping, multi-line editing via long-press, inline scheduled time badges, and one-tap **Clear done**.
- **Drag-to-Rearrange Icon Grid:** Clean 3- or 4-column Home icon grid. Long-press any app for themed bottom sheets to **Rearrange Apps** (live drag-and-drop across rows), **Change Icon**, rename, unpin, hide, open App Info, or **Uninstall** directly.
- **Quick Action Chips:** One-tap shortcuts for All Apps, Timeline, Notification Hub, To-Do, Note, Focus timer, Torch, and Calculator.

### Smart To-Do → Timeline Calendar
- **Natural Time Parsing:** Type `- Be at that place by 10am`, `- Call dad at 6:30 pm`, `- Gym tomorrow 7am`, `- Standup in 30m`, or `- Doctor on Fri 4pm` in the command bar—MinimalShell extracts the schedule reliably with a live preview before saving.
- **Built-In Themed Month & Week Calendar:** Switch between a full **Month Calendar** (`MO`) and compact **Week Strip** (`WK`), swipe left/right directly across the calendar (or tap `‹` / `›`) to jump across months and weeks, see event dots, tap `TODAY` to return, and manage a chronological daily timeline with a live `NOW` line.

### Built-In Icons, Shapes & Studio Fonts (Zero Setup Required)
- **6 Built-In Minimalist Icon Styles** powered by bundled open-source vectors (**Arcticons**, **Lucide**, and **Pixelarticons**): **Arcticons Line**, **Outline Tile**, **Soft Fill**, **Sticker**, **Pixel 24×24**, and **Minimal Dots**.
- **4 Icon Shapes:** *Theme Shape*, *Squircle*, *Circle*, and *Sharp* (including consistent shape geometry on monogram fallbacks).
- **6 Bundled Studio Fonts + Custom Font Import:** Ships with *Outfit*, *Space Grotesk*, *Playfair Serif*, *JetBrains Mono*, *Barlow Condensed*, and *Silkscreen Pixel* with true variable font weights—plus import any `.ttf` or `.otf` font from your device.
- **6 Curated Themes & 100% Themed UI:** **Phosphor CRT**, **Nothing Dot**, **Editorial Ink**, **Kyoto Matcha**, **Cyber Amber**, and **Midnight Rose**—with balanced typography scaling across monospace/pixel themes, generalized vector fallback icons for unmapped apps, custom themed bottom sheets, animated toggles, and in-app toast banners (with one-tap **UNDO**).

### Notification Hub & Gestures
- **One-Handed Hub UX:** Swipe right from Home to read incoming alerts as plain text; **swipe right on any notification card** to dismiss it, tap the **bottom-centered `✕`** to clear all notifications (automatically hidden when empty), long-press to mute noisy apps, or swipe left to return Home.
- **App Drawer & A–Z Bubble Scrubber:** Swipe up from Home for the A–Z drawer; slide along the right-side alphabet bar with a floating letter bubble and haptic ticks, or pull down at the top to jump into search.
- **Swipe Down:** Expand Android's notification shade and quick settings from anywhere on Home.
- **Double-Tap Empty Space:** Double-tap any empty area on Home to jump straight into the command bar and open the keyboard.

### Visual Insights (`TODAY · WEEK · MONTH · YEAR`)
Open from Settings (`⋯ → Insights`) or `/insights`:
- **Phone Time & Charts:** Hourly, daily, and monthly screen-time bar charts with comparison deltas against your usual pace.
- **Where It Went & Pickups:** Essentials vs. Non-essential split, Top Apps breakdown, unlocks chart, and **Impulses Paused** count.

### Command Bar
| Command | Action |
| :--- | :--- |
| `<app name>` | Search apps (optional **Auto-Launch** on unique match) |
| `- <task [time]>` / `todo ...` | Add a To-Do (auto-scheduled into Timeline if a time/date is present) |
| `# <note>` / `note <note>` | Save a quick Note on Home |
| `!<duration> [label]` / `timer ...` | Start a timer (e.g. `!10m tea`, `!90s`) |
| `alarm <HH:MM[am/pm]> [label]` | Set an alarm directly |
| `focus [minutes]` / `pomo` | Start an in-launcher Focus countdown (silences Hub badge) |
| `call` / `msg` / `wa <target> [text]` | Direct call, SMS, or WhatsApp chat with live contact lookup |
| `map <place>` / `maps <place>` | Search Maps |
| `torch` / `wifi` / `bt` / `dnd` | Toggle flashlight or open quick system settings |
| `? <query>` / `= <expression>` | Web search or inline calculator (tap `→` to copy) |
| `/cal` · `/hub` · `/insights` · `/settings` | Open Timeline Calendar, Hub, Insights, or Settings |

### Privacy & Backup
- **100% Local & Offline:** No analytics, no ads, no accounts, and no background network activity.
- **One-Tap Backup & Restore:** Export and import your layout, scheduled tasks, notes, custom icons, custom labels, and theme settings as `.json` from Settings.

## Open-Source Asset Credits
- **Icons:** [Arcticons](https://github.com/Arcticons-Team/Arcticons) (CC BY-SA 4.0), [Pixelarticons](https://github.com/halfmage/pixelarticons) (MIT), and [Lucide](https://github.com/lucide-icons/lucide) (ISC).
- **Fonts:** [Outfit](https://fonts.google.com/specimen/Outfit), [Space Grotesk](https://fonts.google.com/specimen/Space+Grotesk), [Playfair Display](https://fonts.google.com/specimen/Playfair+Display), [JetBrains Mono](https://fonts.google.com/specimen/JetBrains+Mono), [Barlow Condensed](https://fonts.google.com/specimen/Barlow+Condensed), and [Silkscreen](https://fonts.google.com/specimen/Silkscreen) via Google Fonts (SIL Open Font License 1.1).
