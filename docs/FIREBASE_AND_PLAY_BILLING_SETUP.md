# VideoProdPro — Managed Cloud AI & Google Play Billing Setup Guide

This guide takes the already-wired Android app (`PlayBillingManager`, `EntitlementRepository`, `ManagedAiClient`, `StudioPaywallSheet`) and Firebase backend (`backend/firebase/`) live in ~10 minutes.

> **Cross-platform / iOS note:** The `generateScript` HTTPS JSON contract, Firebase Auth, Firebase App Check (Play Integrity on Android / App Attest on iOS), Firestore entitlement schema, and canonical SKU IDs (`videoprodpro_studio_monthly`, `videoprodpro_studio_annual`, `videoprodpro_pro_unlock`) are intentionally platform-agnostic so a future iOS + Apple Watch app can share the same backend cleanly. See **Section 2.6** in `docs/PRODUCT_AND_MONETIZATION_ROADMAP.md`.

> **Good news for local development:** Until you complete these steps, the app continues to build cleanly and use your personal BYOK Gemini API key (in *Settings → Advanced*) with zero interruption.

---

## 1. Create / Select Your Firebase Project & Deploy Backend

Run these commands from `backend/firebase/`:

```bash
cd backend/firebase

# 1. Authenticate Firebase CLI
npx -y firebase-tools@latest login

# 2. Create a new Firebase project (or run `use <existing-project-id>`)
npx -y firebase-tools@latest projects:create videoprodpro-studio --display-name "VideoProdPro Studio"
npx -y firebase-tools@latest use videoprodpro-studio
```

> Enable the **Blaze (pay-as-you-go)** billing plan in the Firebase Console for Cloud Functions v2 & Secret Manager (still within free tier for early usage).

### Enable Firebase Services
1. **Authentication** → Sign-in method → enable **Anonymous** sign-in.
2. **Firestore Database** → create a database (e.g., `europe-west2` / London to match the function region).
3. **App Check** → register Android app `com.uppergrades.videoprodpro` with **Play Integrity** provider (and add your debug SHA-256 / debug token for local testing).

### Store Your Gemini API Key in Secret Manager & Deploy
```bash
cd backend/firebase

# Install Cloud Functions dependencies & verify TypeScript build
npm --prefix functions install
npm --prefix functions run build

# Store your server-side Gemini API key (NEVER put this in the Android APK)
npx -y firebase-tools@latest functions:secrets:set GEMINI_API_KEY

# Deploy Firestore security rules & Cloud Functions
npx -y firebase-tools@latest deploy --only firestore:rules,functions
```

Copy the deployed `generateScript` HTTPS URL from the deploy output (e.g. `https://generatescript-xxxxxxxxxx-nw.a.run.app`).

---

## 2. Connect the Android App (Zero Code Edits Required)

### A. Download `app/google-services.json` via Firebase CLI
```bash
# Register Android app if not already registered
npx -y firebase-tools@latest apps:create ANDROID com.uppergrades.videoprodpro \
  --display-name "VideoProdPro" \
  --project videoprodpro-studio

# Fetch google-services.json directly into app/
npx -y firebase-tools@latest apps:sdkconfig ANDROID <YOUR_ANDROID_APP_ID> \
  --project videoprodpro-studio > app/google-services.json
```

`app/build.gradle.kts` automatically detects `app/google-services.json` and applies the `com.google.gms.google-services` plugin!

### B. Configure the Managed AI Endpoint URL
Add this single line to your project's `local.properties` (git-ignored) or pass `-PMANAGED_AI_ENDPOINT_URL=...` in CI/release builds:

```properties
managedAiEndpointUrl=https://generatescript-xxxxxxxxxx-nw.a.run.app
```

*(You can also test a live or emulator URL at runtime via **Settings → AI Scripting Engine → Advanced → Managed Cloud Proxy URL**.)*

---

## 3. Create Subscriptions in Google Play Console

In Google Play Console → **Monetize with Play → Products**:

1. **Subscriptions** (matching `BillingCatalog` in `BillingModels.kt`):
   - Product ID: `videoprodpro_studio_monthly`
     - Base plan: Monthly auto-renewing (e.g., **£4.99 / $5.99 per month**)
     - Optional Offer: **7-day free trial** (`P7D`)
   - Product ID: `videoprodpro_studio_annual`
     - Base plan: Yearly auto-renewing (e.g., **£39.99 / $49.99 per year**)
     - Optional Offer: **7-day free trial** (`P7D`)
2. **One-time products** (optional):
   - Product ID: `videoprodpro_pro_unlock` (e.g., **£19.99 / $24.99** one-time on-device Pro unlock)
3. **Server-Side Receipt Verification & RTDN**:
   - In Google Cloud Console, enable the **Google Play Android Developer API**.
   - In Google Play Console → **Users and permissions**, invite your Firebase Cloud Functions service account (`<project-id>@appspot.gserviceaccount.com` or default Compute service account) with **View financial data** + **Manage orders and subscriptions**.
   - Create a Pub/Sub topic named `play-billing-rtdn` in Google Cloud and link it under **Monetization setup → Real-time developer notifications** in Play Console.

---

## 4. Quick Verification Checklist
- [ ] New user (no BYOK key): opens **AI Script Studio**, sees `Free Trial · 5/5 AI scripts left`, generates 5 scripts with zero API key setup.
- [ ] 6th script triggers `HTTP 402 QUOTA_EXCEEDED` → opens `StudioPaywallSheet` automatically.
- [ ] License tester purchases `videoprodpro_studio_monthly` via Play Billing → entitlement upgrades to `Studio · 200/200 AI scripts left`.
- [ ] Power user adds personal Gemini key in **Settings → Advanced** → BYOK works independently without consuming Studio credits.
