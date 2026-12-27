# VideoCrew — Production Launch Checklist

> **Status 2026-12-23:** backend live (functions + rules in `video-crew-93da8`, europe-west2), legal pages live at videocrew.app. Debug builds use the App Check debug provider (register each device's debug token in Firebase → App Check). Next: Play Console app creation, Play App Signing SHA-256 → Firebase, products, RTDN, internal test.

Ordered end-to-end checklist to take **VideoCrew** (`com.uppergrades.videocrew`) live on Google Play with Managed Cloud AI, Script Voices, and Google Play Billing.

> Follow phases in order—Google Play requires an initial signed `.aab` upload to Internal Testing before subscription SKUs can be activated or tested.

---

## Phase 1: Accounts, Licensing & Legal
- [x] **Google Play Developer Account** — Registered and identity verified.
  - *Personal account note:* New personal accounts require a **14-day Closed Test with at least 12 opted-in testers** before Production rollout is unlocked. *Organization* accounts (with a free D-U-N-S number) skip the 12-tester requirement.
- [x] **Firebase Blaze Plan** — Upgrade your Firebase project to Blaze (pay-as-you-go) for Cloud Functions v2, Secret Manager, and Pub/Sub. Set a Google Cloud billing budget alert (e.g. £10 / £25).
- [x] **Server-Side Gemini API Key** — Create a paid-tier Gemini API key in Google AI Studio / Google Cloud for the Cloud Functions proxy (never embed in the Android APK).
- [x] **Static Legal Pages Prepared (`backend/firebase/public/`)** — Clean, tracker-free HTML pages for `/`, `/privacy` (with `#data-deletion` anchor), and `/terms` are wired into `backend/firebase/firebase.json` Hosting so they deploy alongside Cloud Functions.
- [ ] **Deploy & Configure Legal URLs** — Once deployed (via `firebase deploy --only hosting`, or mapped to `videocrew.app`), set `privacyPolicyUrl` and `termsOfServiceUrl` in `local.properties` if not using `https://videocrew.app`:
  ```properties
  privacyPolicyUrl=https://<your-project-id>.web.app/privacy
  termsOfServiceUrl=https://<your-project-id>.web.app/terms
  ```

---

## Phase 2: Backend API Endpoint & Firebase Setup
Detailed CLI reference: [`docs/FIREBASE_AND_PLAY_BILLING_SETUP.md`](./FIREBASE_AND_PLAY_BILLING_SETUP.md).

- [x] **Firestore Security Rules Audited (`5/5 Secure`)** — Verified `backend/firebase/firestore.rules` strictly enforces client read-only access on `users/{uid}/entitlement/current` (UID-matched, no `list`, no client writes) and default-deny on all other paths (`trialScripts`, `sceneShotEdits`, `trialDevices`, `playPurchaseTokens`).
- [x] **Create/Select Firebase Project & Enable Services**
  1. `cd backend/firebase`
  2. `npx -y firebase-tools@latest login`
  3. Create/select your Firebase project.
  4. In Firebase Console / CLI, enable:
     - **Authentication → Anonymous** sign-in.
     - **Firestore Database** named **`videocrewdb`** in `europe-west2` (matches `firebase.json` & `functions/src/index.ts`).
     - **App Check** → register Android app `com.uppergrades.videocrew` with **Play Integrity** (plus debug token for local testing).
- [x] **Set Secret & Deploy Cloud Functions, Firestore Rules & Legal Hosting**
  ```bash
  cd backend/firebase
  npm --prefix functions install
  npm --prefix functions run build
  npx -y firebase-tools@latest functions:secrets:set GEMINI_API_KEY
  npx -y firebase-tools@latest deploy --only firestore:rules,functions,hosting
  ```
  This deploys `generateScript`, `verifyPlaySubscription`, `playRtdnWebhook`, Firestore rules, and your live `/privacy` + `/terms` pages.
- [x] **Connect Android App**
  - Download `google-services.json` from Firebase Console into `app/google-services.json` (already git-ignored; `app/build.gradle.kts` auto-applies the Google Services plugin when present).
  - Add the deployed `generateScript` URL to `local.properties` (or pass `-PMANAGED_AI_ENDPOINT_URL=...` in CI):
    ```properties
    managedAiEndpointUrl=https://generatescript-<hash>-nw.a.run.app
    ```

---

## Phase 3: Release Signing & Code Hardening
- [x] **Distinct Phone & Wear OS `versionCode`s** — Configured `:app` (`100001`, `100xxx` range) and `:wear` (`200001`, `200xxx` range) at `versionName = "1.0.0"` so Play Console accepts both bundles under `com.uppergrades.videocrew`.
- [x] **Release `signingConfigs` Scaffolding** — Wired into `app/build.gradle.kts` and `wear/build.gradle.kts` (plus `*.jks` / `*.keystore` added to `.gitignore`).
- [x] **Paywall Auto-Renewal Disclosure & Legal Links** — Added Google Play subscription renewal terms and Privacy Policy / Terms of Service links in `StudioPaywallSheet.kt` and an **About & Legal** card in `SettingsScreen.kt`.
- [x] **Backup & Privacy Hygiene Verified** — Updated `app/src/main/res/xml/data_extraction_rules.xml` and `backup_rules.xml` to exclude all local media (`takes/`, `assembled/`, `intros/`, `outros/`, `music/`) from Android Auto Backup & device transfers so footage stays 100% on-device. Verified `AndroidManifest.xml` uses zero restricted permissions (`CAMERA`, `RECORD_AUDIO`, `BLUETOOTH_CONNECT`, `MODIFY_AUDIO_SETTINGS`, `INTERNET` only; Wear uses `VIBRATE` only).
- [x] **Generate Upload Keystore** — Create `videocrew-upload.jks` (store securely offline + password manager, never commit) and configure `local.properties` (or CI env vars `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`):
  ```bash
  keytool -genkeypair -v -keystore ~/videocrew-upload.jks \
    -keyalg RSA -keysize 2048 -validity 10000 -alias videocrew-upload
  ```
  ```properties
  releaseStoreFile=/home/andy/videocrew-upload.jks
  releaseStorePassword=your-store-password
  releaseKeyAlias=videocrew-upload
  releaseKeyPassword=your-key-password
  ```
- [ ] **Build & Smoke-Test Signed Release Bundles** — *Release bundle builds; on-device smoke test of the release build (render with behind-person title, AI script, purchase) still to do.*
  ```bash
  ./gradlew :app:bundleRelease :wear:bundleRelease
  ```
  Install the signed release build on a physical device and verify R8 optimization preserves Kotlinx Serialization, Play Billing, Firebase Auth/App Check, CameraX, and Media3 assembly.

---

## Phase 4: Create App in Play Console & First Internal Upload
- [ ] **Create App** — Name: **VideoCrew**, App (not Game), **Free** (with in-app purchases).
- [ ] **Play App Signing + App Check Fingerprint** — After enrolling in Play App Signing, copy the **App signing key certificate SHA-256** from Play Console (**Test and release → Setup → App signing**) and add it to Firebase Console (**Project Settings → Android app → Add fingerprint**) so Play Integrity passes on Play-installed builds.
- [ ] **Upload Initial `.aab` to Internal Testing** — Upload `app/build/outputs/bundle/release/app-release.aab` to **Internal testing** (and `wear/build/outputs/bundle/release/wear-release.aab` under **Wear OS** form factor if shipping Watch support on day 1).

---

## Phase 5: Payments (Google Play Billing + Server Receipt Verification)
- [ ] **Payments Profile** — Complete merchant bank account & tax verification in Play Console.
- [ ] **Create Subscriptions** (**Monetize with Play → Products → Subscriptions**):
  1. `videocrew_pro_monthly` — Monthly base plan (e.g. £4.99 / $5.99) + optional 7-day free trial offer.
  2. `videocrew_pro_annual` — Yearly base plan (e.g. £39.99 / $49.99) + optional 7-day free trial offer.
  - Activate both base plans and offers.
  - *(Optional)* Create one-time product `videocrew_pro_unlock` if also offering a one-time unlock.
- [ ] **Enable Server-Side Receipt Verification & RTDN** — *Code done & deployed 2026-12-23 (per-purchase records, upgrades, refunds, account-id tagging). Remaining: Play Console service-account permissions + RTDN topic link.*
  1. Enable **Google Play Android Developer API** in Google Cloud Console.
  2. In Play Console → **Users and permissions**, invite your Firebase Functions service account (`<project-id>@appspot.gserviceaccount.com` or default Compute service account) with **View financial data** + **Manage orders and subscriptions** on VideoCrew (propagation can take up to 24 hours).
  3. In Google Cloud Console → **Pub/Sub**, create topic `play-billing-rtdn` and grant `google-play-developer-notifications@system.gserviceaccount.com` the **Pub/Sub Publisher** role.
  4. In Play Console → **Monetization setup**, enter `projects/<project-id>/topics/play-billing-rtdn` and click **Send test notification**.
- [ ] **Add License Testers** — In Play Console → **Settings → License testing**, add test Gmail accounts so subscriptions can be purchased and renewed without real charges.

---

## Phase 6: End-to-End Live Verification (Internal Testing Track)
Install the release build from the Play Store Internal Testing opt-in URL on a real device and verify:
- [ ] **Free tier:** Import/paste a script as 1 shot → `Split Shot` & `Merge Shot` work → record takes → assemble & export video → tapping AI Script Studio, AI Auto-Direct, or Script Voices opens `StudioPaywallSheet` with live localized Play Store pricing.
- [ ] **Subscription purchase:** Purchase `videocrew_pro_monthly` via License Tester card → tier upgrades to **VideoCrew Pro (200/200)** → verify Firestore document at `users/{uid}/entitlement/current`.
- [ ] **Managed AI + Script Voices + Shot Edits:** Generate a script with a selected/custom Script Voice → single-shot edit shows `9/10 free shot edits left` → switch voice & run **Rewrite whole scene (1 credit)** → quota decrements cleanly.
- [ ] **Restore & Expiry:** Reinstall app → tap **Restore Purchases** → VideoCrew Pro unlocks; cancel test subscription → verify `playRtdnWebhook` downgrades entitlement upon expiry.
- [ ] **Hardware:** Verify Camera/Mic permission handling, Bluetooth/USB mic input, and Wear OS remote trigger.

---

## Phase 7: Store Listing, Compliance & Rollout
- [x] **Google Drive import removed for launch (2026-12-24)** — The app asked for `drive.readonly`, a restricted scope that needs Google verification before the public can use it. Scripts still import as single `.md` / `.txt` files or a `.zip`. The Drive classes are still in the code, but no screen opens them. To bring it back: register an Android OAuth client with the Play App Signing SHA-1, complete Branding, add the scope, pass verification, then restore the buttons, privacy policy, terms and listing.
- [ ] **Store Listing Assets:** 512×512 PNG icon, 1024×500 feature graphic, 4–8 phone screenshots (+ Wear OS screenshots), short & full descriptions.
- [ ] **App Content Declarations:** Privacy Policy URL, Content Rating, Target Audience, Ads declaration (*No ads*), Data Safety form (Firebase Auth ID, purchase history, ephemeral AI script text; on-device recordings).
- [ ] **Closed Test → Staged Production Rollout:** Complete 14-day / 12-tester Closed Test if on a Personal account, then roll out **10% → 50% → 100%** while monitoring Firebase Functions logs and Play Console Android Vitals.
