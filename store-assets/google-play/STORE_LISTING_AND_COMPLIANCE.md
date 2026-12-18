# VideoCrew — Google Play Store Listing & Compliance Answers

Ready-to-paste copy and Play Console declaration answers for **VideoCrew** (`com.uppergrades.videocrew`).

---

## 1. Main Store Listing

### App Name *(max 30 chars — 30/30)*
```
VideoCrew: Teleprompter Studio
```
*(Shorter alternative, 9/30: `VideoCrew`)*

### Short Description *(max 80 chars — 78/80)*
```
Shot-by-shot teleprompter, AI scripts & on-device auto-edit for Android + Wear
```

### Full Description *(~2,350 / 4,000 chars)*
```
Film crisp, confident talking-head videos solo — without memorizing paragraphs or spending hours editing.

VideoCrew turns your Android phone (and optional Wear OS watch) into a complete shot-by-shot production studio. Write or import a script, break it into bite-sized shots, film with a live scrolling teleprompter and direction cues, pick your best takes, and assemble a finished video right on your phone.

100% ON-DEVICE PRIVACY
Your footage, audio, and exported videos never leave your phone. All video assembly, GPU color grading, loudness leveling, silence trimming, and caption rendering happen privately on your device.

BUILT FOR SOLO CREATORS
• Shot-by-Shot Teleprompter — Read natural, bite-sized shots right beside your lens with adjustable scroll speed, font size, and countdown.
• Live Direction Cues & Auto-Zoom — On-screen start/end direction banners, mid-shot framing cues, smooth hands-free punch-ins, and silence auto-stop.
• External Mic VU Meter — Live audio level bar works seamlessly with DJI Mic, RØDE Wireless, USB-C, and Bluetooth microphones.
• Rehearse & Take Review — Preview lines, cues, and zoom timing before rolling; star your best take on every shot and jump straight to the next.
• Clean On-Device Assembly — Trim shots with live preview, auto-crop dead air between cuts, and export clean, unwatermarked videos for free.
• Wear OS Companion App — Control recording, reshoot, advance shots, and frame rear-camera shots from your wrist.

UPGRADE TO VIDEOCREW PRO (7-DAY FREE TRIAL)
• Studio Polish Exports — Preview live for free and export with burned-in lower-third captions + .SRT subtitles, automatic color matching across shots, skin-tone & warmth LUTs, -16 dBFS loudness matching, 85 Hz wind filter, auto-ducking background music, and branded intro/outro clips.
• AI Script Studio & Script Voices — Turn rough notes into timed, multi-shot directed scripts with natural framing cues, custom brand voices, 1-tap scene rewrites, and 3 opening hooks (try 5 AI scripts free, no API key needed).
• Multi-Project Workspaces — Keep separate channels or brands organized with per-project default intros, outros, music, and voices.
• Google Drive Script Sync — Import scripts directly from your Drive VideoCrew folder and project subfolders.

Questions or feedback? Contact support@videocrew.app
```

### Category & Tags
- **App / Game:** App
- **Category:** Video Players & Editors
- **Tags (pick up to 5):** Video editing, Video recorder, Productivity, Utilities, Photography
- **Contact email:** `support@videocrew.app`
- **Website:** `https://videocrew.app`
- **Privacy Policy URL:** `https://videocrew.app/privacy`

### What's New (v1.0.0 Release Notes)
```
Welcome to VideoCrew 1.0!
• Shot-by-shot teleprompter with live direction banners, hands-free auto-zoom, silence auto-stop, and external mic VU meter
• On-device Assembly Studio with silence cropping, live trim preview, GPU color match, skin tone & warmth grading, audio loudness/wind polish, ducked music, branded intros/outros, and burned-in captions + .SRT
• AI Script Studio & Script Voices (5 free trial scripts included)
• Multi-Project workspaces & Google Drive script sync (VideoCrew Pro)
• Wear OS companion app with remote controls and rear-camera viewfinder
```

---

## 2. Play Console Upload Assets Checklist

All files are ready in `store-assets/google-play/`:
- **App icon (512×512 PNG):** `store-assets/google-play/app-icon-512x512.png`
- **Feature graphic (1024×500 PNG):** `store-assets/google-play/feature-graphic-1024x500.png`
- **Phone screenshots (7 × 1080×1920 PNG):** `store-assets/google-play/phone-screenshots/01_*.png` – `07_*.png`
- **Wear OS screenshots (5 × 454×454 PNG):** `store-assets/google-play/wear-screenshots/`

---

## 3. Play Console App Content Declarations

### Ads
- **Does your app contain ads?** → **No**

### App Access
- **All functionality is available without special access?** → **Yes** (No login wall; Anonymous Firebase Auth runs automatically and core filming/assembly work immediately.)

### Target Audience & Content
- **Target age groups:** **18 and over** (or **13–15, 16–17, 18+** — do **not** select under-13 so you stay out of Designed for Families restrictions).
- **Appeal to children:** **No**

### Content Rating (IARC Questionnaire)
- **Category:** Utility, Productivity, Communication, or Other
- **Violence / Sexual / Profanity / Drugs / Gambling / Horror:** **No** to all
- **Users interact / share content publicly inside the app?** **No** (exports go only to local Photos/Share sheet)
- **Shares physical location / allows digital purchases?** Location: **No**; Digital purchases (subscriptions): **Yes**
- Expected rating: **PEGI 3 / Everyone (E)**

### Data Safety Form Answers
- **Does your app collect or share any of the required user data types?** → **Yes** (due to Firebase Auth/Analytics, Play Billing purchase history, and optional AI script text)
- **Is all user data encrypted in transit?** → **Yes** (HTTPS/TLS for all Firebase, Play Billing, Gemini, and Drive traffic)
- **Do you provide a way for users to request that their data is deleted?** → **Yes** (`https://videocrew.app/privacy#data-deletion` or `https://<project-id>.web.app/privacy#data-deletion` — email `support@videocrew.app`)

| Data Type | Collected? | Shared? | Ephemeral? | Optional? | Purpose |
|---|---|---|---|---|---|
| **App info and performance → Diagnostics / App interactions** (Firebase Analytics) | Yes | No | No | No | Analytics, Fraud prevention / security |
| **Device or other IDs** (Hashed Android ID / Firebase Anonymous UID / App Instance ID) | Yes | No | No | No | App functionality, Fraud prevention & compliance (5-run trial enforcement) |
| **Financial info → Purchase history** (Google Play subscription token/status) | Yes | No | No | Yes (Pro only) | App functionality (unlocking VideoCrew Pro entitlement) |
| **Messages / User content → Other user-generated content** *(Optional AI script prompts sent to Gemini)* | Yes | Yes (Google Gemini API) | **Yes** (processed ephemerally, not stored) | Yes (only when user taps AI Scripting) | App functionality |
| **Photos and videos / Audio files** | **No** *(100% on-device only — never transmitted off-device)* | No | — | — | — |

### Government Apps / Financial Features / Health
- **No** to all three.
