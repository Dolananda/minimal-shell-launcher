# MinimalShell

A lightweight, fast, distraction-free Android launcher built with pure Kotlin and zero third-party dependencies. MinimalShell pairs a clean minimalist icon grid, full Android icon pack support, and a universal command bar with digital-detox tools and visual screen-time insights.

## Features

### Minimal Home Screen
- **Clean Header:** Displays the current time (12h/24h, tap for alarms), date, battery percentage, and notification alert badge.
- **Day at a Glance:** View and check off To-Do items (tap to toggle, long-press to remove) and read quick Notes right on Home.
- **Pinned Essentials Icon Grid:** Clean 3- or 4-column icon grid. Long-press any app to **Change Icon**, reorder (**Move Earlier / Move Later**), rename, unpin, hide, or open App Info.
- **Quick Action Chips:** One-tap shortcuts for All Apps, Notification Hub, To-Do, Note, Focus timer, Torch, and Calculator.

### Icon Pack Support & Per-Theme Pairing
- **Native Android Icon Packs (`appfilter.xml`):** Automatically discovers any installed icon pack (including **Arcticons**, **Lawnicons**, **Monocons**, **Delta**, **Appstract**, **Ameixa Monochrome**, **Snow**, and more) with dynamic calendar date support.
- **Theme-Matched Auto-Tinting:** Automatically tints monochrome icon packs to match your active theme's foreground color—or disable tinting per theme for pastel/color packs like Delta and Appstract.
- **Per-Theme Assignment:** Pair different icon packs with different themes (or apply one pack across all 8 themes in a single tap), and choose between **Floating (No Box)** or **Framed Tile** icon styling.
- **Searchable Icon Picker:** Long-press any app → **Change Icon** to search across every icon inside your active icon pack.
- **Built-in Fallback:** Includes a lightweight 42-icon pack (Pixel 16×16, Dot Matrix, Minimal Line) for offline use or unmapped apps.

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
- **Swipe Up from Home:** Opens the A–Z App Drawer with a vertical A–Z index strip. Pulling down at the top of the list focuses the search bar.
- **Swipe Down from Home:** Expands Android's notification shade and quick settings.

### Themes & Typography
- **8 Curated Themes:** **Phosphor CRT**, **Nothing Dot**, **Editorial Ink**, **Nordic Frost**, **Kyoto Matcha**, **Cyber Amber**, **Bauhaus Swiss**, and **Midnight Rose**.
- **Independent Font Override:** Mix any theme with *Theme Default*, *Clean Sans*, *Editorial Serif*, *Swiss Condensed*, or *Terminal Mono*.

### Privacy, Backup & Performance
- **100% Local & Offline:** No analytics, no ads, no accounts, and no background network activity.
- **One-Tap Backup & Restore:** Export and import your layout, theme-pack pairings, custom icons, custom labels, tasks, and notes as a `.json` file from Settings.
