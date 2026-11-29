# MinimalShell

A lightweight, fast, distraction-free Android launcher built with pure Kotlin and zero third-party dependencies. MinimalShell pairs a clean minimalist icon grid and universal command bar with thoughtful digital-detox tools and visual screen-time insights.

## Features

### Minimal Home Screen
- **Clean Header:** Displays the current time (12h/24h, tap for alarms), date, battery percentage, notification alert badge, and a 1-tap **Insights** button.
- **Day at a Glance:** View and check off To-Do items (tap to toggle, long-press to remove) and read quick Notes right on Home.
- **Pinned Essentials Icon Grid:** Dedicated, theme-matched minimalist icons arranged in a clean 3- or 4-column grid. Long-press any app to reorder (**Move Earlier / Move Later**), rename, unpin, hide, or open App Info.
- **Quick Action Chips:** One-tap shortcuts for All Apps, Insights, Notification Hub, To-Do, Note, Focus timer, Torch, and Calculator.

### Visual Insights (`TODAY · WEEK · MONTH · YEAR`)
- **Phone Time & Hourly/Daily Charts:** Track screen time across Today, Week, Month, and Year with bar charts and comparison deltas against your usual pace.
- **Where It Went:** Visual split between **Essentials** (pinned apps) and **Non-essential** apps.
- **Top Apps:** Ranked horizontal breakdown with minimalist app icons and durations.
- **Pickups & Digital Detox:** Unlocks chart with trend comparisons plus a count of **Impulses Paused** by the 4-digit keypad.

### Command Bar
Type anywhere from Home to launch apps or execute actions without bouncing between apps. Typing any command prefix automatically suppresses app search to keep results focused.

| Command | Action |
| :--- | :--- |
| `<app name>` | Search apps with dedicated icons (optional **Auto-Launch** on unique match) |
| `- <task>` / `todo <task>` | Add a To-Do item to Home |
| `# <note>` / `note <note>` | Save a quick Note on Home |
| `!<duration> [label]` / `timer ...` | Start a timer (e.g. `!10m tea`, `!90s`) |
| `alarm <HH:MM[am/pm]> [label]` | Set an alarm directly (e.g. `alarm 07:30`, `alarm 7:30pm gym`) |
| `focus [minutes]` / `pomo` | Start an in-launcher Focus countdown (defaults to 25m; `focus stop` to end) |
| `call <name or number>` / `@<target>` | Place a direct call with live contact lookup (or open dialer via Settings toggle) |
| `msg <name or number> [text]` | Compose an SMS with live contact lookup |
| `wa <name or number> [text]` | Open a direct WhatsApp chat without opening your chat feed |
| `map <place>` / `maps <place>` | Search a place or address in Maps |
| `torch` / `flash` | Toggle the rear flashlight |
| `wifi` / `bt` / `dnd` | Jump directly to Wi-Fi, Bluetooth, or Sound settings |
| `? <query>` / `web <query>` | Search the web |
| `= <expression>` | Inline calculator (tap `→` to copy result to clipboard) |
| `/hub` · `/insights` · `/settings` | Jump straight to Notification Hub, Insights, or Settings |

### Digital Detox & Focus
- **4-Digit Short Pause:** Pinned essentials open instantly. Non-essential apps prompt a 3×4 keypad with a random 4-digit code to interrupt reflexive opening—never locking you out (toggleable in Settings).
- **Focus Mode:** Displays a subtle countdown pill under the clock and hides the Home notification badge until the session ends.

### Notification Hub & Gestures
- **Swipe Right from Home:** Opens the plain-text **Notification Hub** (tap to open, long-press to dismiss or mute noisy apps). **Swipe Left** anywhere in the Hub or Insights to return Home.
- **Swipe Up from Home:** Opens the A–Z App Drawer with dedicated minimalist icons and a vertical A–Z index strip. **Pull down at the top** of the app list to jump straight into the search bar.
- **Swipe Down from Home:** Expands Android's notification shade and quick settings.

### Themes, Fonts & Icons
- **8 Curated Themes** with distinct typography, corner geometry, and subtle procedural backdrops: **Phosphor CRT**, **Nothing Dot**, **Editorial Ink**, **Nordic Frost**, **Kyoto Matcha**, **Cyber Amber**, **Bauhaus Swiss**, and **Midnight Rose**.
- **Font Style Override:** Mix any theme with *Theme Default*, *Clean Sans*, *Editorial Serif*, *Swiss Condensed*, or *Terminal Mono*.
- **3 Icon Styles:** *Theme Duotone* (minimalist monochrome matched to your theme), *Muted Minimal*, or *Original Colors*.

### Privacy, Backup & Performance
- **100% Local & Offline:** No analytics, no ads, no accounts, and no background network activity.
- **One-Tap Backup & Restore:** Export and import your layout, theme, custom labels, tasks, and notes as a `.json` file from Settings.
- **Instant Startup:** Zero third-party libraries, cached app metadata for instant cold boot, and a lightweight memory-capped icon cache.
