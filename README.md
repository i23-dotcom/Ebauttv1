# Ebauts Tv

A minimal Android IPTV-style player app scaffold, built with Kotlin and
Media3 ExoPlayer (handles HLS/.m3u8 playback, adaptive bitrate, and
play/pause/seek controls out of the box).

## Structure

```
app/src/main/java/com/ebauts/tv/
  HomeActivity.kt      - landing screen: Watch Now / Search / Planner tabs,
                         a live preview box of your last-tuned channel, and
                         a dropdown ("Go to Live TV", "My Recordings",
                         "Audio Channels") alongside a channel-groups panel
  Channel.kt           - data model for a playlist entry
  M3uParser.kt         - parses #EXTM3U / #EXTINF playlists into Channel objects
  ChannelAdapter.kt    - RecyclerView adapter for the channel grid
  LiveTvActivity.kt    - loads a playlist and shows the numbered channel grid
  PlayerActivity.kt    - plays a selected stream with ExoPlayer

  PlaylistRepository.kt - persists the user's chosen playlist source + VPN
                          requirement toggle (SharedPreferences)
  PlaylistLoader.kt    - loads a playlist from an http(s) URL or local file path
  SettingsActivity.kt  - screen where the user enters/saves their playlist URL
                         and configures the VPN requirement
  VpnStatusHelper.kt   - reads whether a VPN is currently active on the
                         device, and links out to Android's VPN settings

  BrowserActivity.kt   - in-app browser (Android's Chromium-based WebView)
                         with an address bar, back/forward/reload, and
                         load progress

  StreamRecorder.kt    - records the currently playing stream to the phone's
                         storage (see "Recording" below)
  RecordingsRepository.kt - lists whatever has been saved to Movies/EbautsTv
  RecordingAdapter.kt  - RecyclerView adapter for the recordings list
  RecordingsActivity.kt - screen that lists saved recordings and plays one
                         back on tap

app/src/main/assets/sample_playlist.m3u8
  - a bundled sample playlist using public, freely licensed test streams
    (Apple's HLS test stream, Big Buck Bunny, Sintel, Tears of Steel),
    used as the fallback when no playlist source has been configured yet.

user-playlists/
  - NOT bundled into the app or loaded automatically. A place to keep your
    own .m3u/.m3u8 files (e.g. My_tv.m3u) so they travel with the project.
    Load one at runtime via Settings > "Browse for a playlist file..." -
    see "Using your own playlist" below.
```

## Browser

The "Search" tab on the Home screen opens `BrowserActivity`, a simple
in-app browser built on Android's `WebView` — which is Chromium under the
hood, the same engine Chrome uses. It supports typing a URL or a search
term, back/forward/reload, and shows a load progress bar. The system
Back button navigates within page history before closing the screen.

## VPN

In Settings, the user can toggle "Require VPN before streaming." When on,
`LiveTvActivity` checks `VpnStatusHelper.isVpnActive()` before opening the
player; if no VPN is active it shows a dialog linking to Android's own VPN
settings so the user can connect a VPN of their choice.

This only reads the device's current network state via
`ConnectivityManager` and links out to system settings — the app does not
implement, embed, or bundle a VPN tunnel itself, and it has no ability to
control other apps or the device as a whole. If you want the app to
actually route its own traffic through a specific VPN/proxy endpoint (as
opposed to just checking whether one is connected), that's a separate,
larger feature (Android's `VpnService` API) and would need a VPN
server/provider on the other end — let me know if you want to go there.

## Playback controls

`PlayerActivity` shows two always-visible custom controls (rather than the
tap-to-reveal default player controller):

- **Bottom-center: rewind (-10s) and play/pause.** Play/pause just toggles
  `playWhenReady`; the icon updates on its own if playback pauses for
  another reason (e.g. rebuffering). Rewind calls ExoPlayer's built-in
  `seekBack()`.
- **Top-right: record**, covered above.

**Rewind range:** this seeks within whatever live window the stream's own
source is currently holding, not an unlimited DVR back to when you first
tuned in. Most live HLS sources keep a rolling window of the last several
segments - commonly tens of seconds up to a few minutes depending on the
provider - and rewind only works within that. If a channel hasn't buffered
enough yet, the app shows a short message instead of silently doing
nothing.

## Recording

`PlayerActivity` has a record button (top-right, over the video). Tapping
it starts `StreamRecorder`, which opens its own connection to the same
stream URL and copies the raw bytes to a file as they arrive, independent
of the ExoPlayer instance showing it on screen. A red "REC 00:00" timer
appears while it's running; tapping the button again (or leaving the
screen) stops it and shows where the file was saved. "My Recordings" on
the Home screen's dropdown opens `RecordingsActivity`, which lists
everything saved and plays one back on tap.

**Where files go:** on Android 10+ recordings are written through
MediaStore into the public `Movies/EbautsTv` folder, so they also show up
in the phone's own Gallery/Files apps — no permission prompt needed. On
Android 9 and below they're written directly to that same public folder,
which needs the `WRITE_EXTERNAL_STORAGE` permission (the app requests it
the first time you tap record).

**What it can and can't record:** this is a direct byte copy of the
stream URL, not a re-encode or a segment-stitcher. It works well for the
continuous MPEG-TS/MP4 stream URLs many IPTV playlists use directly. It
does **not** stitch a segmented HLS (`.m3u8`) source into one playable
file — for an `.m3u8` URL it only saves the manifest/segment bytes
returned at that address, not a joined recording you could play back
start-to-finish. Properly recording HLS would mean parsing the playlist
and downloading/concatenating each media segment as the live window
advances (Media3's `HlsDownloader` is the supported building block for
that) — a bigger feature; ask if you want it built out.

## Screen flow

`HomeActivity` (the launcher) shows a top tab row and a dropdown under
"Watch Now". The dropdown has two panels side by side: a menu on the left
("Go to Live TV", "My Recordings", "Audio Channels") and the playlist's
channel groups on the right ("All Channels" plus one row per distinct
`group-title` found in your playlist - see `Channel.group` /
`M3uParser.kt`). Tapping a group opens `LiveTvActivity` filtered to just
that group; tapping "Go to Live TV" or "All Channels" opens the full grid.

A dashed-outline box top-right on the Home screen shows a small, muted
live preview of whatever channel you last tuned (persisted via
`PlaylistRepository.saveLastChannel`), or a placeholder if you haven't
tuned one yet.

Picking a channel in `LiveTvActivity` opens `PlayerActivity`. The gear
icon on the Live TV screen opens `SettingsActivity` to configure your
playlist source. "Search", "Planner", and "Audio Channels" are
placeholder tabs/items you can build out further.

## Using your own playlist

Tap the settings (gear) icon on the main screen, then either:

- **Type a URL** to a `.m3u`/`.m3u8` playlist you're authorized to use, or
- **Tap "Browse for a playlist file..."** to pick a `.m3u`/`.m3u8` file
  already on your device (this opens Android's own file picker via the
  Storage Access Framework — no storage permission needed, and it works
  for a file you've copied over from `user-playlists/` or anywhere else).

Then tap Save. The app fetches and parses your chosen source the next
time the channel list loads.

If nothing has been configured yet, the app falls back to the bundled
`sample_playlist.m3u8`. Tap "Use sample playlist" in Settings at any time
to clear your configured source and go back to the bundled sample.

The app only knows how to parse M3U/M3U8 structure and play whatever URL
or file it's given — it doesn't ship, discover, bundle, or auto-load any
third-party channel sources itself. Whatever you point it at is on you to
have the rights/authorization to stream.

## Favorites & search

- Tap the star icon on any channel row in the Live TV grid to
  favorite/unfavorite it (persisted on-device via `PlaylistRepository`).
- "★ Favorites" on the Home screen's channel-groups panel opens Live TV
  filtered to just your favorited channels.
- The Live TV screen has a search box at the top to filter the current
  grid by channel name.

## Building

Open this folder in Android Studio (Giraffe or newer), let Gradle sync,
then Run on a device or emulator. Requires:

- Android Studio with Kotlin plugin
- Android SDK 34
- minSdk 21 (Android 5.0+)

### Building an APK with GitHub (no local Android Studio needed)

This repo includes two GitHub Actions workflows under `.github/workflows/`
that build the APK in the cloud:

- **`build-apk.yml`** — runs on every push to `main`. Builds a debug APK
  and uploads it as a workflow artifact (find it under the Actions tab →
  the run → "Artifacts"; requires being logged into GitHub to download).
- **`release-apk.yml`** — runs when you push a version tag, and attaches
  the built APK to a public GitHub Release with a direct download link
  (no login needed to download).

To use it:

1. Push this project to a GitHub repo (create one, then
   `git init && git add -A && git commit -m "init" && git remote add origin <your-repo-url> && git push -u origin main`).
2. GitHub Actions builds automatically — check the **Actions** tab for
   progress and the resulting APK.
3. For a shareable public download link, tag a release:
   `git tag v1.0 && git push origin v1.0`, then grab the APK from your
   repo's **Releases** page once the workflow finishes.

Note: this produces a **debug-signed** APK (fine for installing on your
own device — you'll need to enable "install unknown apps" for your
browser/file manager). It's not signed for the Play Store; that needs a
release keystore, which is a separate step if you get there.

## Renaming further

App display name lives in `app/src/main/res/values/strings.xml`
(`app_name`). Package name / applicationId is `com.ebauts.tv`, set in
`app/build.gradle` and matching the folder structure under
`app/src/main/java/com/ebauts/tv/`.
