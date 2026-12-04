# VideoProdPro — Design Handoff & Screen Flow Guide

This folder contains high-resolution PNG screenshots of all primary **Android Phone** (`1082×2402`, 420 dpi) and **Wear OS Companion** (`454×454` round display) screens rendered directly from Jetpack Compose previews using clean sample data.

---

## 1. End-to-End Creator Workflow

```mermaid
flowchart TD
    Hub["08 · Scenes Hub"] --> NewSheet["09 · New Scene Sheet"]
    Hub --> Shots["13 · Multi-Shot Breakdown"]
    Hub --> Script["14 · Script Reader"]
    Hub --> Settings["01 · Settings & Studio Plan"]

    NewSheet --> AiPrompt["10 · AI Script Studio (Prompt)"]
    AiPrompt -->|"Free trial exhausted / Upgrade"| Paywall["12 · Studio Subscription Paywall"]
    AiPrompt -->|"Generate Multi-Shot Script"| AiResult["11 · AI Script Studio (Visual VPML)"]
    AiResult -->|"Create Scene"| Hub

    Shots --> Script
    Shots -->|"Film Shot"| Prompter1["02 · Teleprompter (Direction Banners)"]
    Prompter1 -->|"Auto-Zoom / Silence Stop"| Prompter2["03 · Teleprompter (VPML Auto-Zoom)"]
    Prompter2 -->|"Take Saved"| Takes["15 · Takes Review & Best Take"]
    Takes -->|"Next Shot"| Prompter1
    Shots -->|"Assemble"| Assembly["16 · Assembly Studio (GPU Preview & Export)"]
```

---

## 2. Wear OS Companion Flow (Wrist Remote & Rear-Camera Viewfinder)

```mermaid
flowchart LR
    W1["04 · Wear Scenes List"] --> W2["05 · Record Prompt & Direction"]
    W2 -->|"Rear Camera Viewfinder"| W3["06 · Live Rear-Camera Viewfinder"]
    W3 -->|"Tap Record"| W4["17 · 3-2-1 Countdown Overlay"]
    W4 -->|"Recording Complete"| W5["07 · Take Saved / Next Scene / Reshoot"]
    W5 -->|"Next Scene"| W2
```

---

## 3. Complete Screen Inventory (`screenshots/`)

### Phone App — Core Creation & Scripting
| # | Screen | File | Notes for Designer |
|---|--------|------|--------------------|
| 08 | **Scenes Hub** | `screenshots/08_phone_scenes_hub.png` | Home screen showing grouped Multi-Shot Scene cards (shot progress bar, Script / Open Shots / Assemble) and standalone Scene cards (Auto-Zoom badge, START/CUE/END direction pills, Takes / Film). |
| 09 | **New Scene Sheet** | `screenshots/09_phone_create_scene_sheet.png` | Bottom sheet entry point highlighting **Create with AI**, plus Write/Paste, Single `.md/.txt` Import, and ZIP Pack Import. |
| 10 | **AI Script Studio — Prompt** | `screenshots/10_phone_ai_script_studio_prompt.png` | Full-screen modal with Managed Cloud AI trial quota bar (`Upgrade` CTA), Multi-Shot vs 3 Opening Hooks toggle, Topic/Notes fields, Target Length (`30s–90s`), and Delivery Tone chips. |
| 11 | **AI Script Studio — Visual VPML Result** | `screenshots/11_phone_ai_script_studio_visual_result.png` | Collapsed prompt header, `Visual Script` vs `Raw Markup` toggle, color-coded shot cards with inline START/ZOOM/CUE/END direction pills, and pinned Regenerate / Create Scene bar. |
| 12 | **Studio Subscription Paywall** | `screenshots/12_phone_studio_paywall.png` | Google Play Billing subscription sheet (`Studio Annual` 30% savings badge + `Studio Monthly`, 7-day free trial, Restore Purchases, and `Use Own API Key` BYOK escape hatch). |

### Phone App — Shot Prep, Filming & Post-Production
| # | Screen | File | Notes for Designer |
|---|--------|------|--------------------|
| 13 | **Multi-Shot Scene Breakdown** | `screenshots/13_phone_multi_shot_breakdown.png` | Drill-down view for a multi-shot script with completion bar, Read Script / Assemble actions, `Continue Filming — Shot N` primary CTA, and ordered `SHOT X/Y` cards. |
| 14 | **Shot-by-Shot Script Reader** | `screenshots/14_phone_script_reader.png` | Rehearsal & prep view with `Directions On / Spoken Only` and `Large Text` toggles, jump-to-shot chip, and inline direction/auto-zoom cue banners. |
| 02 | **Teleprompter — Direction Banners & Audio VU** | `screenshots/02_phone_teleprompter_direction_banners.png` | Live camera recording UI with floating teleprompter text, color-coded START/CUE/END direction overlays, live audio VU meter, and lens/mirror controls. |
| 03 | **Teleprompter — VPML Auto-Zoom & Silence Stop** | `screenshots/03_phone_teleprompter_vpml_autozoom.png` | Mid-take state showing automated VPML zoom pill (`1.25x`), active cue feedback, and silence auto-stop countdown indicator. |
| 15 | **Takes Review & Selection** | `screenshots/15_phone_takes_review.png` | Shot summary header with Reshoot / Next Shot flow + recorded Take cards featuring amber **Best Take • Used in Assemble** starring, duration/size metadata, Export to Photos, and Share. |
| 16 | **Assembly Studio** | `screenshots/16_phone_assembly_studio.png` | On-device Media3 assembly editor: live GPU video preview with `Graded / Original` compare badge, per-shot RangeSlider trim, Skin Tone & Color Match, Cut Tightness (`Tight / Natural / Relaxed`), Audio Loudness & Wind Filter, and Burned-in Captions / `.SRT` export. |
| 01 | **Settings — Studio Subscription & Pacing** | `screenshots/01_phone_settings_studio_subscription.png` | Subscription & AI Engine card, Teleprompter WPM & Cut Pacing sliders, Auto-Stop Silence, and default Assembly Studio presets. |

### Wear OS Companion App
| # | Screen | File | Notes for Designer |
|---|--------|------|--------------------|
| 04 | **Wear — Scenes List** | `screenshots/04_wear_scenes_list.png` | Circular watch home list synced from phone via Wear Data Layer. |
| 05 | **Wear — Record Prompt & Start Direction** | `screenshots/05_wear_record_prompt_direction.png` | Glanceable shot cue & START direction before triggering phone camera. |
| 06 | **Wear — Rear Camera Live Viewfinder** | `screenshots/06_wear_rear_camera_viewfinder.png` | Live streamed rear-camera framing preview with rule-of-thirds grid, camera flip, and one-tap Record button for solo filming with the phone's higher-quality rear lens. |
| 17 | **Wear — 3-2-1 Countdown Overlay** | `screenshots/17_wear_countdown_viewfinder.png` | Large high-contrast countdown overlay with cancel button over the live viewfinder. |
| 07 | **Wear — Take Complete Actions** | `screenshots/07_wear_take_complete_actions.png` | Post-take wrist confirmation allowing instant **Next Scene** or **Reshoot** without walking back to the tripod. |

---

## 4. Visual System & Semantic Color Tokens
- **Dark-first Studio Palette**: Low-glare dark surfaces to avoid screen reflection in the creator's eyes/glasses during teleprompter filming.
- **Semantic Direction Pills**:
  - **START Direction**: Amber (`DirectionStartAmber`) — physical pose / gaze setup before speaking.
  - **INLINE CUE / Transition**: Violet (`DirectionCueViolet`) — mid-sentence gesture, look-off, or beat shift.
  - **END / EXIT Direction**: Cyan (`DirectionEndCyan`) — end hold / exit action for clean jump-cut transitions.
  - **AUTO-ZOOM / Ready / Completed**: Studio Green/Teal (`StudioTertiary`) — automated camera punch-ins, filmed progress completion, and graded preview state.
- **Privacy Guarantee**: All video recording, GPU color grading, loudness normalization, silence trimming, and `.SRT` caption generation run 100% on-device.
