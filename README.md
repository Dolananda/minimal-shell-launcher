# MinimalShell

A lightweight, fast, distraction-free Android launcher built with pure Kotlin and zero third-party dependencies. MinimalShell strips away icons, feeds, and visual clutter in favor of a calm, text-first home screen, a universal command bar, and gentle digital-detox friction.

## Features

### Minimal Home Screen
- **Clean Header:** Displays the current time (tap to open alarms), date, and battery percentage.
- **Day at a Glance:** View and check off To-Do items (tap to toggle, long-press to remove) and read quick Notes right on Home.
- **Pinned Essentials:** One-tap access to your essential apps with custom ordering (**Move Up / Move Down**), custom renaming, and unpinning via long-press.
- **Quick Action Chips:** Single-tap shortcuts for All Apps, Notification Hub, To-Do, Note, Focus timer, Torch, and Calculator.

### Command Bar
Type anywhere from Home to launch apps or execute actions without bouncing between apps. Typing a command prefix automatically suppresses app search to keep results clean.

| Command | Action |
| :--- | :--- |
| `<app name>` | Search apps (with optional **Auto-Launch** on a unique match) |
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
| `/hub` / `/settings` | Open Notification Hub or Settings |

### Digital Detox & Focus
- **4-Digit Short Pause:** Pinned essentials open instantly. Non-essential apps prompt a 3×4 keypad with a random 4-digit code to interrupt reflexive opening—never locking you out (toggleable in Settings).
- **Focus Mode:** Displays a subtle countdown pill under the clock and automatically hides the Home notification badge until the session ends.
- **Today's Insights:** Local-only daily summary in Settings showing unlocks, app opens, and paused impulses.

### Notification Hub
- Swipe right from Home (or tap the alert badge) to read incoming alerts as plain text without icons or red badges.
- Tap any alert to open it, or long-press to dismiss it or **mute noisy apps** from the Hub (unmute anytime in Settings).

### Gestures & App Drawer
- **Swipe Up:** Fast, text-only A–Z app drawer with instant filtering, unique-match auto-launch, and a vertical A–Z index strip.
- **Swipe Down:** Expand Android's notification shade and quick settings from Home.
- **App Management:** Long-press any app to pin/unpin, reorder on Home, rename, hide/restore, or open App Info.

### High-Contrast Themes
Switch between four built-in themes in Settings:
- **Minimal Dark** — High-contrast black with vermilion accent
- **Paper Light** — Clean e-ink inspired light palette
- **Retro LCD** — Monospace 90s two-tone green
- **Amber Terminal** — Monospace amber on black

### Privacy & Performance
- **100% Local & Offline:** No analytics, no ads, no accounts, and no background network activity.
- **Zero External Libraries:** Built strictly against the native Android SDK for instant startup, low RAM usage, and smooth scrolling on any device.
