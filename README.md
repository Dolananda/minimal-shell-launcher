# MinimalShell

A lightweight, fast, distraction-free Android launcher built with pure Kotlin and zero third-party libraries. Everything you need—curated themes, studio fonts, 6 built-in minimalist icon styles, a universal command bar, and visual screen-time insights—works right out of the box with no extra downloads required.

## Features

### Minimal Home Screen
- **Clean Header:** Displays the current time (12h/24h, tap for alarms), date, battery percentage, and notification alert badge.
- **Day at a Glance:** View and check off To-Do items (tap to toggle, long-press to remove) and read quick Notes right on Home.
- **Pinned Essentials Icon Grid:** Clean 3- or 4-column icon grid. Long-press any app to **Change Icon**, reorder (**Move Earlier / Move Later**), rename, unpin, hide, or open App Info.
- **Quick Action Chips:** One-tap shortcuts for All Apps, Notification Hub, To-Do, Note, Focus timer, Torch, and Calculator.

### Built-In Icons, Shapes & Fonts (Zero Setup Required)
- **6 Built-In Minimalist Icon Styles** powered by bundled open-source vector art (**Arcticons** brand icons, **Lucide** category icons, and **Pixelarticons** 24×24 pixel art):
  - **Arcticons Line** — floating crisp monotone vectors
  - **Outline Tile** — vectors inside theme-bordered tiles
  - **Soft Fill** — translucent accent-tinted badges with crisp foreground vectors
  - **Sticker** — bold solid accent badges with high-contrast glyphs
  - **Pixel 24×24** — razor-sharp retro pixel art
  - **Minimal Dots** — serene geometric shapes per app category
- **4 Icon Shapes:** Switch between *Theme Shape*, *Squircle*, *Circle*, and *Sharp*.
- **Searchable Built-In Icon Picker:** Long-press any app → **Change Icon** to pick from hundreds of bundled icons without installing anything extra.
- **6 Bundled Studio Fonts + Custom Font Import:** Ships with *Outfit*, *Space Grotesk*, *Playfair Serif*, *JetBrains Mono*, *Barlow Condensed*, and *Silkscreen Pixel*—plus import any `.ttf` or `.otf` font from your device.
- **8 Cohesive Themes:** **Phosphor CRT**, **Nothing Dot**, **Editorial Ink**, **Nordic Frost**, **Kyoto Matcha**, **Cyber Amber**, **Bauhaus Swiss**, and **Midnight Rose**.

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

### Digital Detox, Notification Hub & Gestures
- **4-Digit Short Pause:** Pinned essentials open instantly; non-essential apps prompt a 3×4 keypad with a random 4-digit code to interrupt reflexive opening (toggleable in Settings).
- **Focus Mode:** Displays a subtle countdown pill under the clock and hides the Home notification badge until the session ends.
- **Swipe Right / Left:** Open the plain-text **Notification Hub** (tap to open, long-press to dismiss or mute noisy apps) and swipe left to return Home.
- **Swipe Up / Pull Down:** Open the A–Z App Drawer; pull down at the top of the list to focus search.
- **Swipe Down:** Expand Android's notification shade and quick settings.

### Privacy & Backup
- **100% Local & Offline:** No analytics, no ads, no accounts, and no background network activity.
- **One-Tap Backup & Restore:** Export and import your layout, custom icons, custom labels, theme, tasks, and notes as a `.json` file from Settings.

## Open-Source Asset Credits
- **Icons:** [Arcticons](https://github.com/Arcticons-Team/Arcticons) (CC BY-SA 4.0), [Pixelarticons](https://github.com/halfmage/pixelarticons) (MIT), and [Lucide](https://github.com/lucide-icons/lucide) (ISC).
- **Fonts:** [Outfit](https://fonts.google.com/specimen/Outfit), [Space Grotesk](https://fonts.google.com/specimen/Space+Grotesk), [Playfair Display](https://fonts.google.com/specimen/Playfair+Display), [JetBrains Mono](https://fonts.google.com/specimen/JetBrains+Mono), [Barlow Condensed](https://fonts.google.com/specimen/Barlow+Condensed), and [Silkscreen](https://fonts.google.com/specimen/Silkscreen) via Google Fonts (SIL Open Font License 1.1).
