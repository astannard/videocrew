# VideoCrew Deployment & Store Assets (Staged Locally)

Store listing copy, framed Google Play phone screenshots, Wear OS screenshots, icons, and the Google Play feature graphic are staged here for manual upload to Google Play Console when you are ready to publish.

## Ready to Upload to Google Play Console (`google-play/`)

| Play Console Field | File | Exact Size |
|---|---|---|
| **App icon** | `google-play/app-icon-512x512.png` | `512 × 512 px` (RGB PNG, 0% alpha) |
| **Feature graphic** | `google-play/feature-graphic-1024x500.png` | `1024 × 500 px` (RGB PNG) |
| **Phone screenshot 1** | `google-play/phone-screenshots/01_film_shot_by_shot_1080x1920.png` | `1080 × 1920 px` (9:16 RGB PNG) |
| **Phone screenshot 2** | `google-play/phone-screenshots/02_3d_hook_titles_1080x1920.png` | `1080 × 1920 px` (9:16 RGB PNG) |
| **Phone screenshot 3** | `google-play/phone-screenshots/03_hands_free_auto_zoom_1080x1920.png` | `1080 × 1920 px` (9:16 RGB PNG) |
| **Phone screenshot 4** | `google-play/phone-screenshots/04_ai_directed_scripts_1080x1920.png` | `1080 × 1920 px` (9:16 RGB PNG) |
| **Phone screenshot 5** | `google-play/phone-screenshots/05_break_scripts_into_shots_1080x1920.png` | `1080 × 1920 px` (9:16 RGB PNG) |
| **Phone screenshot 6** | `google-play/phone-screenshots/06_pick_your_best_take_1080x1920.png` | `1080 × 1920 px` (9:16 RGB PNG) |
| **Phone screenshot 7** | `google-play/phone-screenshots/07_one_tap_finished_video_1080x1920.png` | `1080 × 1920 px` (9:16 RGB PNG) |
| **Phone screenshot 8** | `google-play/phone-screenshots/08_export_srt_vtt_wear_1080x1920.png` | `1080 × 1920 px` (9:16 RGB PNG) |
| **Wear OS screenshots (5)** | `google-play/wear-screenshots/04_wear_*.png` – `17_wear_*.png` | `454 × 454 px` (1:1) |
| **Store listing & Data Safety copy** | `google-play/STORE_LISTING_AND_COMPLIANCE.md` | Ready-to-paste copy & Play Console answers |

## Regenerating Store Graphics
To re-render all 8 framed phone screenshots, the 1024×500 feature graphic, and the `previews/` JPEGs after updating raw captures in `docs/design-handoff/screenshots/`:
```bash
python3 store-assets/scripts/generate_play_assets.py
```

## Ready-to-Publish Legal Pages (`legal/`)
- `legal/privacy-policy.html` & `legal/privacy-policy.md` — Published at `https://videocrew.app/privacy`
- `legal/terms-of-service.html` & `legal/terms-of-service.md` — Published at `https://videocrew.app/terms`

## Full Icon Pack (`icons/`)
- `icons/android/playstore-icon-512x512.png` — Google Play 512×512 icon (square, 0% alpha).
- `icons/android/res/` — Complete `mipmap-mdpi` through `mipmap-xxxhdpi` raster adaptive/round launcher icons.
- `icons/web/` — Complete favicon & PWA icon pack for `videocrew.app`.
- `icons/ios/Assets.xcassets/` — Modern Xcode 14+ single-size 1024×1024 AppIcon asset catalog (ready for a future iOS port).

## Suggested Play Store Listing Copy
- **App name:** `VideoCrew: Teleprompter Studio`
- **Short description:** `Shot-by-shot teleprompter, 3D hooks & on-device auto-edit for Android + Wear`
