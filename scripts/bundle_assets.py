#!/usr/bin/env python3
"""
Build-time asset bundler for MinimalShell.
Fetches open-source studio fonts (Google Fonts OFL) and curated minimalist vector icons
from Arcticons (CC BY-SA 4.0), Pixelarticons (MIT), and Lucide (ISC), converting them
into native Android VectorDrawables + JSON lookup maps baked directly into the APK.
"""

import json
import os
import re
import subprocess
import tempfile
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RES_DRAWABLE = ROOT / "app/src/main/res/drawable"
ASSETS_DIR = ROOT / "app/src/main/assets"
ASSETS_FONTS = ASSETS_DIR / "fonts"

# ---------------------------------------------------------------------------
# 1. Open-Source Studio Fonts (SIL OFL 1.1 via google/fonts)
# ---------------------------------------------------------------------------
FONT_SPECS = [
    # Variable fonts (single file drives Light 300 / Regular 400 / SemiBold 650 / Bold 700 via Typeface.Builder)
    ("outfit.ttf", "outfit", ["Outfit[wght].ttf", "static/Outfit-Regular.ttf"]),
    ("space_grotesk.ttf", "spacegrotesk", ["SpaceGrotesk[wght].ttf", "static/SpaceGrotesk-Regular.ttf"]),
    ("jetbrains_mono.ttf", "jetbrainsmono", ["JetBrainsMono[wght].ttf", "fonts/ttf/JetBrainsMono-Regular.ttf"]),
    ("playfair.ttf", "playfairdisplay", ["PlayfairDisplay[wght].ttf", "static/PlayfairDisplay-Regular.ttf"]),
    # Static fonts (separate regular + bold files)
    ("barlow_condensed.ttf", "barlowcondensed", ["BarlowCondensed-Medium.ttf", "BarlowCondensed-Regular.ttf"]),
    ("barlow_condensed_bold.ttf", "barlowcondensed", ["BarlowCondensed-Bold.ttf", "BarlowCondensed-Black.ttf"]),
    ("silkscreen.ttf", "silkscreen", ["Silkscreen-Regular.ttf"]),
]

def download_bytes(url: str, timeout: int = 25):
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "MinimalShell-Builder/1.5"})
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            if resp.status == 200:
                return resp.read()
    except Exception:
        return None
    return None

def is_valid_ttf(data) -> bool:
    if not data or len(data) < 4096:
        return False
    return data[:4] in (b"\x00\x01\x00\x00", b"OTTO", b"true", b"ttcf")

def fetch_fonts():
    ASSETS_FONTS.mkdir(parents=True, exist_ok=True)
    ok_count = 0
    for out_name, ofl_dir, candidates in FONT_SPECS:
        dest = ASSETS_FONTS / out_name
        fetched = False
        for rel in candidates:
            encoded_rel = urllib.request.quote(rel, safe="/")
            url = f"https://raw.githubusercontent.com/google/fonts/main/ofl/{ofl_dir}/{encoded_rel}"
            data = download_bytes(url)
            if is_valid_ttf(data):
                dest.write_bytes(data)
                print(f"  [font] {out_name} <- {ofl_dir}/{rel} ({len(data)//1024} KB)")
                fetched = True
                ok_count += 1
                break
        if not fetched:
            api_url = f"https://api.github.com/repos/google/fonts/contents/ofl/{ofl_dir}"
            raw_json = download_bytes(api_url)
            if raw_json:
                try:
                    entries = json.loads(raw_json.decode("utf-8"))
                    ttfs = [e for e in entries if isinstance(e, dict) and e.get("name", "").endswith(".ttf")]
                    if ttfs:
                        data = download_bytes(ttfs[0]["download_url"])
                        if is_valid_ttf(data):
                            dest.write_bytes(data)
                            print(f"  [font] {out_name} <- API fallback {ttfs[0]['name']} ({len(data)//1024} KB)")
                            ok_count += 1
                            fetched = True
                except Exception:
                    pass
        if not fetched:
            print(f"  [warn] Could not fetch {out_name}; app will use system fallback")
    print(f"Bundled {ok_count}/{len(FONT_SPECS)} custom fonts.")

# ---------------------------------------------------------------------------
# 2. SVG -> Android VectorDrawable XML Converter (strictly AAPT2-safe)
# ---------------------------------------------------------------------------
def parse_css_styles(svg_root: ET.Element) -> dict:
    styles = {}
    for elem in svg_root.iter():
        tag = elem.tag.split("}")[-1]
        if tag == "style" and elem.text:
            for m in re.finditer(r'([^{}]+)\{([^{}]+)\}', elem.text):
                selectors = [s.strip() for s in m.group(1).split(",")]
                props = {}
                for decl in m.group(2).split(";"):
                    if ":" in decl:
                        k, v = decl.split(":", 1)
                        props[k.strip().lower()] = v.strip()
                for sel in selectors:
                    if sel.startswith("."):
                        styles.setdefault(sel[1:], {}).update(props)
    return styles

def parse_inline_style(style_str) -> dict:
    out = {}
    if not style_str:
        return out
    for decl in style_str.split(";"):
        if ":" in decl:
            k, v = decl.split(":", 1)
            out[k.strip().lower()] = v.strip()
    return out

def num(val, default: float = 0.0) -> float:
    if not val:
        return default
    m = re.match(r'\s*([+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?)', val)
    return float(m.group(1)) if m else default

def fmt(v: float) -> str:
    if abs(v) < 1e-4:
        return "0"
    s = f"{v:.3f}".rstrip("0").rstrip(".")
    return "0" if s == "-0" else s

def elem_to_path_data(elem: ET.Element):
    tag = elem.tag.split("}")[-1]
    if tag == "path":
        d = (elem.attrib.get("d") or "").strip()
        return d if d else None
    if tag == "line":
        x1, y1 = num(elem.attrib.get("x1")), num(elem.attrib.get("y1"))
        x2, y2 = num(elem.attrib.get("x2")), num(elem.attrib.get("y2"))
        return f"M{fmt(x1)},{fmt(y1)} L{fmt(x2)},{fmt(y2)}"
    if tag == "circle":
        cx, cy, r = num(elem.attrib.get("cx")), num(elem.attrib.get("cy")), num(elem.attrib.get("r"))
        if r <= 0:
            return None
        return (
            f"M{fmt(cx - r)},{fmt(cy)} "
            f"A{fmt(r)},{fmt(r)} 0 1,0 {fmt(cx + r)},{fmt(cy)} "
            f"A{fmt(r)},{fmt(r)} 0 1,0 {fmt(cx - r)},{fmt(cy)} Z"
        )
    if tag == "ellipse":
        cx, cy = num(elem.attrib.get("cx")), num(elem.attrib.get("cy"))
        rx, ry = num(elem.attrib.get("rx")), num(elem.attrib.get("ry"))
        if rx <= 0 or ry <= 0:
            return None
        return (
            f"M{fmt(cx - rx)},{fmt(cy)} "
            f"A{fmt(rx)},{fmt(ry)} 0 1,0 {fmt(cx + rx)},{fmt(cy)} "
            f"A{fmt(rx)},{fmt(ry)} 0 1,0 {fmt(cx - rx)},{fmt(cy)} Z"
        )
    if tag == "rect":
        x, y = num(elem.attrib.get("x")), num(elem.attrib.get("y"))
        w, h = num(elem.attrib.get("width")), num(elem.attrib.get("height"))
        if w <= 0 or h <= 0:
            return None
        rx = num(elem.attrib.get("rx"))
        ry = num(elem.attrib.get("ry"), rx)
        if rx <= 0 and ry > 0:
            rx = ry
        rx = min(rx, w / 2.0)
        ry = min(ry, h / 2.0)
        if rx <= 0 or ry <= 0:
            return f"M{fmt(x)},{fmt(y)} h{fmt(w)} v{fmt(h)} h{fmt(-w)} Z"
        return (
            f"M{fmt(x + rx)},{fmt(y)} "
            f"H{fmt(x + w - rx)} "
            f"A{fmt(rx)},{fmt(ry)} 0 0,1 {fmt(x + w)},{fmt(y + ry)} "
            f"V{fmt(y + h - ry)} "
            f"A{fmt(rx)},{fmt(ry)} 0 0,1 {fmt(x + w - rx)},{fmt(y + h)} "
            f"H{fmt(x + rx)} "
            f"A{fmt(rx)},{fmt(ry)} 0 0,1 {fmt(x)},{fmt(y + h - ry)} "
            f"V{fmt(y + ry)} "
            f"A{fmt(rx)},{fmt(ry)} 0 0,1 {fmt(x + rx)},{fmt(y)} Z"
        )
    if tag in ("polyline", "polygon"):
        pts_raw = (elem.attrib.get("points") or "").strip()
        nums = re.findall(r'[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?', pts_raw)
        if len(nums) < 4:
            return None
        pairs = [(float(nums[i]), float(nums[i + 1])) for i in range(0, len(nums) - 1, 2)]
        segs = [f"M{fmt(pairs[0][0])},{fmt(pairs[0][1])}"] + [f"L{fmt(px)},{fmt(py)}" for px, py in pairs[1:]]
        if tag == "polygon":
            segs.append("Z")
        return " ".join(segs)
    return None

def sanitize_path_data(d: str):
    d = re.sub(r'\s+', ' ', d).strip()
    if not d or len(d) > 16000:
        return None
    if re.search(r'[^0-9eE.,+\-\sMmLlHhVvCcSsQqTtAaZz]', d):
        return None
    return d

def svg_to_vector_xml(
    svg_path: Path,
    default_mode: str = "stroke",
    default_stroke_width: float = 1.6,
    override_stroke_width=None,
):
    try:
        root = ET.parse(svg_path).getroot()
    except Exception:
        return None

    vb = root.attrib.get("viewBox")
    if vb:
        parts = [float(x) for x in re.findall(r'[+-]?(?:\d+\.?\d*|\.\d+)', vb)]
        if len(parts) == 4 and parts[2] > 0 and parts[3] > 0:
            vx, vy, vw, vh = parts
        else:
            vx, vy, vw, vh = 0.0, 0.0, 24.0, 24.0
    else:
        vx, vy = 0.0, 0.0
        vw = num(root.attrib.get("width"), 24.0)
        vh = num(root.attrib.get("height"), 24.0)
        if vw <= 0 or vh <= 0:
            vw, vh = 24.0, 24.0

    css = parse_css_styles(root)
    path_xml_lines = []

    def walk(node: ET.Element, parent_props: dict) -> bool:
        tag = node.tag.split("}")[-1]
        if tag in ("defs", "style", "title", "desc", "metadata", "clipPath", "mask"):
            return True
        if node.attrib.get("transform"):
            return False

        props = dict(parent_props)
        for c in node.attrib.get("class", "").split():
            if c in css:
                props.update(css[c])
        for attr in ("fill", "stroke", "stroke-width", "opacity", "display"):
            if attr in node.attrib:
                props[attr] = node.attrib[attr]
        props.update(parse_inline_style(node.attrib.get("style")))

        if props.get("display", "").lower() == "none" or props.get("opacity") == "0":
            return True

        if tag in ("path", "line", "circle", "ellipse", "rect", "polyline", "polygon"):
            raw_d = elem_to_path_data(node)
            d = sanitize_path_data(raw_d) if raw_d else None
            if d:
                fill_val = props.get("fill", "").lower()
                stroke_val = props.get("stroke", "").lower()
                if fill_val and not stroke_val:
                    has_fill = fill_val not in ("none", "transparent")
                    has_stroke = False
                elif stroke_val and not fill_val:
                    has_stroke = stroke_val not in ("none", "transparent")
                    has_fill = False
                elif fill_val and stroke_val:
                    has_fill = fill_val not in ("none", "transparent")
                    has_stroke = stroke_val not in ("none", "transparent")
                else:
                    has_fill = (default_mode == "fill")
                    has_stroke = (default_mode == "stroke")

                if not has_fill and not has_stroke:
                    has_fill = (default_mode == "fill")
                    has_stroke = (default_mode == "stroke")

                attrs = [f'android:pathData="{d}"']
                if has_fill:
                    attrs.append('android:fillColor="#FFFFFFFF"')
                if has_stroke:
                    sw = override_stroke_width if override_stroke_width is not None else num(props.get("stroke-width"), default_stroke_width)
                    if sw <= 0:
                        sw = default_stroke_width
                    attrs.append('android:strokeColor="#FFFFFFFF"')
                    attrs.append(f'android:strokeWidth="{fmt(sw)}"')
                    attrs.append('android:strokeLineCap="round"')
                    attrs.append('android:strokeLineJoin="round"')
                path_xml_lines.append("    <path " + " ".join(attrs) + " />")
            return True

        for child in node:
            if not walk(child, props):
                return False
        return True

    if not walk(root, {}) or not path_xml_lines:
        return None

    tx = f' android:translateX="{fmt(-vx)}"' if abs(vx) > 1e-3 else ""
    ty = f' android:translateY="{fmt(-vy)}"' if abs(vy) > 1e-3 else ""
    if tx or ty:
        inner = f"    <group{tx}{ty}>\n" + "\n".join("    " + l for l in path_xml_lines) + "\n    </group>"
    else:
        inner = "\n".join(path_xml_lines)

    return (
        '<?xml version="1.0" encoding="utf-8"?>\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="48dp"\n'
        '    android:height="48dp"\n'
        f'    android:viewportWidth="{fmt(vw)}"\n'
        f'    android:viewportHeight="{fmt(vh)}">\n'
        f'{inner}\n'
        '</vector>\n'
    )

# ---------------------------------------------------------------------------
# 3. Curated Category Icons from Pixelarticons (MIT) & Lucide (ISC)
# ---------------------------------------------------------------------------
CATEGORY_ICONS = {
    "phone":      (["device-phone", "phone", "call"], ["phone"]),
    "message":    (["message-text", "message", "chat"], ["message-square"]),
    "chat":       (["chat", "message-dots", "message-text"], ["message-circle"]),
    "camera":     (["camera", "camera-alt"], ["camera"]),
    "maps":       (["pin", "map", "gps"], ["map-pin"]),
    "browser":    (["globe", "earth", "world"], ["globe"]),
    "mail":       (["mail", "inbox"], ["mail"]),
    "calendar":   (["calendar", "calendar-today"], ["calendar"]),
    "clock":      (["clock", "alarm", "hourglass"], ["clock"]),
    "contacts":   (["contact", "user", "users"], ["user", "users"]),
    "calculator": (["calculator"], ["calculator"]),
    "music":      (["music", "headphones", "volume-2"], ["music", "headphones"]),
    "video":      (["play", "video", "movie"], ["play", "tv"]),
    "gallery":    (["image", "image-gallery", "picture"], ["image"]),
    "todo":       (["checkbox-on", "check-box", "check", "list-box"], ["square-check", "check-square", "list-todo"]),
    "notes":      (["notes", "note", "edit-box", "article"], ["notebook-pen", "file-text"]),
    "trash":      (["trash", "trash-alt"], ["trash-2", "trash"]),
    "files":      (["folder", "file"], ["folder"]),
    "settings":   (["sliders", "sliders-2", "cog", "wrench"], ["settings", "sliders-horizontal"]),
    "store":      (["shopping-bag", "cart", "store"], ["shopping-bag"]),
    "bank":       (["buildings", "coin", "credit-card"], ["landmark"]),
    "pay":        (["credit-card", "wallet", "coin"], ["wallet", "credit-card"]),
    "weather":    (["sun", "cloud-sun", "cloud"], ["sun", "cloud-sun"]),
    "cloud":      (["cloud", "cloud-upload"], ["cloud"]),
    "book":       (["book-open", "book", "bookmark"], ["book-open"]),
    "code":       (["terminal", "code", "git-branch"], ["terminal", "code"]),
    "game":       (["gamepad", "dice", "trophy"], ["gamepad-2"]),
    "health":     (["heart", "human-run", "moon"], ["heart", "activity"]),
    "shield":     (["shield", "shield-off"], ["shield"]),
    "lock":       (["lock", "key"], ["lock", "key-round"]),
    "train":      (["bus", "train", "car"], ["train-front", "bus"]),
    "food":       (["coffee", "cake", "pizza"], ["utensils", "coffee"]),
    "news":       (["article", "newspaper", "rss"], ["newspaper"]),
    "mic":        (["mic", "radio-signal", "headset"], ["mic", "podcast"]),
    "compass":    (["compass", "gps"], ["compass"]),
    "search":     (["search", "zoom-in"], ["search"]),
    "download":   (["download", "arrow-down-box"], ["download"]),
    "sync":       (["sync", "reload", "repeat"], ["refresh-cw"]),
    "social":     (["at", "hash", "users"], ["at-sign", "hash"]),
    "star":       (["star", "trophy"], ["star"]),
    "bolt":       (["zap", "battery-charging", "lightbulb"], ["zap"]),
    "home":       (["home"], ["house", "home"]),
    "grid":       (["grid", "layout"], ["layout-grid"]),
    "spark":      (["sparkles", "sparkle", "android"], ["sparkles"]),
}

ARCTICONS_PRIORITY_DRAWABLES = {
    "phone", "messages", "contacts", "camera", "gallery", "clock", "calculator",
    "calendar", "settings", "files", "files_by_google", "weather", "compass",
    "recorder", "voice_recorder", "google", "google_chrome", "google_maps",
    "google_gmail", "google_drive", "google_photos", "google_keep", "google_docs",
    "google_sheets", "google_slides", "google_calendar", "google_meet",
    "google_play_store", "google_pay", "google_translate", "google_lens",
    "google_authenticator", "google_podcasts", "google_news", "google_fit",
    "google_home", "google_tv", "google_one", "google_gemini", "gemini",
    "youtube", "youtube_music", "youtube_studio", "revanced", "revanced_manager",
    "whatsapp", "whatsapp_business", "telegram", "telegram_x", "signal", "discord",
    "slack", "microsoft_teams", "element", "instagram", "threads", "twitter", "x",
    "facebook", "messenger", "snapchat", "linkedin", "reddit", "pinterest", "quora",
    "mastodon", "bluesky", "tumblr", "skype", "zoom", "truecaller",
    "firefox", "firefox_focus", "brave", "opera", "microsoft_edge", "duckduckgo",
    "vivaldi", "tor_browser", "cromite", "mull", "ironfox", "via",
    "fdroid", "f_droid", "droid_ify", "aurora_store", "obtainium", "syncthing",
    "syncthing_fork", "obsidian", "termux", "github", "gitlab", "bitwarden",
    "keepassdx", "aegis", "2fas_auth", "proton_mail", "proton_vpn", "proton_drive",
    "proton_pass", "proton_calendar", "wireguard", "tailscale", "orbot", "mullvad_vpn",
    "adguard", "blokada", "netguard", "shizuku", "local_send", "localsend",
    "kde_connect", "newpipe", "libretube", "pipepipe", "grayjay", "seal", "ytdlnis",
    "antennapod", "musicolet", "poweramp", "vlc", "mpv", "mx_player", "jellyfin",
    "plex", "stremio", "tachiyomi", "mihon", "kotatsu", "koreader", "readera",
    "librera", "moon_reader", "anki", "ankidroid", "joplin", "standard_notes",
    "markor", "logseq", "notion", "evernote", "onenote", "ticktick", "todoist",
    "tasks", "etar", "breezy_weather", "osmand", "organic_maps", "aves", "immich",
    "snapseed", "lightroom", "canva", "figma", "solid_explorer", "mixplorer",
    "zarchiver", "fx_file_explorer", "cx_file_explorer", "material_files",
    "libretorrent", "flud", "1dm", "macrodroid", "tasker", "k9_mail", "thunderbird",
    "fair_email", "feeder", "inoreader", "wikipedia", "kiwix",
    "open_camera", "gcam", "gboard", "heli_board", "futo_keyboard",
    "ente_auth", "ente_photos", "nextcloud", "dropbox", "onedrive", "mega",
    "phonepe", "paytm", "bhim", "cred", "amazon", "amazon_shopping", "amazon_prime_video",
    "amazon_music", "kindle", "flipkart", "myntra", "meesho", "ajio", "nykaa",
    "swiggy", "zomato", "blinkit", "zepto", "bigbasket", "dominos",
    "irctc", "irctc_rail_connect", "where_is_my_train", "redbus", "abhibus",
    "makemytrip", "goibibo", "ixigo", "uber", "ola", "rapido", "indrive",
    "zerodha_kite", "kite", "coin", "groww", "upstox", "angel_one", "indmoney",
    "yono_sbi", "sbi", "hdfc_bank", "icici_bank", "imobile", "axis_mobile", "kotak",
    "myjio", "jio", "jiosaavn", "jiocinema", "airtel", "airtel_thanks", "vi",
    "digilocker", "umang", "aarogya_setu", "mparivahan", "bookmyshow", "district",
    "hotstar", "disney_plus", "sonyliv", "zee5", "inshorts", "dailyhunt",
    "spotify", "apple_music", "soundcloud", "tidal", "shazam", "audible",
    "netflix", "twitch", "crunchyroll", "imdb", "letterboxd", "goodreads",
    "chatgpt", "claude", "perplexity", "copilot", "deepseek", "character_ai",
    "minecraft", "steam", "chess", "lichess", "roblox", "clash_of_clans",
    "clash_royale", "brawl_stars", "genshin_impact", "pubg", "bgmi",
    "call_of_duty", "among_us", "retroarch", "ppsspp", "dolphin", "duolingo",
    "strava", "nike_run_club", "samsung_health", "mi_fitness", "zepp", "mi_home",
    "mi_remote", "mi_video", "mi_music", "mi_browser", "shareme", "wps_office",
    "microsoft_office", "microsoft_word", "microsoft_excel", "microsoft_outlook",
    "adobe_acrobat", "adobe_scan", "camscanner", "paypal", "wise", "revolut",
    "ebay", "aliexpress", "airbnb", "booking", "tripadvisor",
    "coursera", "udemy", "khan_academy", "wolfram_alpha", "desmos", "photomath",
    "geogebra", "guitar_tuna", "guitartuna", "ultimate_guitar", "metronome",
}

def safe_res_name(prefix: str, raw: str) -> str:
    clean = re.sub(r'[^a-z0-9_]', '_', raw.lower()).strip('_')
    clean = re.sub(r'_+', '_', clean)
    if not clean or clean[0].isdigit():
        clean = "x_" + clean
    return f"{prefix}{clean}"[:90]

def git_sparse_clone(repo_url: str, dest: Path, paths: list) -> bool:
    try:
        subprocess.run(
            ["git", "clone", "--depth=1", "--filter=blob:none", "--sparse", repo_url, str(dest)],
            check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL
        )
        subprocess.run(
            ["git", "-C", str(dest), "sparse-checkout", "set", *paths],
            check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL
        )
        return True
    except Exception as e:
        print(f"  [warn] Sparse clone failed for {repo_url}: {e}")
        return False

def bundle_pixelarticons(tmp: Path) -> int:
    repo = tmp / "pixelarticons"
    if not git_sparse_clone("https://github.com/halfmage/pixelarticons.git", repo, ["svg"]):
        return 0
    svg_dir = repo / "svg"
    if not svg_dir.exists():
        return 0
    count = 0
    for cat_id, (px_cands, _) in CATEGORY_ICONS.items():
        for name in px_cands:
            svg_file = svg_dir / f"{name}.svg"
            if svg_file.exists():
                xml = svg_to_vector_xml(svg_file, default_mode="fill")
                if xml:
                    (RES_DRAWABLE / f"ic_px_{cat_id}.xml").write_text(xml, encoding="utf-8")
                    count += 1
                    break
    print(f"Bundled {count}/{len(CATEGORY_ICONS)} Pixelarticons category vectors.")
    return count

def bundle_lucide(tmp: Path) -> int:
    repo = tmp / "lucide"
    if not git_sparse_clone("https://github.com/lucide-icons/lucide.git", repo, ["icons"]):
        return 0
    svg_dir = repo / "icons"
    if not svg_dir.exists():
        return 0
    count = 0
    for cat_id, (_, lu_cands) in CATEGORY_ICONS.items():
        for name in lu_cands:
            svg_file = svg_dir / f"{name}.svg"
            if svg_file.exists():
                xml = svg_to_vector_xml(svg_file, default_mode="stroke", override_stroke_width=1.75)
                if xml:
                    (RES_DRAWABLE / f"ic_lu_{cat_id}.xml").write_text(xml, encoding="utf-8")
                    count += 1
                    break
    print(f"Bundled {count}/{len(CATEGORY_ICONS)} Lucide category vectors.")
    return count

def bundle_arcticons(tmp: Path) -> int:
    repo = tmp / "arcticons"
    if not git_sparse_clone(
        "https://github.com/Arcticons-Team/Arcticons.git",
        repo,
        ["icons/white", "app/src/main/res/xml", "app/src/main/assets", "generated", "other"]
    ):
        return 0

    icons_dir = repo / "icons/white"
    if not icons_dir.exists():
        print("  [warn] Arcticons icons/white not found")
        return 0

    appfilter_candidates = [
        repo / "app/src/main/res/xml/appfilter.xml",
        repo / "app/src/main/assets/appfilter.xml",
        repo / "generated/appfilter.xml",
        repo / "other/appfilter.xml",
    ]
    appfilter_path = next((p for p in appfilter_candidates if p.exists()), None)
    if appfilter_path is None:
        found = list(repo.rglob("appfilter.xml"))
        appfilter_path = found[0] if found else None

    if appfilter_path is None:
        print("  [warn] Arcticons appfilter.xml not found")
        return 0

    pkg_to_drawable = {}
    try:
        tree = ET.parse(appfilter_path)
        for elem in tree.getroot().iter():
            tag = elem.tag.split("}")[-1]
            if tag == "item":
                comp = elem.attrib.get("component", "")
                draw = elem.attrib.get("drawable", "").strip()
                if not draw or "{" not in comp or "/" not in comp:
                    continue
                inner = comp[comp.index("{") + 1 : comp.rindex("}")]
                pkg = inner.split("/", 1)[0].strip()
                if pkg and pkg not in pkg_to_drawable:
                    pkg_to_drawable[pkg] = draw
    except Exception as e:
        print(f"  [warn] Failed to parse appfilter.xml: {e}")
        return 0

    available_svgs = {p.stem: p for p in icons_dir.glob("*.svg")}

    popular_pkg_keywords = (
        "com.google.", "com.whatsapp", "com.instagram", "com.spotify",
        "com.miui.", "com.xiaomi.", "com.android.", "org.mozilla.",
        "com.brave.", "org.telegram", "com.discord", "com.github.",
        "com.termux", "md.obsidian", "com.phonepe", "net.one97.paytm",
        "com.amazon.", "com.flipkart.", "in.swiggy.", "com.application.zomato",
        "com.ubercab", "com.olacabs", "com.rapido.", "com.zerodha.",
        "com.nextbillion.groww", "cris.org.in.prs.ima", "in.redbus.",
        "com.dreamplug.androidapp", "in.org.npci.upiapp", "com.netflix.",
        "com.mojang.", "org.fdroid.", "com.aurora.", "com.github.catfriend1.syncthingandroid",
        "com.x8bit.bitwarden", "com.wireguard.", "com.tailscale.", "ch.protonmail.",
        "org.videolan.vlc", "org.schabi.newpipe", "com.ichi2.anki", "com.duolingo",
        "com.openai.", "com.anthropic.", "ai.perplexity.", "com.microsoft.",
        "com.reddit.", "com.twitter.", "com.linkedin.", "com.snapchat.",
        "com.zhiliaoapp.", "com.truecaller", "com.jio.", "com.myairtelapp",
        "com.sbi.", "com.snapwork.hdfc", "com.csam.icici.", "com.axis.mobile",
    )

    chosen_drawables = set()
    for name in ARCTICONS_PRIORITY_DRAWABLES:
        if name in available_svgs:
            chosen_drawables.add(name)

    for pkg, draw in pkg_to_drawable.items():
        if len(chosen_drawables) >= 650:
            break
        if draw in available_svgs and any(pkg.startswith(k) for k in popular_pkg_keywords):
            chosen_drawables.add(draw)

    converted_res = {}
    for draw in sorted(chosen_drawables):
        svg_file = available_svgs.get(draw)
        if not svg_file:
            continue
        xml = svg_to_vector_xml(svg_file, default_mode="stroke", default_stroke_width=2.2, override_stroke_width=2.35)
        if xml:
            res_name = safe_res_name("ic_arc_", draw)
            (RES_DRAWABLE / f"{res_name}.xml").write_text(xml, encoding="utf-8")
            converted_res[draw] = res_name

    bundled_pkg_map = {}
    for pkg, draw in pkg_to_drawable.items():
        res_name = converted_res.get(draw)
        if res_name:
            bundled_pkg_map[pkg] = res_name

    bundled_list = sorted(converted_res.values())
    ASSETS_DIR.mkdir(parents=True, exist_ok=True)
    (ASSETS_DIR / "bundled_arcticons_map.json").write_text(
        json.dumps({"packages": bundled_pkg_map, "drawables": bundled_list}, separators=(",", ":")),
        encoding="utf-8"
    )
    print(f"Bundled {len(converted_res)} Arcticons vectors covering {len(bundled_pkg_map)} Android packages.")
    return len(converted_res)

def main():
    RES_DRAWABLE.mkdir(parents=True, exist_ok=True)
    ASSETS_DIR.mkdir(parents=True, exist_ok=True)

    for pattern in ("ic_arc_*.xml", "ic_px_*.xml", "ic_lu_*.xml"):
        for old in RES_DRAWABLE.glob(pattern):
            old.unlink()

    print("=== Bundling Open-Source Studio Fonts ===")
    fetch_fonts()

    with tempfile.TemporaryDirectory(prefix="minimalshell_assets_") as td:
        tmp = Path(td)
        print("=== Bundling Pixelarticons (MIT) ===")
        bundle_pixelarticons(tmp)
        print("=== Bundling Lucide Icons (ISC) ===")
        bundle_lucide(tmp)
        print("=== Bundling Curated Arcticons (CC BY-SA 4.0) ===")
        bundle_arcticons(tmp)

    print("=== Asset bundling complete ===")

if __name__ == "__main__":
    main()
