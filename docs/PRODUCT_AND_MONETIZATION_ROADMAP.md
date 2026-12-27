# VideoCrew — Product, Monetization & Release Roadmap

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
- **Zero-Setup AI Taste**: **3–5 free managed Cloud AI scripts** on install (no API key or credit card required) plus free on-device **Gemini Nano** on supported phones, so creators experience real VPML scripting immediately.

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
>
> **Update, 27 December 2026:** version 2 adds gimbal control as an experimental toggle that only Pro users can turn on, starting with the DJI Osmo Mobile 6. It is still not advertised as a reason to subscribe. See `docs/V2_PLAN.md`.

### Tier 3 — Studio / Creator+ Subscription *(Monthly / Annual + 7-day Free Trial)*
*Purpose: ongoing AI intelligence + live environmental scouting data that genuinely justify recurring revenue (includes all Pro features).*
- **AI Scripting Studio (VPML Copilot)**:
  - Convert rough bullet points or spoken notes into multi-shot VPML v1.1 scripts with auto-placed `<shot>`, `<punch-in>`, `<look-off>`, `<dir>`, and `<hold>` tags tuned to target WPM.
  - Generate alternate 5-second opening hooks, tighten/expand scripts for exact target durations (e.g., 45s Short vs. 90s Reel), and produce titles/descriptions/hashtags.
  - *Managed Cloud AI (Zero-Setup):* Included generous fair-use monthly quota (e.g., **200 Cloud AI scripts/month** — feels unlimited for solo creators while preventing abuse), backed by a server-side Gemini proxy (`gemini-flash-lite-latest` / latest Flash-Lite tier).
  - *Cost-control & power-user fallbacks:* Free on-device **ML Kit GenAI (Gemini Nano)** where supported + optional **Bring Your Own API Key (BYOK)** tucked under *Settings → Advanced* for technical power users.
- **Location Scouting & Outdoor Shoot Planner**:
  - Save outdoor/indoor filming locations with GPS pin, reference framing photo, lighting notes, and tags.
  - **Sun Position & Golden Hour Compass**: calculates exact solar azimuth/elevation for any date/hour so creators avoid harsh overhead shadows, squinting, or blown-out skies.
  - **Weather & Wind Forecast**: checks hourly rain/cloud/gust forecast for saved spots and flags when wind >15 mph (suggesting the 85 Hz wind filter).
  - **Ambient Noise Check**: quick 5-second mic dB measurement saved onto the location card (e.g., *"Park Bench — 39 dB Quiet"*).
  - **Scene ↔ Location Linking**: attach a scouted spot & ideal shoot window directly to any scene.

---

## 2.5 Managed AI Subscription Architecture & Unit Economics

> **Core Product Decision — Eliminate API Key Friction:** Requiring creators to create and paste a Google AI Studio API key is a major onboarding drop-off for a public Play Store release. Public users should get instant Cloud AI out of the box (3–5 free trial scripts → Studio subscription), while BYOK remains available as an optional power-user setting under *Settings → Advanced*.

### Unit Economics (Measured on Real VPML Scripts)
- **Observed usage (`gemini-flash-lite-latest`):** A full 6-shot VPML script uses ~**1,140 total tokens** (~665 input / ~474 output) in ~2.7 seconds.
- **Cost per script:** Fractions of a cent (**~$0.0003 – $0.001 / script**).
- **Heavy creator (150–200 scripts/month):** Only **~$0.05 – $0.20/month** in Gemini API spend.
- **Suggested Studio Pricing:** **$4.99–$9.99/month** or **$39–$59/year** (with a 7-day free trial) → **>95% gross margin** even after Google Play's 15% small-developer service fee.

### Secure Backend Proxy Architecture (Never Embed API Keys in the APK)
```text
Android App (VideoCrew)
  ├─ Google Play Billing (Pro / Studio subscription purchase & restore)
  ├─ Firebase Auth (silent anonymous sign-in; optional Google Sign-In for cross-device sync)
  └─ Firebase App Check (Play Integrity API — proves request comes from genuine signed APK)
          │
          ▼ HTTPS POST (AiScriptRequest JSON + Auth JWT + App Check token)
Thin Managed AI Proxy (Firebase Cloud Functions v2 or Cloud Run)
  ├─ 1. Verify App Check token + Firebase Auth UID
  ├─ 2. Verify active entitlement (Free trial count vs. active Studio subscription)
  ├─ 3. Enforce per-user monthly quota in Firestore (e.g., 5 free lifetime / 200 paid monthly)
  ├─ 4. Call Gemini API using server-side secret key (Cloud Secret Manager)
  └─ 5. Return validated VPML script + remaining quota metadata
```

**Why a thin Cloud Function / Cloud Run proxy beats calling Firebase AI Logic directly from the client:**
1. **Strict subscription & quota gating:** App Check verifies *app authenticity*, not whether the user has an active Play subscription or exceeded a monthly cap. A ~100-line server proxy prevents runaway bills and enforces exact free/paid limits.
2. **Instant server-side model & prompt upgrades:** When Google retires or replaces Gemini model IDs (e.g., `gemini-2.5-flash` → `gemini-flash-lite-latest`), models and system prompts can be updated server-side in seconds with zero APK release delay.
3. **Zero key exposure:** The Gemini API key lives exclusively in Google Cloud Secret Manager and never ships in the client binary.

### Play Billing Receipt Verification: Direct vs. RevenueCat
| Option | Pros | Trade-offs | Best For |
|---|---|---|---|
| **RevenueCat + Play Billing** | Free up to **$2.5k MTR**; handles Play receipt verification, renewals, grace periods, refunds, cancellations, and Firestore/webhook entitlement sync out of the box. | External vendor dependency (1% fee above $2.5k MTR). | Fastest, lowest-maintenance path to v1.0 launch. |
| **Direct Play Billing + RTDN Cloud Function** | Zero third-party fees forever; full control inside one Firebase/GCP project. | Must build and maintain Google Play Developer API receipt validation + Pub/Sub Real-Time Developer Notification (RTDN) webhook handling. | Long-term margin optimization once revenue scales. |

### App-Side Integration Plan (Minimal Churn)
- Add a `MANAGED_CLOUD` engine mode to `AiScriptAssistant.kt` alongside the existing `CLOUD_GEMINI` (BYOK) and `ON_DEVICE_NANO` backends.
- Add an `EntitlementRepository` (`Free` / `Pro` / `Studio` + remaining free/monthly AI script count).
- Show a clean upgrade paywall sheet when free trial scripts are exhausted (or when tapping a Pro/Studio feature).
- Move the raw Gemini API key & model chips into a collapsed **"Advanced: Bring Your Own API Key"** section in `SettingsScreen.kt`.

---

## 2.6 Cross-Platform & iOS-Ready API Design Standards

> **Engineering Rule:** Every backend HTTP endpoint, Firestore schema, and data format (VPML v1.1, script generation, billing entitlements, location/weather proxies) MUST be designed platform-agnostically so a future **iOS (SwiftUI) + Apple Watch (watchOS)** app can plug straight into the exact same backend with zero breaking API changes.

1. **Standard HTTPS JSON Contracts (No Android-Only Payloads)**:
   - Use plain REST/JSON over HTTPS with camelCase field names, ISO-8601 or UTC epoch-millisecond timestamps (`resetAtEpochMs`), and explicit `code` + `message` error envelopes (`HTTP 400 / 401 / 402 / 503`).
   - Keep VPML v1.1 text markup 100% platform-neutral (no Android resource IDs, `content://` URIs, or Java/Kotlin class names in saved scripts or API responses).
2. **Cross-Platform Auth & App Attestation**:
   - Authenticate requests with standard `Authorization: Bearer <Firebase Auth ID Token>` (supports Anonymous, Google Sign-In, and future **Sign in with Apple** under the same Firebase UID).
   - Verify `X-Firebase-AppCheck` uniformly — Firebase App Check validates **Play Integrity** on Android and **App Attest / DeviceCheck** on iOS transparently on the same server code.
3. **Store-Agnostic Entitlements & Billing**:
   - Store normalized, store-agnostic entitlement fields in Firestore (`/users/{uid}/entitlement/current`): `tier` (`FREE` | `PRO` | `STUDIO`), `billingStore` (`google_play` | `app_store` | `none`), `activeProductId`, `freeTrialUsed`, `studioMonthlyUsed`, `studioResetAtEpochMs`, and `subscriptionExpiryEpochMs`.
   - Use identical canonical SKU IDs across Google Play Console and App Store Connect (`videocrew_pro_monthly`, `videocrew_pro_annual`, `videocrew_pro_unlock`).
   - Keep store-specific receipt verification isolated behind separate store modules/endpoints (`verifyPlaySubscription` + `playRtdnWebhook` for Android; future `verifyAppStoreTransaction` + `appStoreServerWebhook` for iOS — or unified via RevenueCat when launching both platforms).
   - Include an optional `platform` (`"android"` | `"ios"`) field in client API requests for analytics and store-specific receipt routing without changing response schemas.
4. **Shared Future APIs (Location Scouting / Weather / Sync)**:
   - Any future cloud endpoints (e.g., weather/wind forecast proxy, cross-device script sync) must accept/return plain lat/lon + JSON DTOs and never depend on Android-only SDKs.

---

## 3. Phased Execution Roadmap

### Phase A — Play Store Release Readiness & Billing (v1.0 Launch)
- [ ] Target latest Play-accepted stable `compileSdk` / `targetSdk` (API 35/36) and evaluate lowering `minSdk` from 33 → 29/30 for broader Android reach.
- [ ] Configure release signing, full R8/ProGuard verification (`bundleRelease`), and distinct `versionCode` ranges for `:app` vs `:wear`.
- [ ] Integrate **Google Play Billing Library** with entitlement manager (`Free` / `Pro` / `Studio`) + Play-compliant Wear OS paywall prompt screen when unsubscribed.
- [ ] Add first-run 3-step onboarding walkthrough + visual **"Add Shot"** editor (no raw XML required) + **Storage Cleanup** screen for raw takes/exports.
- [ ] Add opt-in crash reporting (Firebase Crashlytics), Privacy Policy URL, Play Data Safety form, and cross-device QA (Samsung, Pixel, OnePlus, Xiaomi).

### Phase B — AI Scripting Studio (v1.1)
- [x] Prompt-to-VPML generator (topic/bullets → multi-shot `<shot>` script with zoom & direction cues) via full-screen **AI Script Studio** (`imePadding`, keyboard Send action, Visual Script / Raw Markup toggle).
- [x] One-tap **Auto-Direct Shots**, **3 Hooks**, **Tighten**, and **Polish Flow** actions + Visual VPML pills preview inside `SceneEditorDialog`.
- [x] Hybrid engine: On-Device **ML Kit GenAI (Gemini Nano)** + Cloud Gemini API (upgraded VPML director prompt, `gemini-flash-lite-latest` default + automatic fallback chain) + Offline Template fallback.
- [ ] **Managed Cloud AI Backend (Commercial Launch)** *(see `docs/FIREBASE_AND_PLAY_BILLING_SETUP.md`)*:
  - [x] Scaffold Firebase backend (`backend/firebase/`: audited `firestore.rules`, `generateScript` & `verifyPlaySubscription` Cloud Functions v2, `playRtdnWebhook` Pub/Sub handler, atomic 5-free / 200-monthly quota transactions, Secret Manager `GEMINI_API_KEY`).
  - [x] Integrate **Google Play Billing Library 9.1.0** (`PlayBillingManager`, `EntitlementRepository`, `StudioPaywallSheet`) + conditional `google-services` plugin & `FirebaseManagedAiAuthProvider` (anonymous Auth + Play Integrity App Check).
  - [x] Add `MANAGED_CLOUD` backend to `AiScriptAssistant.kt`, surface remaining trial/monthly credits in AI Script Studio, and move BYOK settings under *Settings → Advanced*.
  - [ ] Deploy Firebase project (`npx -y firebase-tools@latest deploy`), download `app/google-services.json`, set `managedAiEndpointUrl`, and publish SKUs in Google Play Console.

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
