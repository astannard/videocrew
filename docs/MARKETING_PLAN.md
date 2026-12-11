# VideoCrew — Marketing & Go-To-Market Plan

> **Product:** VideoCrew (`com.uppergrades.videocrew`) — Android + Wear OS Solo Video Production Studio  
> **Pricing:** Free tier + **VideoCrew Pro** (`£4.99 / $5.99/mo` or `£39.99 / $49.99/yr`, 7-day free trial)  
> **Related Docs:** `docs/PRODUCT_AND_MONETIZATION_ROADMAP.md`, `docs/LAUNCH_CHECKLIST.md`, `docs/design-handoff/DESIGN_HANDOFF.md`

---

## 1. Positioning, Brand Voice & Core Messaging

**Category:** Solo Video Production Studio for Android & Wear OS  
**One-line hook:** *From rough notes to a finished, subtitled video—shot by shot, on your phone, without touching a video editor.*

### Brand Voice Guidelines
- Calm, practical, studio-grade tone (no hype or exclamation-mark clutter).
- Always refer to the product as **VideoCrew** and the paid subscription as **VideoCrew Pro** (never internal names like `VideoProdPro`, `Prod Pro`, or `VPML`).
- **Be accurate about captions:** VideoCrew generates **script-synced burned-in captions & `.srt` export** from your teleprompter script (`SubtitleGenerator`), not AI speech-to-text transcription. Highlight its real advantages—100% offline, instant, and exact spelling on names/technical terms—without misleading users who ad-lib heavily off-script.

### Competitive Positioning

| Competitor | Their Weakness | VideoCrew's Counter-Position |
|---|---|---|
| **CapCut / InShot** | Timeline-editor complexity; cloud-heavy; $19.99/mo Pro paywall & content-licensing pushback. | Zero timeline editing. Film shot-by-shot and auto-assemble with silence crop, loudness match, LUTs, and captions. |
| **BIGVU / Teleprompter apps** | Expensive subscriptions (~$25/mo); cloud upload waits; single-take walls of text; frequent crash/bloat reviews. | 100% on-device video & audio processing (fast, private, no upload waits), shot-by-shot teleprompter, and manual Split/Merge Shot included free. |
| **iOS-first creator tools** | Android + Wear OS users are treated as an afterthought. | Built natively for Android with live **Wear OS rear-camera viewfinder/controls** and **DJI Mic / USB-C / Bluetooth** live VU metering. |

### Three Messaging Pillars
1. **Shoot in bites, not marathons:** Write or import a script, split it into shots at the cursor (free), or use **AI Auto-Direct** (Pro) to break ideas into multi-shot scripts with framing and zoom cues.
2. **Sound like yourself, consistently:** Choose or customize a **Script Voice** (6 editable built-in voices + unlimited custom voices), locked per scene with one-tap whole-scene rewrites.
3. **Zero-editor finish, 100% on-device:** Asymmetric silence auto-crop (`Tight / Natural / Relaxed`), shot-to-shot white-balance/exposure matching, skin-tone/warmth GPU LUTs, `-16 dBFS` loudness matching, 85 Hz wind filter, auto-ducking music, and script-synced burned-in captions + `.srt` export. Footage never leaves your phone.

---

## 2. Market Size & Android Benchmarks

- **Broad Mobile Video Editing Apps:** ~$1.2B–$1.5B/year globally (2026), growing ~10% annually.
- **Dedicated Mobile Teleprompter Apps:** ~$150M/year globally, growing ~9–10% annually as solo creators replace hardware rigs with smartphone workflows.

### Google Play Competitor Benchmarks (Public Estimates)

| Android Competitor | Model & Price | Est. Android Installs/mo | Est. Android Revenue/mo |
|---|---|---|---|
| **BIGVU** *(closest workflow match)* | Freemium + Sub (~$25/mo) | ~45K–80K | **~$80,000/mo** |
| **Teleprompter.com** | Freemium + Sub | ~38K | **~$9,000/mo** |
| **Elegant Teleprompter Pro** | One-time ($3.99) | ~770 (Free gets ~100K/mo) | **~$3,100/mo** |

### Strategic Takeaways
- **Viable solo-indie scale:** You do not need mass-market scale to build a strong business. **500–2,000 annual VideoCrew Pro subscribers** at `£39.99 / $49.99/yr` generates **£20,000–£80,000/year** at >90% gross margin.
- **Platform reality (Android first, iOS later):** Creator apps typically earn 4–6x more on iOS than Android (e.g., BIGVU's mobile revenue is roughly ~86% iOS / ~14% Android). Android is an ideal beachhead because competition is thinner and Wear OS + DJI Mic is underserved; if Android validates demand, an iOS + Apple Watch version later is a major revenue multiplier.

---

## 3. Target Audience Rollout (Wedge First, Expand Second)

1. **Wedge 1 — Educators, Tutors & Course Creators (Months 1–2)**
   - *Why:* Authentic dogfooding advantage with real teaching/revision videos. Educators prioritize clarity (*Clear Teacher* voice), speed, and zero editing overhead.
   - *Hook:* Record a polished 3-minute lesson in 10 minutes between classes—no Premiere, no cloud uploads.
2. **Wedge 2 — Android Gear & Wear OS Creators (Months 1–3)**
   - *Why:* Pixel/Samsung + Galaxy Watch/Pixel Watch + DJI Mic owners are actively underserved and eager to share gear workflows. Low SEO/search competition.
   - *Hook:* Film solo with your phone's superior rear camera using a live Wear OS viewfinder, wrist reshoot/next-shot controls, and live DJI Mic VU levels.
3. **Wedge 3 — Founders, Coaches & LinkedIn Talking-Head Creators (Months 3–6)**
   - *Why:* High willingness to pay (`£39.99 / $49.99/yr` is negligible for business creators when it saves 2–3 hours per video).
   - *Hook:* Turn rough bullet points into executive-ready LinkedIn/YouTube videos in your own tone (*Professional Business* / *Direct & No-Nonsense*).

---

## 4. Google Play Store Optimization (ASO) & Conversion

- **App Title (30 chars max):** `VideoCrew: Teleprompter Studio`
- **Short Description (80 chars max):** `Shot-by-shot teleprompter, AI scripts & on-device auto-edit for Android + Wear.`
- **Primary Keyword Clusters:** `teleprompter for android`, `wear os camera remote`, `auto edit talking head video`, `video script teleprompter`, `dji mic android camera`, `script synced captions offline`.

### Screenshot Storyboard (6–8 Frames)
Reuse and frame the Compose captures in `docs/design-handoff/screenshots/`:
1. **Hero:** Shot-by-shot teleprompter + rear camera framing (*"Film shot by shot. Never memorize a script again."*)
2. **Wear OS Companion:** Phone + Watch side-by-side (*"Control your rear camera from your wrist."*)
3. **Script & Split/Merge Shot:** Clean editor + Split Shot action (*"Break any script into effortless takes."*)
4. **Script Voices (Pro):** Voice selector + 1-tap rewrite (*"Write in your voice—6 presets or your own."*)
5. **Auto-Assembly:** Silence crop, loudness, LUTs, script-synced captions (*"Finished video in one tap. No timeline."*)
6. **100% On-Device Privacy:** Local processing + DJI Mic VU meter (*"Footage never leaves your phone."*)

### Play Store Preview Video (30s)
Film the entire promo **inside VideoCrew itself**. End on a 2-second closing card:  
*"Scripted, prompted, and assembled 100% on-device in VideoCrew."*

---

## 5. Channel Strategy (Ranked by Solo-Founder ROI)

### Priority 1 — Founder-Led Tutorials & Dogfooding Engine (Cost: £0)
Your product creates your marketing content. Publish **2–3 short vertical videos/week (30–60s)** across YouTube Shorts, TikTok, Instagram Reels, and LinkedIn, plus **2–3 evergreen YouTube search tutorials/month**—all produced in VideoCrew.

Split content into two distinct buckets:
- **Bucket A — Problem-First Tutorials (Discovery for Strangers):**  
  People don't search *"VideoCrew tutorial"* before discovering you. Target searchable pain points and demonstrate the solution using VideoCrew:
  - *"How to film yourself solo using your Android rear camera"*
  - *"How to read a teleprompter without looking robotic"*
  - *"How to film a 3-minute YouTube/LinkedIn video in 10 minutes with zero editing"*
  - *"Best Galaxy Watch / Pixel Watch camera remote for solo filming"*
  - *"Best Android camera app for DJI Mic 2"*
- **Bucket B — 60-Second Product Micro-Demos (Conversion & Retention):**  
  One clear visual payoff per clip:
  - **Split-screen Before/After:** Raw takes with pauses & uneven audio → 1-tap VideoCrew assembly with tight silence crop, `-16 dBFS` loudness, warmth LUT, and script-synced captions.
  - **Wear OS "Magic Moment":** Phone facing away on a tripod, framing and hitting Reshoot/Next Shot from a watch.
  - **Voice Comparison Demo:** Same 30-second topic rewritten live in 1 tap (*Clear Teacher* → *Punchy Short-Form* → *Professional Business*).
  - **Workflow Speedrun:** Timer on screen from rough notes → Split Shot / AI Auto-Direct → 4 takes → finished export in under 4 minutes.

---

### Priority 2 — Founding Creators Beta & Community Launches (Cost: £0)
Turn Google Play's **14-day / 12-tester Closed Test** requirement into an early-adopter growth engine:
- Recruit **25–30 Founding Testers** (2x the 12-tester minimum for safety) from teaching/edtech groups, LinkedIn contacts, `r/WearOS`, `r/androidapps`, `r/NewTubers`, and DJI Mic / Pixel / Galaxy Watch communities.
- Offer **3–6 months of VideoCrew Pro free** via Play promo codes in exchange for filming 1 real video, reporting device/mic bugs, and sharing an honest review on launch day.
- Tailor community launch posts by value (never spam copy-paste):
  - `r/WearOS`: Live rear-camera viewfinder & wrist take controls.
  - `r/androidapps`: 100% on-device processing, generous free tier (Split/Merge Shot, teleprompter, external mic), transparent indie pricing.
  - `r/NewTubers` / `r/SmallYTChannel`: Shot-by-shot filming workflow that eliminates editing burnout.
  - **Product Hunt:** Lead with the "Android + Wear OS on-device solo studio" positioning and a 60-second demo filmed in VideoCrew.

---

### Priority 3 — Partnering with Video Pros & Filming Coaches (Cost: £0 Upfront)
Target **micro-to-mid creators (5K–50K subscribers/followers)** who teach smartphone filmmaking, LinkedIn video, YouTube growth, online course creation, or Android gear.

**Avoid upfront flat sponsorship fees** ($500–$2,000/video rarely breaks even for a £39.99/yr app). Use a 3-tier zero-risk model instead:
1. **Zero-pressure seeding:** Send 20–30 creators a free 1-year VideoCrew Pro promo code plus a personalized 45-second video showing how VideoCrew fits their specific rig (e.g., Pixel + Watch or DJI Mic).
2. **Course-perk partnerships (highest ROI):** Offer filming, YouTube, and LinkedIn coaches a **"Free 30-day VideoCrew Pro trial or 25% off for your students"** bonus for their paid courses or newsletters. Coaches gain an instant value-add for their students, and VideoCrew reaches motivated buyers.
3. **Affiliate / revenue share (30–40% of Year 1 net):** Tracked promo codes or UTM links—zero upfront risk, ongoing incentive for creators to keep featuring VideoCrew.

---

### Priority 4 — Paid User Acquisition (UA) Ads (Month 2–3+, Only After Organic Validation)

Do **not** run paid user-acquisition ads on Day 1. With VideoCrew Pro at `£39.99/yr` (~£34 net after Google Play's 15% fee), break-even depends strictly on install-to-paid conversion:

| Install → Paid Conversion | Net Year-1 Revenue per Install | Max Break-Even CPI | Typical UK/US Paid CPI | Outcome |
|---|---|---|---|---|
| **2%** *(average utility app)* | £0.68 | £0.68 | £1.50–£3.50 | Loses money |
| **4%** *(solid freemium app)* | £1.36 | £1.36 | £1.50–£3.50 | Break-even / slight loss |
| **8%** *(strong onboarding + annual trial)* | £2.72 | £2.72 | £1.50–£3.50 | **Profitable to scale** |

#### Paid Ad Channel Ranking (Once Conversion Is Proven)
1. **Google App Campaigns (Play Store Search) — Best first paid test:** Captures high-intent searches (`teleprompter`, `video script app`, `auto captions`, `wear os camera`). Bid on Firebase in-app events (`trial_started` / `subscription_purchased`), not raw installs.
2. **TikTok / Instagram Reels / YouTube Shorts Ads — Boost proven winners only:** Never pay to run an untested ad creative. Post 15–20 organic videos first; put £5–£10/day behind the single video that already went viral organically and drew *"What app is that?"* comments.
3. **Reddit Ads (`r/WearOS`, `r/NewTubers`, `r/androidapps`, `r/videography`):** Low-cost niche testing when written as a transparent indie-dev demo.
4. **Broad Facebook / Display Network:** Skip early; too broad for profitable Android creator CPIs.

#### Capped Month 2–3 Paid Ad Test Protocol (£300 Total)
Wait until Play Store rating is 4.3+ stars and Firebase Analytics reliably tracks trials and purchases:
1. Target **Tier-1 English markets only** (UK, US, Canada, Australia).
2. Split **£300 over 14 days**:
   - £150 on Google App Campaign (Search-focused, Android only).
   - £150 boosting your top-performing organic Short/Reel.
3. **14-day go/no-go gate:**
   - **Cost per paid subscriber < £30** (or cost per 7-day trial < £12 at ~40% trial-to-paid) → **Scale gradually.**
   - **Above threshold** → Pause ads immediately and fix the highest drop-off point in the funnel (Store page → First recording → First export → Paywall) before re-testing.

---

## 6. 90-Day Rollout Timeline

### Phase 1: Pre-Launch & Founding Creators Beta (Weeks 1–3)
- Launch a clean 1-page website (`videocrew.app`) with a 30s demo video, waitlist form, and Play-required `/privacy` and `/terms` pages.
- Recruit 25–30 Founding Creators into the 14-day Google Play Closed Test.
- Fix real-device camera/mic edge cases, collect 5–8 testimonials, and prepare Play Store screenshots + preview video.
- Film and bank your first 6–8 short vertical demos + 2 evergreen YouTube tutorials using VideoCrew.

### Phase 2: Public Launch Week (Week 4)
- **Day 1 (Soft Go-Live):** Promote Closed Test → Production; notify Founding Testers & waitlist so initial ratings and installs land first.
- **Day 2–3:** Launch on Product Hunt and post tailored demos in `r/WearOS`, `r/androidapps`, and `r/NewTubers`.
- **Day 4–7:** Begin micro-creator seeding (15–20 Android tech, Wear OS, educator, and filming-coach channels with free 1-year VideoCrew Pro codes).

### Phase 3: Compounding Growth & Funnel Tuning (Weeks 5–12)
- Trigger Google Play's **In-App Review API** right after a user exports their first or second assembled video.
- Tune contextual Pro paywall moments (**AI Auto-Direct**, **Script Voices**, **Rewrite Scene**) with the annual plan (`£39.99 / $49.99/yr`, 7-day trial) highlighted by default.
- Double down on top-performing YouTube/Short tutorial formats and expand coaching course-perk partnerships.
- Once organic conversion metrics clear targets, run the capped £300 paid ad test.

---

## 7. Budget, Unit Economics & Weekly KPIs

- **Months 1–3 Paid Ad Budget:** £0 (defer paid UA until organic conversion is proven).
- **Initial Cash Outlay (~£50–£150):** Domain/hosting (`videocrew.app`) + Google Play Console $25 registration fee.
- **Net Margin:** >90% after Google Play's 15% small-developer fee (~£33 / ~$41 net per annual subscriber) and low Gemini/Firebase API costs.

### Weekly Metrics Dashboard (Play Console + Firebase Analytics)

| Metric | Target | Action if Below Target |
|---|---|---|
| **Play Store Listing Conversion** | >25% | Improve icon, first 3 screenshots, and 30s preview video. |
| **48h Activation** *(≥1 shot recorded & ≥1 video exported)* | >30% | Simplify onboarding, pre-load a 3-shot sample scene, reduce friction to first take. |
| **Free → 7-Day Trial Start Rate** | 8–15% of active users | Improve contextual previews on AI Auto-Direct & Script Voices. |
| **Trial → Paid Conversion** | 35–50% | Ensure users experience an AI script + voice rewrite + full assembly during days 1–3. |
| **Day-30 Retention** | Track trend upward | Focus on workflow reliability and repeat-filming speed before scaling acquisition. |
