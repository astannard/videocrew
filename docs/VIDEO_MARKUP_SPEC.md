# VideoProdPro Markup Language (`VPML v1.1`) Specification

This document defines the script and video-direction markup format accepted by **VideoProdPro** (via `.txt`, `.md`, or `.zip` import). External script-generation services, curriculum pipelines, and LLM prompts can target this specification directly to control teleprompter cues, visual direction icons, automated CameraX zoom cuts, smart silence auto-stop, multi-shot scenes, and target output filenames.

---

## 1. Document Structure

A single VPML file represents **one Scene**. It consists of an optional **metadata header** followed by either:
- **Single-shot body**: spoken script paragraphs interleaved with HTML-like self-closing or paired video tags, **or**
- **Multi-shot body (`VPML v1.1`)**: sequential **`<shot>`** sections inside the same file so one scene file contains all of its shots in order.

All metadata headers and tags are automatically stripped from the spoken teleprompter script so the talent only reads spoken dialogue.

### 1.1 Recommended Header (YAML Frontmatter)

```yaml
---
title: The Binary Addition Trap
topic: AQA/OCR Paper 1 — Binary Addition Rules & Overflow
output: hook-binary-addition.mp4
camera: front
zoom: 1.0x
wpm: 145
---
```

| Field | Required | Default | Description |
| :--- | :--- | :--- | :--- |
| `title` | Optional | Derived from filename | Scene title shown on phone and Wear OS watch. |
| `topic` | Optional | `null` | Subtitle / curriculum topic shown on scene cards. |
| `output` | Optional | Sanitized `title` + `.mp4` | Target filename for Take 1 (e.g. `hook-binary-addition.mp4`). Subsequent takes append ` - Take N.mp4`. Aliases: `target_file`, `target video file`. |
| `camera` | Optional | Current lens | Preferred starting lens: `front` or `rear`. |
| `zoom` | Optional | `1.0x` | Starting camera zoom ratio (clamped to device min/max). |
| `wpm` | Optional | App Settings `targetWordsPerMinute` | Per-scene speaking pace override used for teleprompter scroll speed and silence auto-stop timing. |
| `start` | Optional | `[]` | Optional pre-roll start direction text. |
| `end` | Optional | `[]` | Optional closing direction text. |
| `silence` | Optional | `crop` | Set `silence: keep` (or `crop: false` / `preserve_silence: true`) to keep the full uncropped clip during video assembly — ideal for silent establishing or scene-setting shots. |

### 1.2 Legacy Banner Header (Also Supported)

Existing pipelines using `=== TITLE ===` banners continue to import cleanly without modification:

```text
=== THE BINARY ADDITION TRAP ===
Topic: AQA/OCR Paper 1 — Binary Addition Rules & Overflow
Target Video File: hook-binary-addition.mp4
==================================================
```

### 1.3 Multi-Shot Scenes (`<shot>` Sections — `VPML v1.1`)

A single VPML file represents **one Scene**, which may be subdivided into sequential **`<shot>`** sections. Each `<shot>` acts as an independent recording unit with its own START/END banners, CameraX zoom/lens preset, inline cues/transitions, silence auto-stop timing, and sequential output file.

#### Tag Syntax
```html
<shot id="1" title="Hook" zoom="1.0x" camera="front">
  <dir when="start" icon="camera" tone="warm, reassuring">
    Direct to camera, warm and reassuring tone
  </dir>

  If your child is revising for Computer Science, it’s easy to feel completely out of your depth.

  <look-off role="exit" dir="left" note="Quick knowing glance left on 'depth'" />
</shot>
```

#### `<shot>` Attributes

| Attribute | Required | Default | Description |
| :--- | :--- | :--- | :--- |
| `id` | Optional | 1-based sequence (`1`, `2`, …) | Short shot identifier (e.g. `1`, `2`, `2a`) shown in badges and output filenames. |
| `title` | Optional | `null` | Concise shot title (e.g. `Hook`, `Reassurance`, `Call to Action`). |
| `output` | Optional | Derived from scene `output` | Explicit target `.mp4` filename for this shot. Alias: `file`. |
| `camera` | Optional | Inherited from scene header | Starting camera lens for this shot (`front` or `rear`). |
| `zoom` | Optional | Inherited from scene header | Starting CameraX zoom ratio for this shot (e.g. `1.0x`, `1.5x`). |
| `wpm` | Optional | Inherited from scene header | Per-shot speaking pace override (words per minute). |
| `topic` | Optional | Inherited from scene header | Optional topic subtitle override. |
| `silence` | Optional | Inherited from scene header (`crop`) | Set `silence="keep"` (or `crop="false"` / `keep-silence="true"`) to preserve non-speaking/silent footage during scene assembly instead of auto-cropping dead air. |

#### Inheritance & Sequential Output Filename Rules
1. Every `<shot>` inherits `topic`, `camera`, `zoom`, and `wpm` from the scene-level frontmatter unless overridden on the `<shot>` tag.
2. **Output filename resolution**:
   - If the `<shot>` specifies `output="..."` (or `file="..."`), that exact filename is used for Take 1.
   - Otherwise, if the scene header specifies `output: parent-intro.mp4`, each shot automatically derives a zero-padded sequential filename: `parent-intro-shot-01.mp4`, `parent-intro-shot-02.mp4`, etc. (alphanumeric `id` values such as `2a` become `parent-intro-shot-2a.mp4`).
   - Subsequent takes of any shot append ` - Take N.mp4` automatically (e.g. `parent-intro-shot-01 - Take 2.mp4`).
3. **Import & Filming Behavior in VideoProdPro**:
   - Importing a single `.md`/`.txt` file (or a `.zip` containing multi-shot files) expands every `<shot>` in document order, grouped under the parent scene's title with a `SHOT 1/N` badge.
   - After saving a take on Shot `k`, the teleprompter offers a one-tap **Next Shot →** jump straight to Shot `k + 1` with its own lens, zoom, and START direction pre-applied.
   - External services should prefer **one file per scene with `<shot>` sections** instead of emitting one file per shot.

---

## 2. HTML-Like Video Tags

All tag names are lowercase kebab-case. Attributes use standard `key="value"` syntax (single or double quotes).

### 2.1 Transition Tags (Backed by `app/src/main/assets/transitions.json`)

| Category | Tag | Default App Behavior |
| :--- | :--- | :--- |
| Framing & Zoom | `<punch-in />` | **Automated instant punch cut** to `1.5x` zoom (`to="1.5x" over="0s"`) + HUD badge. |
| Framing & Zoom | `<pull-back />` | **Automated instant cut** back to `1.0x` zoom (or `to="0.5x"` on ultrawide lenses) + HUD badge. |
| Framing & Zoom | `<angle-30 />` | Cut cue: angle camera 30°–45° left/right. |
| Framing & Zoom | `<high-low />` | Cut cue: shift to slightly lower (hero) or higher angle. |
| Eyeline & Head | `<look-off />` | Performer cue + Face/Arrow icon: glance sharply off-camera (`dir="left\|right"`). |
| Eyeline & Head | `<look-down-up />` | Performer cue + Down/Up arrow icon: look down at desk/notes, then back up. |
| Eyeline & Head | `<turn-to-cam />` | Performer cue: turn shoulders 45°–90° and turn head into lens. |
| Eyeline & Head | `<nod-cut />` | Performer cue + Nod icon: single deliberate nod on final word. |
| Physical Motion | `<step-in />` | Performer cue + Zoom-In icon: step or lean toward lens (optional `to="1.25x"` auto-zoom). |
| Physical Motion | `<exit-enter />` | Performer cue: walk out of frame right / enter from left. |
| Physical Motion | `<prop-cut />` | Performer cue + Hand icon: pick up, put down, or point to an object. |
| Physical Motion | `<sit-stand />` | Performer cue: stand up or sit down on the final word. |
| Camera & Wipes | `<hand-wipe />` | Performer cue: wipe palm/object across lens to black out frame. |
| Camera & Wipes | `<whip-pan />` | Camera cue: fast pan left or right (`dir="left\|right"`). |
| Camera & Wipes | `<tilt-up />` | Camera cue: tilt camera up to ceiling/sky, then tilt down. |

#### Common Transition Attributes
- `role="inline | entry | exit"`
  - `entry`: Promotes the transition's `entryCue` (Shot B) to the scene's **START** banner (and Wear OS preview pill).
  - `exit`: Promotes the transition's `exitCue` (Shot A) to the scene's **END** banner.
  - `inline` *(default)*: Triggers as the teleprompter approaches that point in the script.
- `dir="left | right | up | down"` — Adds directional arrow icon & cue text.
- `to="1.5x"` — Target zoom ratio for zoom-capable transitions (`<punch-in />`, `<pull-back />`, `<step-in />`).
- `over="0s | 0.8s"` — Transition duration (`0s` = instant punch cut; `> 0s` = smooth CameraX zoom ramp).
- `note="..."` — Custom performer instruction overriding the catalog's default cue text.

---

### 2.2 Direct Camera Automation Tags

- `<zoom to="1.6x" />` — Instant punch cut to `1.6x` (`over="0s"` default).
- `<zoom to="1.4x" over="1.5s" ease="in-out" />` — Smooth animated CameraX zoom ramp (`ease="linear | in-out"`).
- `<zoom reset="true" over="0.5s" />` — Returns zoom to `1.0x`.
- `<camera lens="front | rear" />` — Preferred lens for the scene (applied before recording starts).

> **Reserved for Future Hardware Control:** `<gimbal ... />` tags (pan, tilt, follow) are reserved in alignment with `docs/DJI_GIMBAL_CONTROL_PLAN.md` and are stripped cleanly from spoken text.

---

### 2.3 Performer Direction & Hold Tags

#### Paired or Self-Closing Direction Tag
```html
<dir when="start" icon="camera" tone="confident, engaging">
  Look directly into the camera lens — confident, engaging
</dir>
```
- `when="start | cue | end"` *(optional)* — Inferred automatically from position (before spoken text = `start`, mid-script = `cue`, after spoken text = `end`) if omitted.
- `icon="camera | look-left | look-right | look-up | look-down | smile | gesture | point | nod | lean-in | step-back | hold"` *(optional)* — Explicit icon override; otherwise inferred automatically by `DirectionCueClassifier`.
- `tone="..."` *(optional)* — Delivery tone tag rendered on the top banner.

#### Hold / Pose Tag
```html
<hold when="start" sec="2.0" note="Establish location before speaking" />
<hold sec="0.5" end="true" note="Hold finger point and gaze before cut" />
```
- `sec="<float>"` — Hold duration in seconds (default `0.5`).
- `when="start"` (or `start="true"`, or any non-end `<hold>` placed before spoken text) — Preserves `sec` seconds of silent opening footage before the first spoken word when auto-cropping during scene assembly, ideal for establishing the location before talking.
- `end="true | false"` — Marks the final pose hold at the end of the clip. Works together with **Smart Silence Auto-Stop** (the app listens for 2.0 seconds of silence around the scheduled clip duration, guaranteeing at least `max(silenceStopSeconds, holdSec)` before automatically stopping recording) and preserves `sec` seconds after the last spoken word when auto-cropping.
- `note="..."` — Text shown on the top HUD banner during the hold.

---

### 2.4 Legacy Bracket Directions (Supported for Existing Files)

The parser also supports:
- Explicit tagged brackets: `[START: ...]`, `[CUE: ...]`, `[DIR: ...]`, `[END: ...]` and HTML comments `<!-- CUE: ... -->`.
- Bare bracketed stage directions:
  - `[LOOK DIRECTLY INTO THE CAMERA LENS — CONFIDENT, ENGAGING]` → automatically classified as `START` (if before speech), `END` (if after speech or containing `END OF CLIP` / `BEFORE STOPPING`), or inline `CUE` (if mid-script).
  - Embedded hold durations such as `0.5s` or `1.5 seconds` inside closing brackets are automatically extracted as the scene's `endHoldSeconds`.

---

## 3. Pacing & Automated Timing Guidance for External Services

VideoProdPro exposes two user-configurable pacing targets in **Settings**:
- **Target Words Per Minute (`targetWordsPerMinute`)**: default `140` WPM.
- **Target Seconds Per Cut (`targetSecondsPerCut`)**: default `4.0` seconds.

External services generating scripts should:
1. Place a transition or framing change (`<punch-in />`, `<look-off />`, `<pull-back />`, etc.) approximately every `round((targetWPM / 60) * targetSecondsPerCut)` words (e.g., every ~9–12 words for punchy short-form hooks).
2. Keep spoken paragraphs short (1–2 sentences per beat) so teleprompter readability and automated cue alignment remain crisp.
3. End every clip with a `<hold sec="0.5" end="true" />` or `role="exit"` transition tag so the talent holds their pose cleanly before the silence auto-stop triggers.

---

## 4. Complete Examples

### Example A — Short-Form Hook with Automated Punch-In & End Hold
```html
---
title: The Binary Addition Trap
topic: AQA/OCR Paper 1 — Binary Addition Rules & Overflow
output: hook-binary-addition.mp4
camera: front
zoom: 1.0x
---

<dir when="start" icon="camera" tone="confident, engaging">
  Look directly into the camera lens — confident, engaging
</dir>

If you see one plus one in a GCSE binary addition question, DO NOT write two.

<punch-in to="1.5x" />
<look-off dir="left" note="Quick 45° head snap left (screen-right) + point finger" />

Here is the exact rule the examiner is looking for...

<hold sec="0.5" end="true" note="Hold finger point and gaze before stopping" />
```

### Example B — Multi-Shot Scene in One File (`VPML v1.1`)
```html
---
title: Parent Intro — Supporting GCSE CS
topic: AQA/OCR Parent Revision Guide
output: parent-intro.mp4
camera: front
zoom: 1.0x
wpm: 140
---

<shot id="1" title="Hook" zoom="1.0x" camera="front">
  <dir when="start" icon="camera" tone="warm, reassuring">
    Direct to camera, warm and reassuring tone
  </dir>

  If your child is revising for Computer Science, it’s easy to feel completely out of your depth.

  <look-off role="exit" dir="left" note="Quick knowing glance left on 'depth'" />
</shot>

<shot id="2" title="The Reassurance" zoom="1.5x" camera="front">
  <look-off role="entry" dir="left" note="Start looking into lens from the left angle" />

  The good news is you don't need to know a single line of Python to help them pick up easy exam marks.

  <punch-in to="1.8x" />
  Here are the three quick questions you can ask tonight.

  <nod-cut role="exit" />
  <hold sec="0.5" end="true" note="Warm smile and hold eye contact" />
</shot>
```
> Imports as 2 sequential shots under **Parent Intro — Supporting GCSE CS**, saving Take 1 of each as `parent-intro-shot-01.mp4` and `parent-intro-shot-02.mp4`.

### Example C — Smooth Cinematic Zoom Push-In
```html
---
title: Exam Tip Breakdown
output: exam-tip.mp4
camera: front
zoom: 1.0x
wpm: 135
---

<dir when="start" icon="smile">Warm smile into the lens</dir>

Whenever you see an eight-bit addition that produces a ninth bit,
<zoom to="1.4x" over="1.5s" ease="in-out" />
that extra bit cannot fit in the register — and that is an overflow error.

<zoom reset="true" over="0.8s" />
<hold sec="0.5" end="true" note="Hold confident eye contact" />
```
