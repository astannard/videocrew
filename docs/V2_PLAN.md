# VideoCrew version 2 plan

Status: planning. Started 27 December 2026.

Version 1 ships first. Nothing on this branch goes into a version 1 release.

## Keeping up with version 1

Version 1 is tagged `v1.0.3` (27 December 2026) and is already merged into this branch. Fix version 1
bugs on `master`, then merge `master` into `version-2`.

**Tidy up first:** the Google Drive screens are gone, but about 1,500 lines of Drive code remain
(`GoogleDrive*.kt`, plus parts of `ScenesViewModel` and `SettingsViewModel`). Remove them before adding
features. Keep the `drive*` fields on saved scenes and projects until old data has been checked.

## What version 2 adds

| Order | Feature | Why in this order |
| --- | --- | --- |
| 1 | Camera positioning guide | Helps everyone who films alone, needs no extra hardware, and its face detection is reused later |
| 2 | Searchable style gallery | Builds on styles that already exist |
| 3 | Gimbal control | Depends on hardware, and full motor control has no official Android route |

## 1. Camera positioning guide

**Goal:** someone filming alone can set the phone at the right height, distance and angle without a
second person.

**What exists:** `FramingGridOverlay` in `TeleprompterScreen.kt` draws thirds and a fixed dashed
eyeline at one third from the top. It does not know where the person's eyes are.

**What to build**
- A recommended eyeline for each shot size: wide, medium and close. Start at one third from the top
  and tune it on real footage.
- A live check of where the eyes are, with one plain instruction at a time: "Raise the phone",
  "Step back", "Move left", "Level the phone", then "You're set".
- Phone tilt from the motion sensor, so it can say when the phone is looking up or down at the person.
- Where to look: at the lens by default, or just left or right of it for an interview look.
- "Match last shot": show the previous take's eye height and head size, so cuts line up.
- The same instruction on the watch, because the phone screen may be out of view.

**How**
- `domain/FramingGuide.kt`: pure Kotlin. Takes eye position, face size, tilt and shot size, and
  returns one instruction. Unit tested without a phone.
- `camera/FaceFramingAnalyzer.kt`: ML Kit face detection, on the phone. This is a new dependency.
- `TeleprompterCameraController.kt` already runs one `ImageAnalysis` stream at 320x240 for the watch
  preview. Share that stream instead of adding another, as some phones can't run the current three
  together.
- Stop the analysis once recording starts, unless gimbal tracking needs it.
- Store the target eyeline and framing per shot on `Scene`, as optional fields so old scenes load.

**Done when**
- A new user gets to "You're set" alone on three different phones.
- Two shots matched with the guide cut together without the eyes visibly jumping.
- Recording still works on phones that can't run the analysis stream.
- No image leaves the phone.

## 2. Searchable style gallery

**Goal:** type "bold red" or "clean and minimal" and pick a look from pictures, not settings.

**What exists:** 5 hook title looks, 8 colour schemes, 6 fonts and 3 caption styles, spread across
separate controls.

**What to build**
- One gallery of complete styles. Each sets title look, colours, font, entrance, exit and captions
  together.
- Search over name, description and tags, including everyday words: "loud", "calm", "teacher",
  "exam", "neon". It works offline.
- Filters: 3D, behind you, minimal, captions, light, dark.
- Previews that use the person's own title, and a frame from their own video when there is one.
- Favourites, recently used, and "Save my current look".
- Enough styles to be worth searching. Five is too few; aim for about 24 at launch.

**How**
- `domain/StyleCatalog.kt`: wraps the existing presets with tags. Keep the current keys, because
  saved projects store them.
- `domain/StyleSearch.kt`: scores matches and handles synonyms and small typos. Unit tested.
- `ui/scenes/StyleGalleryScreen.kt`: a grid that reuses `HookTitleRenderer.renderBitmap`. Render
  small previews and cache them, as full 1080x1920 renders would make scrolling slow.

**Done when**
- Ten everyday searches each show a sensible style in the first row.
- Applying a style changes the preview, and undo restores the previous look.
- Projects saved in version 1 open looking the same.

## 3. Gimbal control

**The constraint:** `PRODUCT_AND_MONETIZATION_ROADMAP.md` ruled out motor control as a paid feature.
DJI has no official Android SDK for its phone gimbals, so it relies on an unofficial protocol that a
firmware update can break. `DJI_GIMBAL_CONTROL_PLAN.md` has the technical detail.

**Target model:** DJI Osmo Mobile 6, which is the one Andy owns.

**Access:** all gimbal features, stages A and B, sit behind one switch: Settings > Experimental >
Gimbal control.
- Only Pro users can turn it on. It is off by default.
- Free users see the row with a Pro label. Tapping it opens the subscribe screen.
- Turning it on shows a short notice: it's experimental, it's tested on the Osmo Mobile 6, and a
  gimbal update may break it.
- With the switch off, the app shows no gimbal controls, ignores the gimbal's buttons and doesn't ask
  for the Bluetooth scan permission.
- If Pro ends, gimbal control turns off, but never in the middle of a take: it waits until recording
  stops. The choice is remembered if they subscribe again.
- In code: `gimbalExperimentalEnabled` in `TeleprompterSettings`, default `false`. One function decides
  whether gimbal control is active, from the switch and the Pro check together, and everything uses it.

**Stage A: buttons and zoom. Ship this in 2.0, behind the switch.**
- Start, stop and next shot from the gimbal handle or a Bluetooth remote, using standard Android key
  events. Nothing handles these yet.
- On the Osmo Mobile 6, a public write-up reports these key events once the gimbal is paired with the
  phone. Check them on the real gimbal first:
  - red button: `KEYCODE_VOLUME_UP` (start and stop)
  - side wheel: `KEYCODE_ZOOM_IN` and `KEYCODE_ZOOM_OUT` (VideoCrew's existing smooth zoom)
- The joystick, M button and trigger do not arrive as key events, so they wait for stage B.
- A "test your button" screen.
- A guide to gimbals with their own tracking module, which follow the person whichever camera app is
  open.

**Stage B: motor control, behind the same switch.**
- Pan and tilt first, then follow my face, on the Osmo Mobile 6.
- The write-up reports that speed command `0x04/0x0C`, written to `FFF5`, turns the Osmo Mobile 6.
  Its checksums match the ones in `DJI_GIMBAL_CONTROL_PLAN.md`.
- The gimbal was not seen to report its angle. So "pan 20 degrees" and automatic recentring can't be
  relied on yet. Following a face can still work, because the camera shows where the face is.
- The write-up covers one gimbal, names no firmware version and shows no licence. Use it as a
  reference and write our own code. Source: https://github.com/BlushTTV/om6-ble-protocol
- Reuses the face detection from the positioning guide.
- Not advertised as a reason to subscribe while it's experimental.
- Always stops the motors when recording ends, the app closes or the connection drops.
- Build the simulator first, so most of it can be tested without a gimbal.

**Done when**
- A free user can't turn the switch on, and nothing about the gimbal runs while it's off.
- Stage A: start, stop and zoom work from the Osmo Mobile 6, and start and stop from one other remote.
- Stage B: 20 takes in a row with no runaway movement, and a lost connection stops the gimbal.

## Release order

1. **2.0:** positioning guide, style gallery and gimbal stage A.
2. **2.1:** gimbal stage B, if stage A gets used.

Before 2.0, update the Play listing, privacy policy and data safety answers for face detection.
Stage B also needs the Bluetooth scan permission.

## Decided

- The camera positioning guide is free for everyone (27 December 2026).
- Gimbal: DJI Osmo Mobile 6 first (27 December 2026).
- Gimbal control is an experimental switch that only Pro users can turn on (27 December 2026).

## Decisions needed

- Is the style gallery free or Pro? Suggested: Pro, with a few free styles.
