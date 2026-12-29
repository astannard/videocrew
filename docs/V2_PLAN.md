# VideoCrew version 2 plan

Status: planning. Started 27 December 2026.

Version 1 ships first. Nothing on this branch goes into a version 1 release.

## Keeping up with version 1

Version 1 is tagged `v1.0.3` (27 December 2026) and is already merged into this branch. Fix version 1
bugs on `master`, then merge `master` into `version-2`.

**Google Drive code stays:** the Drive screens are hidden in version 1, but the Drive code
(`GoogleDrive*.kt`, plus parts of `ScenesViewModel` and `SettingsViewModel`) is kept because Drive
will be added back in. Don't remove it, and keep the `drive*` fields on saved scenes and projects.

## What version 2 adds

| Order | Feature | Why in this order |
| --- | --- | --- |
| 1 | Camera positioning guide | Helps everyone who films alone, needs no extra hardware, and its face detection is reused later |
| 2 | Searchable style gallery | Builds on styles that already exist |
| 3 | Layered titles | Reuses the behind-you cut-out the export already makes |
| 4 | Fly-at-camera exit | Small, self-contained title animation |
| 5 | Gimbal control | Depends on hardware, and full motor control has no official Android route |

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

## 2. Searchable style gallery (Pro)

**Goal:** type "bold red" or "calm" and pick a look from pictures, not settings.

**What version 1 has:** 5 hook title looks, 8 colour sets, 6 fonts and 3 caption styles, spread across
a strip of presets and a separate style editor.

**What version 2 has:** 100 styles, 40 colour sets and 30 fonts, in one searchable gallery. All are
defined in `app/src/main/assets/style_catalog.json`:
- 100 styles, 10 in each of: Bold, Minimal, Classroom, Cinematic, Fun, Handwritten, Elegant, Retro,
  Neon and tech, Business. No two share the same font, colours, title style and layout.
- The 8 existing colour sets keep their values, with 32 new ones.
- The 6 system fonts stay, with 24 new ones.
- Tags and everyday synonyms for search. "Posh" finds elegant styles, "70s" finds disco ones.
- Every style uses effects the app can already draw, so no new video effects are needed.

### Screens

**Gallery**, a full screen that replaces the preset strip:
- Search box, a "Your title" box, and a row of categories starting with All and Favourites.
- Two columns of tall previews on a phone and more on a tablet, each showing the person's own title.
- Style name and a favourite star under each preview.
- If nothing matches, suggest four searches instead of showing an empty screen.

**Style detail**, opened by tapping a preview:
- A large preview, on a frame from their own video when there is one.
- Rows to change font, colours, layout, depth and captions. Each font is shown in its own lettering.
- Reset, Save to favourites, and Use this style, which stays in view at the bottom.
- If the person would hide too many of the letters, suggest "In front of you".

**Main title card:** one row with the current style's name, a small preview and "Change style". The
fine controls for outline, shadow and exact colours stay, under "Advanced".

### Pro
- The whole gallery is Pro.
- Free users can browse, search and try styles on their own title. Exporting with one needs Pro. This
  is how 3D titles work in version 1.

### How
- `domain/StyleCatalog.kt`: loads and checks the JSON file.
- `domain/StyleSearch.kt`: scores matches on name, category, tags, colours and font, with synonyms and
  one-letter typos. Unit tested, no Android code.
- `ui/scenes/StyleGalleryScreen.kt` and `StyleDetailScreen.kt`.
- `HookTitleFont` and `HookTitleColorScheme` are fixed lists in code. Extend them to read from the
  catalogue, and keep the existing keys, because saved projects store them.
- `HookTitleFont.typeface()` only knows system fonts. Add loading from `res/font`, on the video export
  path too, or the export will not match the preview.
- Render small previews with `HookTitleRenderer.renderBitmap`, in the background, and keep them in a
  memory cache. Draw only the ones on screen.

### Fonts
- 24 fonts from Google Fonts: 21 under the SIL Open Font License and 3 under Apache 2.0 (Luckiest Guy,
  Permanent Marker, Special Elite). Both allow use in a paid app.
- Ship them inside the app, so they work offline. Latin letters only, they total about 1.3 MB.
- Include each licence text, and list the fonts under Settings > About.
- These files cover English and Western European text. Fall back to Heavy Sans for other alphabets, so
  a title never shows empty boxes.

### Done when
- Twenty everyday searches each show a sensible style in the first row.
- The gallery scrolls smoothly on a mid-range phone.
- The exported video matches the preview for all 30 fonts.
- Reset restores the style as it was, and version 1 projects open looking the same.
- A free user can try any style but can't export with it.

## 3. Layered titles: walk between the words

Today the whole title is either in front of you or behind you. Layered titles let each line choose,
so you can walk between the words.

**Level 1: mixed layers.**
- Each line of the title gets its own **In front** or **Behind you** setting.
- Example: "ARE YOU" sits behind you and "EXAM READY?" floats in front; walking across the frame,
  you pass in front of one line and behind the other.
- Uses the existing per-frame cut-out of the person, applied per line instead of to the whole
  title, so render time barely changes.

**Level 2: text that switches as you pass.**
- A line can start behind you and come in front (or the reverse) at a switch point.
- The switch point is either a set time, or automatic: when your body crosses the middle of that
  line on screen, worked out from the same cut-out.
- This gives the "walk through the words" effect when walking side to side across the frame.
- Needs a short hold or crossfade at the switch, so the line doesn't flicker while an edge of you
  is right on the switch point.

**Editor.** The Hook tab gets a per-line panel: the text, In front / Behind you, and the optional
switch point. The style gallery can include ready-made layered looks, such as "Walk-through".

**Later, not in version 2: real depth.** Text "placed" at a distance in the room, so walking
towards or away from the camera takes you past it. This needs the app to judge how far away you
are in each frame (from your size, or a depth model), would make the behind-you export slower
again, and text fixed to the floor or a wall while the camera moves would also need camera
tracking.

**Done when**
- A two-line title with one line in front and one behind renders correctly as you walk across,
  checked on a real export.
- An automatic switch point changes layer once as you pass, without flicker, checked on a real
  export.
- Existing single-layer titles look exactly as before.

## 4. Fly-at-camera exit

A new exit animation for the opening title: the text flies towards the viewer, growing quickly
and fading as it passes the camera, then disappears.

- Joins the existing exits (Soft Fade, Peel & Drop) as **Fly at Camera**.
- Works with the timed exit and the walk-out exit.
- The text scales up from its normal size, with a slight blur or fade in the last few frames so
  it doesn't just fill the screen with huge letters; 3D styles keep their depth as they grow.
- With a behind-you title, it comes out from behind you as it flies forward, so it passes in front
  of you on its way out.
- Can be offered in the style gallery as part of high-energy looks.

**Done when**
- The exit looks smooth at 30 and 60 fps on a real export, with no hard cut at the end.
- Behind-you titles switch in front of you during the fly-out without a visible jump.

## 5. Gimbal control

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

**Stage B: motor control, behind the same switch.** The first move is a pan left or right with a start
and end point set before filming; `GIMBAL_PAN_PLAN.md` has the detail.
The second is eye framing: the gimbal turns and tilts so the eyes sit where each shot's framing wants
them; `GIMBAL_EYE_FRAMING_PLAN.md` has the detail.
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

1. **2.0:** positioning guide, style gallery, layered titles (levels 1 and 2), the fly-at-camera exit
   and gimbal stage A.
2. **2.1:** gimbal stage B, if stage A gets used.

Before 2.0, update the Play listing, privacy policy and data safety answers for face detection.
Stage B also needs the Bluetooth scan permission.

## Decided

- Google Drive code is kept, not removed: Drive will be added back in (27 December 2026).
- The camera positioning guide is free for everyone (27 December 2026).
- The style gallery is Pro, with 100 styles, more fonts and more colours (27 December 2026).
- Gimbal: DJI Osmo Mobile 6 first (27 December 2026).
- Gimbal control is an experimental switch that only Pro users can turn on (27 December 2026).
- Layered titles (front/behind per line, and switching as you pass) and a fly-at-camera exit are
  version 2 features (29 December 2026).
- No gimbal model is officially supported. Gimbal control is offered as is, mainly for Andy's own use:
  built on an Osmo Mobile 6, other models may work but nothing is guaranteed (27 December 2026).

