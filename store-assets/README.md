# VideoCrew Deployment & Store Assets (Generated via PixelPeas WebMCP)

All store listing icons, favicons, framed Google Play phone screenshots, and the Google Play feature graphic were generated locally in-browser via [PixelPeas](https://pixelpeas.com/) (`PixelPeasAgent` / WebMCP tools) from VideoCrew's official vector icon artwork (`source/videocrew_icon_1024.svg`).

## Ready to Upload to Google Play Console (`google-play/`)

| Play Console Field | File | Exact Size |
|---|---|---|
| **App icon** | `google-play/app-icon-512x512.png` | `512 × 512 px` (RGB PNG, 0% alpha) |
| **Feature graphic** | `google-play/feature-graphic-1024x500.png` | `1024 × 500 px` (RGB PNG) |
| **Phone screenshot 1** | `google-play/phone-screenshots/01_film_shot_by_shot_1080x1920.png` | `1080 × 1920 px` (9:16) |
| **Phone screenshot 2** | `google-play/phone-screenshots/02_hands_free_auto_zoom_1080x1920.png` | `1080 × 1920 px` (9:16) |
| **Phone screenshot 3** | `google-play/phone-screenshots/03_break_scripts_into_shots_1080x1920.png` | `1080 × 1920 px` (9:16) |
| **Phone screenshot 4** | `google-play/phone-screenshots/04_ai_directed_scripts_1080x1920.png` | `1080 × 1920 px` (9:16) |
| **Phone screenshot 5** | `google-play/phone-screenshots/05_rehearse_shot_by_shot_1080x1920.png` | `1080 × 1920 px` (9:16) |
| **Phone screenshot 6** | `google-play/phone-screenshots/06_pick_your_best_take_1080x1920.png` | `1080 × 1920 px` (9:16) |
| **Phone screenshot 7** | `google-play/phone-screenshots/07_one_tap_finished_video_1080x1920.png` | `1080 × 1920 px` (9:16) |
| **Wear OS screenshots (5)** | `google-play/wear-screenshots/04_wear_*.png` – `17_wear_*.png` | `454 × 454 px` (1:1) |
| **Store listing & Data Safety copy** | `google-play/STORE_LISTING_AND_COMPLIANCE.md` | Ready-to-paste copy & Play Console answers |

## Ready-to-Publish Legal Pages (`legal/`)
- `legal/privacy-policy.html` & `legal/privacy-policy.md` — Publish at `https://videocrew.app/privacy`
- `legal/terms-of-service.html` & `legal/terms-of-service.md` — Publish at `https://videocrew.app/terms`

## Full Icon Pack (`icons/`)
- `icons/android/playstore-icon-512x512.png` — Google Play 512×512 icon (validated: 1024×1024 source, square, 0% alpha, zero warnings).
- `icons/android/res/` — Complete `mipmap-mdpi` through `mipmap-xxxhdpi` raster adaptive/round launcher icons *(note: `app/src/main/res/` targets `minSdk = 33` and retains its crisp XML vector + Material You monochrome adaptive icons)*.
- `icons/web/` — Complete favicon & PWA icon pack for `videocrew.app` (`favicon.ico`, `favicon-16x16.png`, `favicon-32x32.png`, `apple-touch-icon.png`, `icon-192.png`, `icon-512.png`, `icon-maskable-*.png`, `manifest.webmanifest`, and `head-tags.html`).
- `icons/ios/Assets.xcassets/` — Modern Xcode 14+ single-size 1024×1024 AppIcon asset catalog (ready for a future iOS port).

## Suggested Play Store Listing Copy
- **App name:** `VideoCrew: Teleprompter Studio`
- **Short description:** `Shot-by-shot teleprompter, AI scripts & on-device auto-edit for Android + Wear`
