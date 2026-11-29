# MinimalShell Launcher

A lightweight, distraction-free Android launcher combining **Minimal Phone 2 (Minimal OS)** aesthetics and command-bar speed with **SmarterPhone** digital-detox mechanics. Built with **zero third-party dependencies** (pure Kotlin + native Android SDK) for fast, 60 FPS performance on low-RAM devices like the **Redmi 10A Sport**.

## Key Features
- **Command Bar (Minimal OS style):** Launch apps, run actions, or calculate inline from Home:
  - `- buy milk` or `todo buy milk` → Add a To-Do item to Home
  - `# gate code 4421` or `note ...` → Save a quick Note
  - `!10m tea` or `timer 10m tea` → Start a system Clock timer
  - `focus 25m` (or `pomo` / `focus stop`) → Start/stop a subtle in-launcher Focus countdown
  - `alarm 07:30` → Set an alarm
  - `call mom` or `call 9876543210` → Dial a contact by name or phone number
  - `msg mom on my way` → Open SMS composer to a contact or number
  - `torch` (or `flash`) → Toggle the rear flashlight
  - `wifi` / `bt` / `dnd` → Jump directly to system settings
  - `? query` → Web search
  - `= 245 * 18` → Inline calculator (press `→` to copy result)
  - `/hub` or `/settings` → Open Notification Hub or Settings
- **4-Digit Short Pause (SmarterPhone style):** Pinned Essentials open in one tap. Non-essential apps prompt a 3×4 keypad with a random 4-digit code to interrupt reflexive scrolling (toggleable in Settings).
- **Notification Hub (Swipe Right):** View active notifications as plain text without icons or red badges. Tap to open, long-press to dismiss.
- **Fast A–Z App Drawer (Swipe Up):** Instant search, A–Z scrubber strip, custom app renaming, pinning, and hiding.
- **4 High-Contrast Themes:** Minimal Dark (MP02), Paper Light (E-Ink), Retro LCD (90s), and Amber Terminal.
- **Daily Insights:** Local-only counter for daily unlocks, app launches, and paused impulses.

## Build the APK on GitHub (No Android Studio Required)
1. Unzip this folder and push it to a new GitHub repository:
   ```bash
   cd minimal-shell-launcher
   git init
   git add .
   git commit -m "Initial MinimalShell launcher"
   git branch -M main
   git remote add origin https://github.com/<YOUR_USERNAME>/minimal-shell-launcher.git
   git push -u origin main
   ```
2. Open your repository on GitHub → click the **Actions** tab.
3. Wait ~2 minutes for **Build MinimalShell APK** to finish.
4. Download the **MinimalShell-Release-APK** artifact, unzip it on your phone, and install `app-release.apk`.

## Redmi 10A Sport (MIUI) Setup Tips
- **Default Launcher:** Open MinimalShell → tap `⋯` → **Set / Switch Default Home App** → pick **MinimalShell**.
- **Keep Alive in MIUI:** Go to *Settings → Apps → Manage apps → MinimalShell → Battery saver* → **No restrictions**, and turn on **Autostart**.
- **Navigation:** MIUI disables full-screen gestures on third-party launchers; switch to **3-button navigation** (*Settings → Home screen → System navigation*) for reliable Home/Back behavior.
