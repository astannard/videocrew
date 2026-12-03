# VideoProdPro — Product, Monetization & Release Roadmap

> **Positioning:** All-in-one, 100% on-device Android + Wear OS solo video production studio — taking creators from **script → location & light planning → multi-shot automated filming → polished, subtitled final video** without desktop editing software.

---

## 1. Target Audience

1. **Educators, Tutors & Course Creators** *(Primary wedge)* — Filming structured, multi-shot explainers from Markdown/AI scripts with crisp captions, consistent eye-line/exposure, and branded intros/outros.
2. **Solo Short-Form & YouTube Creators** — Fast-paced talking-head creators wanting automatic silence cropping, jump-cut zoom cues, skin/color polish, loudness matching, and ducked music straight on-device.
3. **Coaches, Founders & Business Creators** — Non-editors who want repeatable "press record → press assemble → publish" quality without learning Premiere/CapCut.
4. **Android Gear Enthusiasts (Wear OS + DJI Mic + Gimbal / Bluetooth Remotes)** — Creators who already invested in mobile filming hardware and want one unified workflow (rear-camera Wear OS live monitor + DJI/USB-C audio + universal gimbal handle trigger & compatibility with hardware-tracking gimbals).

---

## 2. Monetization & Tier Architecture

### Tier 1 — Free ("Solo Teleprompter")
*Purpose: frictionless onboarding, daily habit, and organic Play Store discovery.*
- Single-scene scripting & teleprompter (WPM sync or manual scroll, countdown beeps, portrait/landscape).
- Outdoor Sunlight Mode, Rule-of-Thirds + Eye-Line Grid, DJI/USB-C/Bluetooth mic selection & 8-segment live VU meter.
- Take recording, playback, export to Photos, and share.
- Demo multi-shot sample scene + basic stitch preview so creators experience VPML & Assembly before upgrading.

### Tier 2 — Pro *(Included in Studio Subscription, or optional One-Time Unlock)*
*Purpose: high-value 100% on-device features with zero recurring server cost.*
- **Full Assembly Studio**: unlimited multi-shot stitching, asymmetric silence auto-crop, live `RangeSlider` start/end trim nudge, shot-to-shot white-balance/exposure matching, selective skin-tone redness & warmth 3D GPU LUTs (live Before/After preview).
- **Audio Polish & Branding**: per-shot `-16 dBFS` loudness matching + soft limiter, 85 Hz outdoor wind filter, 30 ms click-free cut fades, reusable Intro/Outro libraries, and auto-ducking looping Background Music.
- **Subtitles**: automatic companion `.srt` export + GPU burned-in lower-third captions.
- **Filming Pro Controls**: Whole-Scene AE/AWB exposure & white-balance lock, Best Take (`★`) starring.
- **Wear OS Watch Remote & Live Viewfinder**: wrist record/stop/reshoot/discard, scene switching, visual direction icons, and rear-camera live preview streaming.
- **Universal Bluetooth & Gimbal Handle Trigger**: reliable record start/stop and next-shot control from any standard Bluetooth gimbal handle (DJI Osmo Mobile, Insta360 Flow, Hohem, Zhiyun) or pocket shutter remote via standard Android HID key events — zero proprietary SDK fragility, plus seamless use alongside hardware-tracking gimbal modules.

> **Product Risk Decision — Proprietary Motorized Gimbal Control Excluded from Pro:**
> Direct BLE motor pan/tilt control for consumer phone gimbals (e.g., DJI Osmo Mobile) relies on unofficial/non-public protocols that frequently break after manufacturer firmware updates and vary across hardware generations. To avoid recurring hardware-support overhead and subscriber churn, motorized gimbal automation is **not** promised in paid tiers (if ever revisited later, it would be strictly an optional *Labs / Experimental* toggle for models owned in-house).

### Tier 3 — Studio / Creator+ Subscription *(Monthly / Annual + 7-day Free Trial)*
*Purpose: ongoing AI intelligence + live environmental scouting data that genuinely justify recurring revenue (includes all Pro features).*
- **AI Scripting Studio (VPML Copilot)**:
  - Convert rough bullet points or spoken notes into multi-shot VPML v1.1 scripts with auto-placed `<shot>`, `<punch-in>`, `<look-off>`, `<dir>`, and `<hold>` tags tuned to target WPM.
  - Generate alternate 5-second opening hooks, tighten/expand scripts for exact target durations (e.g., 45s Short vs. 90s Reel), and produce titles/descriptions/hashtags.
  - *Cost-control architecture:* Hybrid **ML Kit GenAI (Gemini Nano)** on-device where supported + **Firebase AI Logic (Gemini)** with App Check & per-user quotas for cloud generation.
- **Location Scouting & Outdoor Shoot Planner**:
  - Save outdoor/indoor filming locations with GPS pin, reference framing photo, lighting notes, and tags.
  - **Sun Position & Golden Hour Compass**: calculates exact solar azimuth/elevation for any date/hour so creators avoid harsh overhead shadows, squinting, or blown-out skies.
  - **Weather & Wind Forecast**: checks hourly rain/cloud/gust forecast for saved spots and flags when wind >15 mph (suggesting the 85 Hz wind filter).
  - **Ambient Noise Check**: quick 5-second mic dB measurement saved onto the location card (e.g., *"Park Bench — 39 dB Quiet"*).
  - **Scene ↔ Location Linking**: attach a scouted spot & ideal shoot window directly to any scene.

---

## 3. Phased Execution Roadmap

### Phase A — Play Store Release Readiness & Billing (v1.0 Launch)
- [ ] Target latest Play-accepted stable `compileSdk` / `targetSdk` (API 35/36) and evaluate lowering `minSdk` from 33 → 29/30 for broader Android reach.
- [ ] Configure release signing, full R8/ProGuard verification (`bundleRelease`), and distinct `versionCode` ranges for `:app` vs `:wear`.
- [ ] Integrate **Google Play Billing Library** with entitlement manager (`Free` / `Pro` / `Studio`) + Play-compliant Wear OS paywall prompt screen when unsubscribed.
- [ ] Add first-run 3-step onboarding walkthrough + visual **"Add Shot"** editor (no raw XML required) + **Storage Cleanup** screen for raw takes/exports.
- [ ] Add opt-in crash reporting (Firebase Crashlytics), Privacy Policy URL, Play Data Safety form, and cross-device QA (Samsung, Pixel, OnePlus, Xiaomi).

### Phase B — AI Scripting Studio (v1.1)
- [x] Prompt-to-VPML generator (topic/bullets → multi-shot `<shot>` script with zoom & direction cues) via **AI Script Studio**.
- [x] One-tap **Auto-Direct Shots**, **3 Hooks**, **Tighten**, and **Polish Flow** actions inside `SceneEditorDialog`.
- [x] Hybrid engine: On-Device **ML Kit GenAI (Gemini Nano)** + Optional Cloud Gemini API + Offline VPML Auto-Director fallback.
- [ ] Commercial upgrade: swap BYO Gemini API key to managed **Firebase AI Logic (Gemini)** with App Check & per-subscriber quotas at Play Billing launch.

### Phase C — Location Scouting & Shoot Planner (v1.2)
- [ ] `LocationRepository` + Location Scouting tab/screen (GPS pin, reference framing photo, tags, notes).
- [ ] Built-in solar azimuth/elevation math engine (100% local astronomy calculation — zero API cost) + Golden Hour & sun-direction compass overlay.
- [ ] Ambient dB noise sampler (reusing `AudioRecord` RMS pipeline).
- [ ] Hourly weather & wind gust forecast integration (e.g., Open-Meteo / Weather API) + Scene ↔ Location linking.

### Phase D — Universal Bluetooth & Gimbal Handle Trigger (v1.3)
- [ ] Map standard Android Bluetooth HID shutter/media/volume key events (`KEYCODE_VOLUME_UP`, `KEYCODE_CAMERA`, `KEYCODE_MEDIA_PLAY_PAUSE`, etc.) in `TeleprompterScreen` to Start/Stop Recording and Next Shot (with a Settings toggle + key-bind test helper).
- [ ] Document compatibility with hardware AI-tracking gimbals (DJI OM 7P tracking module, Hohem iSteady V3/M7, Insta360 Flow Pro) without relying on fragile proprietary BLE motor protocols.

---

## 4. Commercial & Policy Checklists
- **Wear OS Play Policy**: Free users opening the Watch app must see a clean, responsive status/upgrade screen — never a blank or broken UI.
- **Subscription Transparency**: Clearly present trial length, billing cadence, and one-tap Manage/Restore Purchases in Settings.
- **Privacy Advantage**: Highlight *"100% On-Device Video & Audio Processing — Your Footage Never Leaves Your Phone"* as a core Store listing differentiator.
