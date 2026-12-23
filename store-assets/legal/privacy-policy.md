# VideoCrew Privacy Policy

**Last updated:** December 23, 2026  
**Publisher:** UpperGrades ("we", "us", "our")  
**App:** VideoCrew (`com.uppergrades.videocrew`) for Android & Wear OS  
**Website:** https://videocrew.app  
**Contact:** support@videocrew.app

---

## 1. The Short Version (Privacy by Design)

VideoCrew is built for **100% on-device video and audio production**:

- **Your video recordings, audio tracks, intros, outros, music beds, and final exported videos never leave your device.** All filming, teleprompting, auto-zoom, silence cropping, GPU color grading, loudness normalization, and caption rendering run locally on your phone.
- **No ads and no data selling.** We do not show third-party ads, sell personal data, or track you across other apps or websites.
- **Only optional cloud features touch the network** — specifically AI Script Generation, Google Play subscription verification, optional Google Drive script sync, and anonymous app analytics.

---

## 2. Information We Collect & How It Is Used

### A. Data That Stays Strictly On Your Device
- **Videos, Audio & Media Files:** Recorded takes, imported intro/outro clips, background music tracks, exported `.mp4` videos, and `.srt` subtitle files are stored locally in app-private storage or your device's Photos gallery (`Movies/VideoCrew`) when you choose to save them. We cannot see or access these files.
- **Scripts, Projects & Preferences:** Your scenes, multi-shot scripts, custom Script Voices, project workspaces, and teleprompter settings are stored locally on your device.
- **Wear OS Companion Data:** If you pair a Wear OS watch, scene titles, recording controls, and temporary low-resolution viewfinder frames travel directly between your phone and watch over Google Play Services' encrypted local Wearable Data Layer — never to our servers.
- **Optional Personal Gemini API Key (BYOK):** If you enter your own Gemini API key in *Settings → Advanced*, it is stored locally on your device and sent only to Google's Gemini API when you request an AI script.

### B. Data Processed When You Use Cloud Features
- **Anonymous Account & Device Anti-Abuse Identifier:** To manage your 5 free Pro trial AI script runs and VideoCrew Pro subscription quota without forcing account registration, VideoCrew uses **Firebase Anonymous Authentication**, **Firebase App Check (Google Play Integrity)**, and a one-way **SHA-256 hash** of your app-scoped Android ID. We do not collect your name, email address, or phone number for core app usage.
- **AI Script Prompts & Script Text (Optional):** When you use Managed Cloud AI Scripting (such as *AI Script Studio*, *Auto-Direct*, *Rewrites*, or *Opening Hooks*), the topic notes, script text, and voice/tone parameters you submit are sent over HTTPS to our Cloud Function proxy (hosted in `europe-west2`, London) and forwarded ephemerally to Google's Gemini API to generate your script. We do **not** permanently store your script prompts or generated scripts on our servers, and we do not use your scripts to train AI models.
- **Subscriptions & Purchase Receipts:** VideoCrew Pro subscriptions are processed exclusively by **Google Play Billing**. We receive non-financial purchase tokens and subscription status notifications from Google Play to verify your entitlement and sync your monthly AI script quota in Cloud Firestore. We never receive or store your credit card or payment details. To link a purchase to your anonymous account, the app passes your anonymous Firebase user ID to Google Play as the purchase's account identifier; it contains no personal details.
- **Optional Google Drive Sync (VideoCrew Pro):** If you explicitly connect Google Drive, VideoCrew requests read-only access (`drive.readonly`) solely to list and import script files (`.txt`, `.md`, `.vpml`, `.xml`, `.zip`) from your chosen `VideoCrew` folder and its first-level project subfolders. Files are imported locally onto your device and are never uploaded to VideoCrew servers. VideoCrew's use and transfer of information received from Google APIs adheres to the [Google API Services User Data Policy](https://developers.google.com/workspace/terms/api-services-user-data-policy), including the Limited Use requirements.
- **Product Analytics:** We use **Firebase Analytics** to record high-level, non-personal product events (such as trial runs used and upgrade funnel events) so we can understand feature usage and improve the app.

---

## 3. Device Permissions We Request

| Permission | Why We Need It |
|---|---|
| **Camera (`CAMERA`)** | Record video takes in the teleprompter studio and stream the live rear-camera viewfinder to your paired Wear OS watch. |
| **Microphone (`RECORD_AUDIO`)** | Record voice audio with your takes, drive the live mic VU meter, and detect silence for auto-stop and silence cropping. |
| **Bluetooth / Audio Settings (`BLUETOOTH_CONNECT`, `MODIFY_AUDIO_SETTINGS`)** | Detect and route audio from external Bluetooth or USB wireless microphones (such as DJI Mic or RØDE Wireless). |
| **Internet (`INTERNET`)** | Optional Managed Cloud AI scripting, Google Play Billing verification, optional Google Drive script sync, and anonymous analytics. |

---

## 4. Third-Party Service Providers

We rely on trusted Google infrastructure to operate optional cloud features:
- **Google Play Billing** — subscription checkout and renewals ([Google Privacy Policy](https://policies.google.com/privacy))
- **Firebase (Google Cloud — `europe-west2`)** — Anonymous Auth, Cloud Firestore (entitlement & quota counters), Cloud Functions, App Check (Play Integrity), and Firebase Analytics ([Firebase Privacy & Security](https://firebase.google.com/support/privacy))
- **Google Gemini API** — ephemeral AI script generation when you tap an AI scripting action
- **Google Drive API** — optional read-only script import when explicitly connected by you

---

## 5. Data Retention & Deletion

- **On-device data:** Delete individual takes, scenes, projects, or uninstall VideoCrew at any time to permanently erase all local data. Videos you explicitly saved to Photos remain in your device gallery until you delete them there.
- **Server-side entitlement & quota records:** Anonymous Firebase UID entitlement documents and hashed trial counters are retained while your subscription or trial record is active so we can honor purchases and prevent trial abuse.
- **Requesting data deletion:** To request deletion of your anonymous cloud entitlement record or any support correspondence, email **support@videocrew.app** with the subject *"VideoCrew Data Deletion Request"*. You can also disconnect Google Drive access at any time from VideoCrew's Drive sheet or your [Google Account Third-Party Access](https://myaccount.google.com/permissions) settings.

---

## 6. Children's Privacy

VideoCrew is not directed to children under 13 (or the applicable age of digital consent in your country, such as 16 in parts of the EEA/UK). We do not knowingly collect personal information from children.

---

## 7. Your Privacy Rights (UK, EEA & US/California)

Depending on where you live (including under UK GDPR, EU GDPR, and CCPA/CPRA), you may have the right to access, correct, export, or request deletion of data associated with you, and to object to or restrict certain processing. Contact **support@videocrew.app** and we will respond within 30 days.

---

## 8. Changes to This Policy

We may update this Privacy Policy as VideoCrew evolves. The "Last updated" date at the top will reflect the latest version, and material changes will be noted in the app or on `https://videocrew.app/privacy`.

---

## 9. Contact Us

If you have questions about privacy or data handling in VideoCrew, contact us at:  
**UpperGrades**  
Email: **support@videocrew.app**  
Website: **https://videocrew.app**
