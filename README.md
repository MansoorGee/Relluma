# Relluma: Save & Discover

> **Rediscover what matters.**

## Play Store listing

| Field | Text |
|---|---|
| App name | Relluma |
| App ID | com.mmstudio.relluma |
| Store icon | store-assets/relluma-play-store-512.png |
| App title | Relluma: Save & Discover |
| Short description | Save links, reels, videos, photos and notes. Find them anytime. |
| Tagline | Rediscover what matters. |
| Category | Productivity |

Android app (Kotlin + Jetpack Compose) that collects the links, notes, photos and videos you send yourself on WhatsApp, and makes them searchable, taggable and sortable.

## Build the APK

1. Install **Android Studio** (Ladybug 2024.2 or newer).
2. **File → Open** and choose this project folder. Wait for the Gradle sync to finish. It downloads the Android SDK pieces the first time.
3. **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.
4. The APK appears at `app/build/outputs/apk/debug/Relluma-debug.apk`. Copy it to your phone and install it, or press ▶ Run with your phone connected over USB.

For the Play Store, use **Build → Generate Signed App Bundle / APK** and choose a release key.

## Getting your stuff in

| Way | How |
|---|---|
| **Import the whole chat** | WhatsApp → your chat → ⋮ → More → **Export chat** → choose **Save to Relluma**. Or save the .txt/.zip and use Add → *Import WhatsApp chat export*. Re-importing later adds only new messages. |
| **Share directly** | In Instagram, YouTube, Facebook, Chrome… tap **Share → Save to Relluma**. The date and time are saved too. |
| **Auto-capture** | Settings → *Allow notification access*. Saves links from incoming WhatsApp messages (optionally only from chats you name). Messages you send yourself don't trigger notifications, so use Share for those. |
| **Manual** | Tap **Add** and paste a link or type a note. |

## Features

- Each item shows the date and time it was shared or saved (from WhatsApp for imports)
- List view, or a grid with 3 or 4 columns (top-bar icon)
- Sort by newest, oldest, title A→Z / Z→A, or tag (with section headers)
- Search across titles, captions, notes, tags and links
- Filters for source (Instagram/YouTube/Facebook/TikTok/X/web/images/notes), tag, status, date saved (presets or a custom range) and duplicates
- Link previews with title, thumbnail and caption, fetched in the background
- Edit the title, summary or notes, and tags on any item
- Status: Watch later / Watched / Done
- Reminders to revisit an item (presets, or pick a date and time)
- A daily **Rediscover** card, plus duplicate badges ("Saved ×3") with one-tap cleanup
- Long-press for multi-select: bulk tag, set status, share or delete
- Share any item, or several at once, through the Android share sheet. Images are sent as files.
- Delete one item, a selection, or everything (Settings)
- **Quick tag on share**: after "Save to Relluma", a popup offers your most-used tags, a new tag, a note and "Watch later". It closes by itself after 8 seconds if you don't touch it; the item is already saved
- **Pin and favourites**: pin items to a "Pinned" section at the top of Home; star favourites and filter by them (long-press menu, item page, or bulk via selection)
- **Voice search**: the mic in the search box
- **Collections**: boards like "Edinburgh trip" (folder icon on Home). 2x2 covers from the newest items; add items from the long-press menu, multi-select or the item page; one item can be in several collections; deleting a collection keeps its items
- **Watch-later queue**: the "Watch later (n)" chip on Home plays through those items oldest first. Open takes you to the app; when you come back it's marked as watched (with Undo). Skip, Previous, Mark watched and Remove from queue are there too
- **Home-screen widget**: long-press your home screen → Widgets → Relluma. Paste link (saves what you copied), Search, today's Rediscover pick and your four newest saves; tap one to open it
- **Automatic backup** (Settings): daily or weekly backup file into a folder you pick (keeps the newest 4), plus Android's own Google backup of items, tags, collections and settings
- **Welcome guide**: three steps on first launch (import from WhatsApp, save from any app, find it again); replay it from Settings → About
- **Languages**: English, Arabic (العربية) and Urdu (اردو), with right-to-left layout. Follows the phone's language, or pick one in Settings → Language. Translations live in `app/src/main/assets/i18n/ar.json` and `ur.json` (English text is the key; `{0}` is a placeholder)
- **Privacy policy**: `privacy/index.html`, published with GitHub Pages at https://mansoorgee.github.io/Relluma/privacy/ and linked from Settings → About. Use this address in the Play Console
- **Tags screen** (tag icon on Home, "Manage tags…" in the Tag filter, or Settings): every tag with its item count as a 2-column grid or a list, sorted by most used or A–Z, with search. Create tags (with a colour) before using them, rename, change colour, merge several into one, or delete (items are kept). Tags keep their colour on item pills and in the Tag filter
- **Untagged** filter in the Home Tag menu and on the Tags screen, to find items that still need a tag
- **Backup & Restore** (Settings): one .zip with all items, tags, notes, reminders, thumbnails, photos and settings. Restore merges and skips duplicates; works across phones and App IDs

Everything stays on the phone in a private database. Nothing is uploaded anywhere.

## Project layout

```
app/src/main/java/com/mmstudio/relluma/
  data/       Item model, SQLite database, repository, preferences
  importer/   WhatsApp export parser (Android + iPhone formats), import logic
  preview/    Open Graph / YouTube preview fetching
  share/      "Save to Relluma" share target, share/open helpers
  capture/    WhatsApp notification listener
  reminder/   Alarm scheduling and reminder notifications
  backup/     Backup & Restore (.zip with JSON + files)
  ui/         Compose screens: Home, Detail, Settings, Tags
```
