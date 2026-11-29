# MinimalShell

A lightweight, fast, distraction-free Android launcher built with pure Kotlin and zero third-party dependencies. MinimalShell pairs a bespoke custom icon grid and universal command bar with thoughtful digital-detox tools and visual screen-time insights.

## Features

### Minimal Home Screen
- **Clean Header:** Displays the current time (12h/24h, tap for alarms), date, battery percentage, and notification alert badge.
- **Day at a Glance:** View and check off To-Do items (tap to toggle, long-press to remove) and read quick Notes right on Home.
- **Pinned Essentials Icon Grid:** Custom-designed icons arranged in a clean 3- or 4-column grid. Long-press any app to **Change Icon**, reorder (**Move Earlier / Move Later**), rename, unpin, hide, or open App Info.
- **Quick Action Chips:** One-tap shortcuts for All Apps, Notification Hub, To-Do, Note, Focus timer, Torch, and Calculator.

### Bespoke Custom Icon Pack
- **42 Hand-Crafted Icons** rendered natively in **3 distinct minimalist styles** — never overlaid on cluttered original app icons:
  - **Pixel 16×16** — crisp retro square-pixel art for terminal & LCD themes
  - **Dot Matrix** — circular dot-grid glyphs for Nothing Dot
  - **Minimal Line** — precision geometric line-art vectors for editorial, Nordic, Bauhaus, and Rose themes
- **Per-App Icon Picker:** Auto-maps common apps out of the box (and draws clean monogram tiles for unrecognized apps). Long-press any app and tap **Change Icon** to pick any icon from the 42-icon pack.

### Visual Insights (`TODAY · WEEK · MONTH · YEAR`)
Open from Settings (`⋯ → Insights`) or by typing `/insights`:
- **Phone Time & Charts:** Track screen time across Today, Week, Month, and Year with hourly/daily/monthly bar charts and comparison deltas against your usual pace.
- **Where It Went:** Visual split between **Essentials** (pinned apps) and **Non-essential** apps.
- **Top Apps & Pickups:** Ranked app time breakdown, unlocks bar chart with trend deltas, and **Impulses Paused** count.

### Command Bar
Type anywhere from Home to launch apps or execute actions without bouncing between apps. Typing any command prefix automatically suppresses app search to keep results focused.

| Command | Action |
| :--- | :--- |
| `<app name>` | Search apps (optional **Auto-Launch** on unique match) |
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
- **Swipe Up from Home:** Opens the A–Z App Drawer with custom icons and a vertical A–Z index strip. Pulling down at the top of the list focuses the search bar.
- **Swipe Down from Home:** Expands Android's notification shade and quick settings.

### Themes & Typography
- **8 Curated Themes** with matched icon styles, typography, corner geometry, and subtle procedural backdrops: **Phosphor CRT**, **Nothing Dot**, **Editorial Ink**, **Nordic Frost**, **Kyoto Matcha**, **Cyber Amber**, **Bauhaus Swiss**, and **Midnight Rose**.
- **Independent Overrides:** Mix any theme with your preferred **Font Style** (*Theme Default*, *Clean Sans*, *Editorial Serif*, *Swiss Condensed*, *Terminal Mono*) and **Custom Icon Style** (*Theme Style*, *Pixel 16×16*, *Dot Matrix*, *Minimal Line*).

### Privacy, Backup & Performance
- **100% Local & Offline:** No analytics, no ads, no accounts, and no background network activity.
- **One-Tap Backup & Restore:** Export and import your layout, custom icons, custom labels, theme, tasks, and notes as a `.json` file from Settings.
