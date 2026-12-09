# Prod Pro — Production Launch Checklist

Ordered end-to-end checklist to take **Prod Pro** (`com.uppergrades.videoprodpro`) live on Google Play with Managed Cloud AI, Script Voices, and Google Play Billing.

> Follow phases in order—Google Play requires an initial signed `.aab` upload to Internal Testing before subscription SKUs can be activated or tested.

---

## Phase 1: Accounts, Licensing & Legal
- [ ] **Google Play Developer Account** — Register at https://play.google.com/console ($25 one-time fee) and complete identity verification.
  - *Personal account note:* New personal accounts require a **14-day Closed Test with at least 12 opted-in testers** before Production rollout is unlocked. *Organization* accounts (with a free D-U-N-S number) skip the 12-tester requirement.
- [ ] **Firebase Blaze Plan** — Upgrade your Firebase project to Blaze (pay-as-you-go) for Cloud Functions v2, Secret Manager, and Pub/Sub. Set a Google Cloud billing budget alert (e.g. £10 / £25).
- [ ] **Server-Side Gemini API Key** — Create a paid-tier Gemini API key in Google AI Studio / Google Cloud for the Cloud Functions proxy (never embed in the Android APK).
- [ ] **Host Privacy Policy & Terms of Service** — Publish live pages and configure their URLs in `local.properties` (defaults are `https://prodpro.app/privacy` and `https://prodpro.app/terms`):
  ```properties
  privacyPolicyUrl=https://your-domain.com/privacy
  termsOfServiceUrl=https://your-domain.com/terms
  ```
  Disclose: on-device video/audio recording storage, Firebase Anonymous Auth + Play Integrity App Check, script text sent ephemerally to Google Gemini when AI Scripting is used, and Google Play Billing auto-renewal terms.

---

## Phase 2: Backend API Endpoint & Firebase Setup
Detailed CLI reference: [`docs/FIREBASE_AND_PLAY_BILLING_SETUP.md`](./FIREBASE_AND_PLAY_BILLING_SETUP.md).

- [ ] **Create/Select Firebase Project & Enable Services**
  1. `cd backend/firebase`
  2. `npx -y firebase-tools@latest login`
  3. Create/select your Firebase project.
  4. In Firebase Console, enable:
     - **Authentication → Anonymous** sign-in.
     - **Firestore Database** in `europe-west2`.
     - **App Check** → register Android app `com.uppergrades.videoprodpro` with **Play Integrity** (plus debug token for local testing).
- [ ] **Set Secret & Deploy Cloud Functions + Firestore Rules**
  ```bash
  cd backend/firebase
  npm --prefix functions install
  npm --prefix functions run build
  npx -y firebase-tools@latest functions:secrets:set GEMINI_API_KEY
  npx -y firebase-tools@latest deploy --only firestore:rules,functions
  ```
  This deploys `generateScript`, `verifyPlaySubscription`, and `playRtdnWebhook`.
- [ ] **Connect Android App**
  - Download `google-services.json` from Firebase Console into `app/google-services.json` (already git-ignored; `app/build.gradle.kts` auto-applies the Google Services plugin when present).
  - Add the deployed `generateScript` URL to `local.properties` (or pass `-PMANAGED_AI_ENDPOINT_URL=...` in CI):
    ```properties
    managedAiEndpointUrl=https://generatescript-<hash>-nw.a.run.app
    ```

---

## Phase 3: Release Signing & Code Hardening
- [x] **Distinct Phone & Wear OS `versionCode`s** — Configured `:app` (`100001`, `100xxx` range) and `:wear` (`200001`, `200xxx` range) at `versionName = "1.0.0"` so Play Console accepts both bundles under `com.uppergrades.videoprodpro`.
- [x] **Release `signingConfigs` Scaffolding** — Wired into `app/build.gradle.kts` and `wear/build.gradle.kts` (plus `*.jks` / `*.keystore` added to `.gitignore`).
- [x] **Paywall Auto-Renewal Disclosure & Legal Links** — Added Google Play subscription renewal terms and Privacy Policy / Terms of Service links in `StudioPaywallSheet.kt` and an **About & Legal** card in `SettingsScreen.kt`.
- [ ] **Generate Upload Keystore** — Create `prodpro-upload.jks` (store securely offline + password manager, never commit) and configure `local.properties` (or CI env vars `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`):
  ```properties
  releaseStoreFile=/path/to/prodpro-upload.jks
  releaseStorePassword=your-store-password
  releaseKeyAlias=prodpro-upload
  releaseKeyPassword=your-key-password
  ```
- [ ] **Verify Play Console `targetSdk`** — Confirm Play Console accepts `targetSdk = 37` (or adjust to the latest finalized stable API level before uploading `.aab`).
- [ ] **Build & Smoke-Test Signed Release Bundles**
  ```bash
  ./gradlew :app:bundleRelease :wear:bundleRelease
  ```
  Install the signed release build on a physical device and verify R8 optimization preserves Kotlinx Serialization, Play Billing, Firebase Auth/App Check, CameraX, and Media3 assembly.

---

## Phase 4: Create App in Play Console & First Internal Upload
- [ ] **Create App** — Name: **Prod Pro**, App (not Game), **Free** (with in-app purchases).
- [ ] **Play App Signing + App Check Fingerprint** — After enrolling in Play App Signing, copy the **App signing key certificate SHA-256** from Play Console (**Test and release → Setup → App signing**) and add it to Firebase Console (**Project Settings → Android app → Add fingerprint**) so Play Integrity passes on Play-installed builds.
- [ ] **Upload Initial `.aab` to Internal Testing** — Upload `app/build/outputs/bundle/release/app-release.aab` to **Internal testing** (and `wear/build/outputs/bundle/release/wear-release.aab` under **Wear OS** form factor if shipping Watch support on day 1).

---

## Phase 5: Payments (Google Play Billing + Server Receipt Verification)
- [ ] **Payments Profile** — Complete merchant bank account & tax verification in Play Console.
- [ ] **Create Subscriptions** (**Monetize with Play → Products → Subscriptions**):
  1. `videoprodpro_studio_monthly` — Monthly base plan (e.g. £4.99 / $5.99) + optional 7-day free trial offer.
  2. `videoprodpro_studio_annual` — Yearly base plan (e.g. £39.99 / $49.99) + optional 7-day free trial offer.
  - Activate both base plans and offers.
  - *(Optional)* Create one-time product `videoprodpro_pro_unlock` if also offering a one-time unlock.
- [ ] **Enable Server-Side Receipt Verification & RTDN**
  1. Enable **Google Play Android Developer API** in Google Cloud Console.
  2. In Play Console → **Users and permissions**, invite your Firebase Functions service account (`<project-id>@appspot.gserviceaccount.com` or default Compute service account) with **View financial data** + **Manage orders and subscriptions** on Prod Pro (propagation can take up to 24 hours).
  3. In Google Cloud Console → **Pub/Sub**, create topic `play-billing-rtdn` and grant `google-play-developer-notifications@system.gserviceaccount.com` the **Pub/Sub Publisher** role.
  4. In Play Console → **Monetization setup**, enter `projects/<project-id>/topics/play-billing-rtdn` and click **Send test notification**.
- [ ] **Add License Testers** — In Play Console → **Settings → License testing**, add test Gmail accounts so subscriptions can be purchased and renewed without real charges.

---

## Phase 6: End-to-End Live Verification (Internal Testing Track)
Install the release build from the Play Store Internal Testing opt-in URL on a real device and verify:
- [ ] **Free tier:** Import/paste a script as 1 shot → `Split Shot` & `Merge Shot` work → record takes → assemble & export video → tapping AI Script Studio, AI Auto-Direct, or Script Voices opens `StudioPaywallSheet` with live localized Play Store pricing.
- [ ] **Subscription purchase:** Purchase `videoprodpro_studio_monthly` via License Tester card → tier upgrades to **Studio (200/200)** → verify Firestore document at `users/{uid}/entitlement/current`.
- [ ] **Managed AI + Script Voices + Shot Edits:** Generate a script with a selected/custom Script Voice → single-shot edit shows `9/10 free shot edits left` → switch voice & run **Rewrite whole scene (1 credit)** → quota decrements cleanly.
- [ ] **Restore & Expiry:** Reinstall app → tap **Restore Purchases** → Studio unlocks; cancel test subscription → verify `playRtdnWebhook` downgrades entitlement upon expiry.
- [ ] **Hardware:** Verify Camera/Mic permission handling, Bluetooth/USB mic input, and Wear OS remote trigger.

---

## Phase 7: Store Listing, Compliance & Rollout
- [ ] **Store Listing Assets:** 512×512 PNG icon, 1024×500 feature graphic, 4–8 phone screenshots (+ Wear OS screenshots), short & full descriptions.
- [ ] **App Content Declarations:** Privacy Policy URL, Content Rating, Target Audience, Ads declaration (*No ads*), Data Safety form (Firebase Auth ID, purchase history, ephemeral AI script text; on-device recordings).
- [ ] **Closed Test → Staged Production Rollout:** Complete 14-day / 12-tester Closed Test if on a Personal account, then roll out **10% → 50% → 100%** while monitoring Firebase Functions logs and Play Console Android Vitals.
