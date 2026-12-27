#!/usr/bin/env python3
"""
Generate cinema-dark Google Play Store screenshots (8 x 1080x1920 RGB PNG),
feature graphic (1024x500 RGB PNG), and lightweight preview JPEGs for VideoCrew.

Uses headless Google Chrome to render crisp HTML/CSS/SVG layouts with VideoCrew's
official dark director's palette (#0E1117, #171C24, #5BC4FF, #F5B82E, #3DD68C, #D39BF0),
then converts all outputs to strict 24-bit RGB PNG (0% alpha) via Pillow for Play Console.
"""

from __future__ import annotations

import base64
import html
import os
import subprocess
import tempfile
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
RAW_DIR = ROOT / "docs" / "design-handoff" / "screenshots"
GP_DIR = ROOT / "store-assets" / "google-play"
PHONE_OUT_DIR = GP_DIR / "phone-screenshots"
PREVIEWS_DIR = ROOT / "store-assets" / "previews"
APP_ICON_PATH = GP_DIR / "app-icon-512x512.png"
WEAR_VIEWFINDER_PATH = GP_DIR / "wear-screenshots" / "06_wear_rear_camera_viewfinder.png"

CHROME_BIN = "/usr/bin/google-chrome"


def img_data_uri(path: Path) -> str:
    raw = path.read_bytes()
    ext = path.suffix.lower().lstrip(".")
    mime = "image/png" if ext == "png" else f"image/{ext}"
    return f"data:{mime};base64,{base64.b64encode(raw).decode('ascii')}"


SHARED_CSS = """
@import url('https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&family=Manrope:wght@700;800&display=swap');

:root {
  --bg: #0E1117;
  --surface: #171C24;
  --raised: #1F2733;
  --line: #2C3644;
  --ink: #F2F5F9;
  --muted: #9AA6B6;
  --sky: #5BC4FF;
  --amber: #F5B82E;
  --lilac: #D39BF0;
  --emerald: #3DD68C;
  --cyan: #2EC4D6;
  --rec: #FF3B5C;
  --disp: 'Manrope', 'Liberation Sans', 'Nimbus Sans', 'DejaVu Sans', sans-serif;
  --text: 'Inter', 'Liberation Sans', 'Nimbus Sans', 'DejaVu Sans', sans-serif;
}

* { box-sizing: border-box; margin: 0; padding: 0; }
html, body {
  width: 100%;
  height: 100%;
  overflow: hidden;
  background: var(--bg);
  color: var(--ink);
  font-family: var(--text);
  -webkit-font-smoothing: antialiased;
}
"""


def build_standard_slide_html(
    *,
    eyebrow: str,
    headline_html: str,
    subtitle: str,
    accent: str,
    accent_glow: str,
    screenshot_uri: str,
    chips: list[tuple[str, str]],
    wear_uri: str | None = None,
    custom_phone_inner_html: str | None = None,
) -> str:
    chips_html = "".join(
        f'<span class="chip" style="border-color:{c}55;background:{c}16;color:#F2F5F9;">'
        f'<i class="cdot" style="background:{c};"></i>{html.escape(label)}</span>'
        for label, c in chips
    )

    wear_html = ""
    if wear_uri:
        wear_html = f"""
        <div class="wear-dock">
          <div class="wear-ring">
            <img src="{wear_uri}" alt="Wear OS viewfinder" />
          </div>
          <div class="wear-label">Wear OS<br/>Remote</div>
        </div>
        """

    phone_inner = (
        custom_phone_inner_html
        if custom_phone_inner_html is not None
        else f'<img class="screen-img" src="{screenshot_uri}" alt="" />'
    )

    return f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8" />
<style>
{SHARED_CSS}
.canvas {{
  position: relative;
  width: 1080px;
  height: 1920px;
  background:
    radial-gradient(900px 680px at 50% -60px, {accent_glow}, transparent 68%),
    radial-gradient(760px 760px at 88% 72%, rgba(91, 196, 255, 0.08), transparent 64%),
    linear-gradient(180deg, #0E1117 0%, #0B0E14 100%);
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 68px 64px 0;
  overflow: hidden;
}}

/* Subtle camera-monitor framing reticles */
.reticle {{
  position: absolute;
  width: 28px;
  height: 28px;
  border-color: rgba(242, 245, 249, 0.10);
  border-style: solid;
  pointer-events: none;
}}
.r-tl {{ top: 34px; left: 34px; border-width: 2px 0 0 2px; }}
.r-tr {{ top: 34px; right: 34px; border-width: 2px 2px 0 0; }}
.r-bl {{ bottom: 34px; left: 34px; border-width: 0 0 2px 2px; }}
.r-br {{ bottom: 34px; right: 34px; border-width: 0 2px 2px 0; }}

.header {{
  width: 100%;
  text-align: center;
  display: flex;
  flex-direction: column;
  align-items: center;
  z-index: 2;
}}

.eyebrow {{
  display: inline-flex;
  align-items: center;
  gap: 10px;
  padding: 10px 22px;
  border-radius: 999px;
  border: 1px solid {accent}55;
  background: {accent}1A;
  color: {accent};
  font-size: 20px;
  font-weight: 700;
  letter-spacing: 0.11em;
  text-transform: uppercase;
  margin-bottom: 28px;
}}
.eyebrow-dot {{
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: {accent};
  box-shadow: 0 0 14px {accent};
}}

h1 {{
  font-family: var(--disp);
  font-weight: 800;
  font-size: 74px;
  line-height: 1.06;
  letter-spacing: -0.032em;
  color: var(--ink);
  max-width: 940px;
  margin-bottom: 22px;
}}
h1 .hl {{ color: {accent}; }}

.sub {{
  font-size: 29px;
  line-height: 1.4;
  font-weight: 500;
  color: var(--muted);
  max-width: 880px;
  margin-bottom: 28px;
}}

.chips {{
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 12px;
  margin-bottom: 40px;
}}
.chip {{
  display: inline-flex;
  align-items: center;
  gap: 9px;
  padding: 9px 18px;
  border-radius: 999px;
  border: 1px solid var(--line);
  font-size: 20px;
  font-weight: 600;
  letter-spacing: -0.01em;
}}
.cdot {{
  width: 8px;
  height: 8px;
  border-radius: 50%;
  display: inline-block;
}}

.stage {{
  position: relative;
  flex: 1;
  width: 100%;
  display: flex;
  justify-content: center;
  align-items: flex-start;
  z-index: 2;
}}

.phone-glow {{
  position: absolute;
  top: 40px;
  width: 780px;
  height: 980px;
  border-radius: 50%;
  background: radial-gradient(circle, {accent_glow} 0%, transparent 66%);
  filter: blur(42px);
  z-index: 0;
  opacity: 0.72;
}}

.phone {{
  position: relative;
  z-index: 2;
  width: 744px;
  height: 1480px;
  border-radius: 66px;
  padding: 16px;
  background: linear-gradient(155deg, #434E5E 0%, #1F2631 38%, #141921 100%);
  box-shadow:
    0 36px 96px rgba(0, 0, 0, 0.78),
    0 0 0 1px rgba(255, 255, 255, 0.08) inset;
}}

.phone-bezel {{
  position: relative;
  width: 100%;
  height: 100%;
  border-radius: 52px;
  background: #080A0E;
  overflow: hidden;
  border: 1px solid rgba(255, 255, 255, 0.06);
}}

.punch-hole {{
  position: absolute;
  top: 18px;
  left: 50%;
  transform: translateX(-50%);
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: #05070A;
  border: 2px solid #1C232E;
  z-index: 20;
}}

.screen-img {{
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: top center;
  display: block;
}}

/* Optional Wear OS floating watch */
.wear-dock {{
  position: absolute;
  right: 8px;
  bottom: 104px;
  z-index: 15;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10px;
}}
.wear-ring {{
  width: 244px;
  height: 244px;
  border-radius: 50%;
  padding: 11px;
  background: linear-gradient(145deg, #4B5768, #1B222C);
  box-shadow: 0 24px 60px rgba(0,0,0,0.82), 0 0 0 2px rgba(91,196,255,0.35);
}}
.wear-ring img {{
  width: 100%;
  height: 100%;
  border-radius: 50%;
  display: block;
  object-fit: cover;
}}
.wear-label {{
  padding: 7px 16px;
  border-radius: 999px;
  background: rgba(14, 17, 23, 0.92);
  border: 1px solid rgba(91, 196, 255, 0.45);
  color: #F2F5F9;
  font-size: 18px;
  font-weight: 700;
  text-align: center;
  line-height: 1.15;
  box-shadow: 0 8px 24px rgba(0,0,0,0.55);
}}

/* Slide 2 custom 3D Hook Title showcase inside phone bezel */
.hook-studio-screen {{
  width: 100%;
  height: 100%;
  background: #12161D;
  display: flex;
  flex-direction: column;
  padding: 48px 22px 24px;
  gap: 16px;
}}
.app-topbar {{
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 4px 6px;
}}
.app-title {{
  font-family: var(--disp);
  font-weight: 800;
  font-size: 26px;
  color: #F2F5F9;
}}
.pro-pill {{
  padding: 6px 14px;
  border-radius: 999px;
  background: rgba(245, 184, 46, 0.16);
  border: 1px solid rgba(245, 184, 46, 0.45);
  color: #F5B82E;
  font-size: 15px;
  font-weight: 700;
  letter-spacing: 0.04em;
}}
.video-stage {{
  position: relative;
  width: 100%;
  height: 675px;
  border-radius: 26px;
  overflow: hidden;
  background: linear-gradient(160deg, #1E2736 0%, #262E3D 44%, #1A1F28 100%);
  border: 1px solid #2C3644;
  box-shadow: 0 16px 40px rgba(0,0,0,0.5);
}}
.video-stage svg {{
  width: 100%;
  height: 100%;
  display: block;
}}
.live-badge {{
  position: absolute;
  top: 16px;
  left: 16px;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  padding: 7px 14px;
  border-radius: 999px;
  background: rgba(14, 17, 23, 0.78);
  border: 1px solid rgba(91, 196, 255, 0.4);
  font-size: 15px;
  font-weight: 700;
  color: #F2F5F9;
}}
.dock-card {{
  background: #19202B;
  border: 1px solid #2C3644;
  border-radius: 24px;
  padding: 20px 22px;
  display: flex;
  flex-direction: column;
  gap: 16px;
}}
.dock-head {{
  display: flex;
  justify-content: space-between;
  align-items: center;
}}
.dock-title {{
  font-weight: 700;
  font-size: 20px;
  color: #F2F5F9;
}}
.dock-reset {{
  font-size: 16px;
  font-weight: 600;
  color: #5BC4FF;
}}
.slider-row {{
  display: flex;
  flex-direction: column;
  gap: 8px;
}}
.slider-meta {{
  display: flex;
  justify-content: space-between;
  font-size: 17px;
  font-weight: 600;
  color: #B7C3D4;
}}
.slider-meta strong {{ color: #F2F5F9; font-weight: 700; }}
.slider-track {{
  position: relative;
  height: 10px;
  border-radius: 999px;
  background: #2B3545;
}}
.slider-fill {{
  height: 100%;
  border-radius: 999px;
  background: linear-gradient(90deg, #5BC4FF, #3DD68C);
}}
.slider-thumb {{
  position: absolute;
  top: 50%;
  transform: translate(-50%, -50%);
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: #F2F5F9;
  border: 3px solid #5BC4FF;
  box-shadow: 0 3px 10px rgba(0,0,0,0.45);
}}
.pill-row {{
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}}
.mini-pill {{
  padding: 9px 14px;
  border-radius: 12px;
  background: #232C3A;
  border: 1px solid #344154;
  color: #DCE4F0;
  font-size: 15px;
  font-weight: 600;
}}
.mini-pill.on {{
  background: rgba(91, 196, 255, 0.18);
  border-color: rgba(91, 196, 255, 0.55);
  color: #5BC4FF;
}}

/* Slide 8 Export Captions sheet overlay over real Assembly Studio screenshot */
.sheet-overlay-wrap {{
  position: relative;
  width: 100%;
  height: 100%;
}}
.sheet-bg-img {{
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: top center;
  filter: brightness(0.42) saturate(0.85);
}}
.m3-sheet {{
  position: absolute;
  left: 0;
  right: 0;
  bottom: 0;
  top: 235px;
  background: #171D26;
  border-top-left-radius: 36px;
  border-top-right-radius: 36px;
  border-top: 1px solid #303B4C;
  padding: 20px 26px 32px;
  display: flex;
  flex-direction: column;
  gap: 16px;
  box-shadow: 0 -22px 60px rgba(0,0,0,0.72);
}}
.sheet-handle {{
  width: 56px;
  height: 6px;
  border-radius: 999px;
  background: #445166;
  margin: 0 auto 6px;
}}
.sheet-h2 {{
  font-family: var(--disp);
  font-weight: 800;
  font-size: 30px;
  color: #F2F5F9;
}}
.sheet-desc {{
  font-size: 18px;
  line-height: 1.38;
  color: #9AA6B6;
  margin-top: -6px;
}}
.exp-card {{
  background: #202835;
  border: 1px solid #313D4F;
  border-radius: 20px;
  padding: 18px 20px;
  display: flex;
  align-items: center;
  gap: 16px;
}}
.exp-card.featured {{
  border-color: rgba(46, 196, 214, 0.65);
  background: linear-gradient(135deg, rgba(46, 196, 214, 0.16), rgba(32, 40, 53, 0.96));
}}
.exp-icon {{
  width: 52px;
  height: 52px;
  border-radius: 15px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-family: var(--disp);
  font-weight: 800;
  font-size: 17px;
  flex-shrink: 0;
}}
.exp-text h3 {{
  font-size: 21px;
  font-weight: 700;
  color: #F2F5F9;
  margin-bottom: 4px;
}}
.exp-text p {{
  font-size: 16px;
  line-height: 1.32;
  color: #9AA6B6;
}}
.compat-row {{
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 4px;
}}
.compat-tag {{
  padding: 6px 12px;
  border-radius: 999px;
  background: #141922;
  border: 1px solid #2D3849;
  color: #CBD6E6;
  font-size: 15px;
  font-weight: 600;
}}
</style>
</head>
<body>
  <div class="canvas">
    <div class="reticle r-tl"></div>
    <div class="reticle r-tr"></div>
    <div class="reticle r-bl"></div>
    <div class="reticle r-br"></div>

    <div class="header">
      <div class="eyebrow"><span class="eyebrow-dot"></span>{html.escape(eyebrow)}</div>
      <h1>{headline_html}</h1>
      <p class="sub">{html.escape(subtitle)}</p>
      <div class="chips">{chips_html}</div>
    </div>

    <div class="stage">
      <div class="phone-glow"></div>
      <div class="phone">
        <div class="phone-bezel">
          <div class="punch-hole"></div>
          {phone_inner}
        </div>
      </div>
      {wear_html}
    </div>
  </div>
</body>
</html>
"""


def build_hook_title_phone_inner() -> str:
    """
    Studio-accurate dark Material 3 Assembly preview illustrating VideoCrew's
    3D receding-perspective surface-anchored hook title with person cutout,
    surface-tinted cast shadow, ground bounce light, and live sliders dock.
    """
    return """
    <div class="hook-studio-screen">
      <div class="app-topbar">
        <span class="app-title">Assembly Studio</span>
        <span class="pro-pill">3D HOOK · PRO</span>
      </div>

      <div class="video-stage">
        <svg viewBox="0 0 668 675" xmlns="http://www.w3.org/2000/svg">
          <defs>
            <linearGradient id="wallBg" x1="0" y1="0" x2="1" y2="1">
              <stop offset="0%" stop-color="#283142"/>
              <stop offset="55%" stop-color="#1E2532"/>
              <stop offset="100%" stop-color="#151B24"/>
            </linearGradient>
            <linearGradient id="deskTop" x1="0" y1="0" x2="1" y2="0.4">
              <stop offset="0%" stop-color="#5B4433"/>
              <stop offset="55%" stop-color="#483629"/>
              <stop offset="100%" stop-color="#31241B"/>
            </linearGradient>
            <linearGradient id="keyLight" x1="0" y1="0" x2="0.7" y2="1">
              <stop offset="0%" stop-color="#FFE6C2" stop-opacity="0.22"/>
              <stop offset="100%" stop-color="#5BC4FF" stop-opacity="0.0"/>
            </linearGradient>
            <linearGradient id="textFace" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stop-color="#FFFDF8"/>
              <stop offset="72%" stop-color="#ECE6DA"/>
              <stop offset="100%" stop-color="#D7C3AA"/>
            </linearGradient>
            <linearGradient id="textExtrude" x1="0" y1="0" x2="1" y2="1">
              <stop offset="0%" stop-color="#8B9BB0"/>
              <stop offset="100%" stop-color="#4A5568"/>
            </linearGradient>
            <linearGradient id="hoodie" x1="0" y1="0" x2="0" y2="1">
              <stop offset="0%" stop-color="#2B3546"/>
              <stop offset="100%" stop-color="#161C26"/>
            </linearGradient>
            <linearGradient id="skin" x1="0.2" y1="0" x2="0.8" y2="1">
              <stop offset="0%" stop-color="#E7B795"/>
              <stop offset="100%" stop-color="#C8906D"/>
            </linearGradient>
            <filter id="softBlur" x="-20%" y="-20%" width="140%" height="140%">
              <feGaussianBlur stdDeviation="7"/>
            </filter>
            <filter id="groundAO" x="-20%" y="-20%" width="140%" height="140%">
              <feGaussianBlur stdDeviation="4"/>
            </filter>
          </defs>

          <!-- Studio room wall & warm key light -->
          <rect width="668" height="675" fill="url(#wallBg)"/>
          <polygon points="0,0 440,0 260,675 0,675" fill="url(#keyLight)"/>
          <!-- Subtle bookshelf / studio acoustic slats in background -->
          <g opacity="0.16" fill="#0B0F15">
            <rect x="34" y="54" width="14" height="310" rx="4"/>
            <rect x="60" y="54" width="14" height="310" rx="4"/>
            <rect x="86" y="54" width="14" height="310" rx="4"/>
            <rect x="112" y="54" width="14" height="310" rx="4"/>
            <rect x="138" y="54" width="14" height="310" rx="4"/>
          </g>
          <!-- Warm practical studio lamp glow -->
          <circle cx="575" cy="150" r="88" fill="#F5B82E" opacity="0.12" filter="url(#softBlur)"/>
          <rect x="560" y="135" width="30" height="54" rx="14" fill="#F8D286" opacity="0.55"/>

          <!-- Angled wooden desk receding away to the right -->
          <polygon points="0,425 668,358 668,675 0,675" fill="url(#deskTop)"/>
          <!-- Desk front bevel edge -->
          <line x1="0" y1="425" x2="668" y2="358" stroke="#7A5F49" stroke-width="3" opacity="0.75"/>
          <!-- Active surface anchor guide line (dashed sky blue) -->
          <line x1="28" y1="422" x2="640" y2="361" stroke="#5BC4FF" stroke-width="2.5" stroke-dasharray="9 7" opacity="0.78"/>
          <circle cx="96" cy="415" r="7" fill="#5BC4FF"/>
          <circle cx="572" cy="368" r="7" fill="#5BC4FF"/>

          <!-- Realistic surface-tinted cast shadow on angled desk (projected along receding plane) -->
          <g opacity="0.52" filter="url(#softBlur)" transform="translate(18, 12)">
            <g transform="matrix(1.0 -0.10 0.42 0.34 -90 302)">
              <text x="64" y="346" font-family="Manrope, Liberation Sans, sans-serif" font-weight="800" font-size="118" fill="#1B120C" letter-spacing="-2">FILMED</text>
              <text x="366" y="334" font-family="Manrope, Liberation Sans, sans-serif" font-weight="800" font-size="88" fill="#1B120C" letter-spacing="-1">IN 5M</text>
            </g>
          </g>

          <!-- Tight dark ambient-occlusion contact seam along desk -->
          <path d="M56 419 L604 364" stroke="#18100A" stroke-width="11" stroke-linecap="round" opacity="0.62" filter="url(#groundAO)"/>

          <!-- 3D Receding Perspective Hook Title anchored on the desk surface (large near-left -> smaller far-right) -->
          <!-- Extrusion side walls -->
          <g transform="translate(8, 5)">
            <text x="48" y="395" transform="skewY(-5.7)" font-family="Manrope, Liberation Sans, sans-serif" font-weight="800" font-size="112" fill="url(#textExtrude)" letter-spacing="-3">FILMED</text>
            <text x="410" y="397" transform="skewY(-5.7) scale(0.76, 0.78) translate(128, 108)" font-family="Manrope, Liberation Sans, sans-serif" font-weight="800" font-size="112" fill="url(#textExtrude)" letter-spacing="-2">IN 5M</text>
          </g>
          <!-- Main lit faces with subtle warm wood bounce near bottom -->
          <text x="48" y="395" transform="skewY(-5.7)" font-family="Manrope, Liberation Sans, sans-serif" font-weight="800" font-size="112" fill="url(#textFace)" letter-spacing="-3">FILMED</text>
          <text x="410" y="397" transform="skewY(-5.7) scale(0.76, 0.78) translate(128, 108)" font-family="Manrope, Liberation Sans, sans-serif" font-weight="800" font-size="112" fill="url(#textFace)" letter-spacing="-2">IN 5M</text>

          <!-- Secondary Word-Stack kicker above -->
          <text x="58" y="294" transform="skewY(-5.7)" font-family="Manrope, Liberation Sans, sans-serif" font-weight="800" font-size="36" fill="#F5B82E" letter-spacing="4">SHOT BY SHOT · ZERO TIMELINE</text>

          <!-- Subject soft shadow cast onto letters behind presenter -->
          <ellipse cx="348" cy="365" rx="68" ry="120" fill="#0B0E14" opacity="0.28" filter="url(#softBlur)"/>

          <!-- Presenter 30fps foreground cutout standing IN FRONT of the 3D title -->
          <g>
            <!-- Shoulders / studio jacket -->
            <path d="M188 675 C195 540, 232 456, 336 456 C440 456, 480 540, 488 675 Z" fill="url(#hoodie)"/>
            <!-- Collar / t-shirt -->
            <path d="M294 458 Q336 510 378 458 L368 446 L304 446 Z" fill="#10151D"/>
            <!-- Subtle wireless lav mic clipped to collar -->
            <rect x="358" y="486" width="20" height="28" rx="5" fill="#11161F" stroke="#5BC4FF" stroke-width="1.5"/>
            <circle cx="368" cy="495" r="2.5" fill="#3DD68C"/>
            <!-- Neck -->
            <rect x="313" y="392" width="46" height="68" rx="20" fill="url(#skin)"/>
            <!-- Head -->
            <ellipse cx="336" cy="322" rx="68" ry="86" fill="url(#skin)"/>
            <!-- Hair -->
            <path d="M268 310 C266 244, 304 222, 344 224 C386 226, 408 258, 404 314 C394 278, 370 264, 336 264 C300 264, 280 282, 268 310 Z" fill="#232934"/>
            <!-- Subtle rim highlight on presenter silhouette from room key light -->
            <path d="M196 675 C204 548, 240 462, 336 462" fill="none" stroke="#FFE6C2" stroke-width="3" opacity="0.35"/>
          </g>

          <!-- Foreground pill callout inside preview -->
          <rect x="16" y="608" width="286" height="44" rx="22" fill="#0E1117" fill-opacity="0.82" stroke="#3DD68C" stroke-opacity="0.55"/>
          <circle cx="40" cy="630" r="6" fill="#3DD68C"/>
          <text x="58" y="636" font-family="Inter, Liberation Sans, sans-serif" font-weight="700" font-size="16" fill="#F2F5F9">30 fps Cutout · Behind Subject</text>
        </svg>

        <div class="live-badge"><span style="width:9px;height:9px;border-radius:50%;background:#5BC4FF;display:inline-block;"></span>Depth Perspective + Cast Shadow</div>
      </div>

      <!-- Exact in-app on-demand dock pinned under preview -->
      <div class="dock-card">
        <div class="dock-head">
          <span class="dock-title">Surface Line &amp; Perspective</span>
          <span class="dock-reset">Reset</span>
        </div>

        <div class="slider-row">
          <div class="slider-meta"><span>Surface angle</span><strong>-6°</strong></div>
          <div class="slider-track">
            <div class="slider-fill" style="width:42%;"></div>
            <div class="slider-thumb" style="left:42%;"></div>
          </div>
        </div>

        <div class="slider-row">
          <div class="slider-meta"><span>Depth perspective</span><strong>+32° receding</strong></div>
          <div class="slider-track">
            <div class="slider-fill" style="width:74%;"></div>
            <div class="slider-thumb" style="left:74%;"></div>
          </div>
        </div>

        <div class="pill-row">
          <span class="mini-pill on">Surface Shadow</span>
          <span class="mini-pill on">Room Light</span>
          <span class="mini-pill on">Wall Snap SFX</span>
          <span class="mini-pill">Walk-Out</span>
        </div>
      </div>
    </div>
    """


def build_export_captions_phone_inner(assembly_uri: str) -> str:
    """
    Real Assembly Studio screenshot dimmed behind the verbatim Material 3
    'Export Captions File' modal bottom sheet from AssembledVideoScreen.kt.
    """
    return f"""
    <div class="sheet-overlay-wrap">
      <img class="sheet-bg-img" src="{assembly_uri}" alt="" />
      <div class="m3-sheet">
        <div class="sheet-handle"></div>
        <div class="sheet-h2">Export Captions File</div>
        <div class="sheet-desc">Clean video + script-accurate subtitles ready for any desktop or mobile editor.</div>

        <div class="exp-card featured">
          <div class="exp-icon" style="background:rgba(46,196,214,0.22);color:#2EC4D6;border:1px solid rgba(46,196,214,0.5);">.SRT</div>
          <div class="exp-text">
            <h3>Save .SRT to Downloads</h3>
            <p>Best for CapCut, Premiere Pro, DaVinci Resolve, YouTube &amp; LinkedIn</p>
          </div>
        </div>

        <div class="exp-card">
          <div class="exp-icon" style="background:rgba(91,196,255,0.18);color:#5BC4FF;border:1px solid rgba(91,196,255,0.45);">.VTT</div>
          <div class="exp-text">
            <h3>Save .VTT to Downloads</h3>
            <p>WebVTT format for YouTube, Vimeo &amp; browser-based editors</p>
          </div>
        </div>

        <div class="exp-card">
          <div class="exp-icon" style="background:rgba(61,214,140,0.18);color:#3DD68C;border:1px solid rgba(61,214,140,0.45);">MP4+</div>
          <div class="exp-text">
            <h3>Share Video + .SRT together</h3>
            <p>Sends both files side-by-side via Quick Share, LocalSend or Drive</p>
          </div>
        </div>

        <div class="exp-card">
          <div class="exp-icon" style="background:rgba(211,155,240,0.18);color:#D39BF0;border:1px solid rgba(211,155,240,0.45);">TXT</div>
          <div class="exp-text">
            <h3>Copy plain transcript</h3>
            <p>Paste straight into YouTube descriptions, LinkedIn posts &amp; show notes</p>
          </div>
        </div>

        <div class="compat-row">
          <span class="compat-tag">CapCut</span>
          <span class="compat-tag">Premiere Pro</span>
          <span class="compat-tag">DaVinci Resolve</span>
          <span class="compat-tag">YouTube</span>
          <span class="compat-tag">LinkedIn</span>
        </div>
      </div>
    </div>
    """


def build_feature_graphic_html(icon_uri: str, phone_uri: str, wear_uri: str) -> str:
    return f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8" />
<style>
{SHARED_CSS}
.fg {{
  position: relative;
  width: 1024px;
  height: 500px;
  background:
    radial-gradient(620px 440px at 78% 44%, rgba(91, 196, 255, 0.22), transparent 66%),
    radial-gradient(460px 360px at 14% 92%, rgba(245, 184, 46, 0.14), transparent 65%),
    linear-gradient(135deg, #0E1117 0%, #121822 55%, #0A0D12 100%);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 54px;
  overflow: hidden;
}}

.reticle {{
  position: absolute;
  width: 20px;
  height: 20px;
  border-color: rgba(242, 245, 249, 0.12);
  border-style: solid;
}}
.r-tl {{ top: 20px; left: 20px; border-width: 2px 0 0 2px; }}
.r-tr {{ top: 20px; right: 20px; border-width: 2px 2px 0 0; }}
.r-bl {{ bottom: 20px; left: 20px; border-width: 0 0 2px 2px; }}
.r-br {{ bottom: 20px; right: 20px; border-width: 0 2px 2px 0; }}

.left {{
  width: 545px;
  z-index: 3;
  display: flex;
  flex-direction: column;
  gap: 18px;
}}

.brand-row {{
  display: flex;
  align-items: center;
  gap: 16px;
}}
.app-icon {{
  width: 68px;
  height: 68px;
  border-radius: 17px;
  box-shadow: 0 12px 28px rgba(0, 0, 0, 0.55), 0 0 0 1px rgba(255,255,255,0.12);
}}
.brand-name {{
  font-family: var(--disp);
  font-weight: 800;
  font-size: 32px;
  letter-spacing: -0.02em;
  color: var(--ink);
}}
.brand-sub {{
  font-size: 13px;
  font-weight: 700;
  letter-spacing: 0.12em;
  text-transform: uppercase;
  color: var(--sky);
  margin-top: 2px;
}}

h1 {{
  font-family: var(--disp);
  font-weight: 800;
  font-size: 46px;
  line-height: 1.07;
  letter-spacing: -0.03em;
  color: var(--ink);
}}
h1 .hl {{ color: var(--sky); }}

.desc {{
  font-size: 18px;
  line-height: 1.4;
  color: var(--muted);
  max-width: 490px;
}}

.pills {{
  display: flex;
  flex-wrap: wrap;
  gap: 9px;
  margin-top: 4px;
}}
.pill {{
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 7px 13px;
  border-radius: 999px;
  background: rgba(23, 28, 36, 0.9);
  border: 1px solid #2E3949;
  font-size: 14px;
  font-weight: 600;
  color: #E6ECF5;
}}
.pdot {{
  width: 7px;
  height: 7px;
  border-radius: 50%;
}}

.right {{
  position: relative;
  width: 390px;
  height: 500px;
  z-index: 2;
}}

.fg-phone {{
  position: absolute;
  top: 26px;
  right: 68px;
  width: 244px;
  height: 495px;
  border-radius: 34px;
  padding: 8px;
  background: linear-gradient(155deg, #4B5768, #19202A);
  transform: rotate(-5deg);
  box-shadow: 0 26px 64px rgba(0, 0, 0, 0.78), 0 0 0 1px rgba(255,255,255,0.08) inset;
}}
.fg-phone-inner {{
  width: 100%;
  height: 100%;
  border-radius: 27px;
  overflow: hidden;
  background: #080A0E;
}}
.fg-phone-inner img {{
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: top center;
}}

.fg-wear {{
  position: absolute;
  right: -6px;
  bottom: 42px;
  width: 162px;
  height: 162px;
  border-radius: 50%;
  padding: 8px;
  background: linear-gradient(145deg, #525E70, #1A212B);
  box-shadow: 0 20px 48px rgba(0,0,0,0.82), 0 0 0 2px rgba(91,196,255,0.4);
}}
.fg-wear img {{
  width: 100%;
  height: 100%;
  border-radius: 50%;
  object-fit: cover;
}}
</style>
</head>
<body>
  <div class="fg">
    <div class="reticle r-tl"></div>
    <div class="reticle r-tr"></div>
    <div class="reticle r-bl"></div>
    <div class="reticle r-br"></div>

    <div class="left">
      <div class="brand-row">
        <img class="app-icon" src="{icon_uri}" alt="VideoCrew icon" />
        <div>
          <div class="brand-name">VideoCrew</div>
          <div class="brand-sub">Native Android + Wear OS</div>
        </div>
      </div>

      <h1>Film shot by shot.<br/><span class="hl">Finish on-device.</span></h1>
      <p class="desc">Shot-by-shot teleprompter, 3D room-anchored hooks, and private on-device assembly — with clean .SRT handoff for any editor.</p>

      <div class="pills">
        <span class="pill"><i class="pdot" style="background:#F5B82E;"></i>Teleprompter &amp; Cues</span>
        <span class="pill"><i class="pdot" style="background:#5BC4FF;"></i>3D Room Hooks</span>
        <span class="pill"><i class="pdot" style="background:#3DD68C;"></i>100% On-Device</span>
        <span class="pill"><i class="pdot" style="background:#2EC4D6;"></i>.SRT / .VTT Export</span>
      </div>
    </div>

    <div class="right">
      <div class="fg-phone">
        <div class="fg-phone-inner">
          <img src="{phone_uri}" alt="VideoCrew teleprompter" />
        </div>
      </div>
      <div class="fg-wear">
        <img src="{wear_uri}" alt="Wear OS viewfinder" />
      </div>
    </div>
  </div>
</body>
</html>
"""


def render_html_to_rgb_png(html_content: str, width: int, height: int, out_png: Path) -> None:
    with tempfile.TemporaryDirectory() as tmpdir:
        tmp = Path(tmpdir)
        html_file = tmp / "render.html"
        raw_png = tmp / "raw.png"
        html_file.write_text(html_content, encoding="utf-8")

        cmd = [
            CHROME_BIN,
            "--headless=new",
            "--disable-gpu",
            "--no-sandbox",
            "--hide-scrollbars",
            "--force-device-scale-factor=1",
            "--virtual-time-budget=3500",
            f"--window-size={width},{height}",
            f"--screenshot={raw_png}",
            html_file.as_uri(),
        ]
        res = subprocess.run(cmd, capture_output=True, text=True, check=False)
        if not raw_png.exists():
            raise RuntimeError(f"Chrome failed to render {out_png.name}: {res.stderr}")

        im = Image.open(raw_png).convert("RGB")
        if im.size != (width, height):
            im = im.crop((0, 0, width, height))
        out_png.parent.mkdir(parents=True, exist_ok=True)
        im.save(out_png, format="PNG", optimize=True)


def main() -> None:
    PHONE_OUT_DIR.mkdir(parents=True, exist_ok=True)
    PREVIEWS_DIR.mkdir(parents=True, exist_ok=True)

    # Remove superseded old slide filenames that don't match the new 8-slide order
    expected_names = {
        "01_film_shot_by_shot_1080x1920.png",
        "02_3d_hook_titles_1080x1920.png",
        "03_hands_free_auto_zoom_1080x1920.png",
        "04_ai_directed_scripts_1080x1920.png",
        "05_break_scripts_into_shots_1080x1920.png",
        "06_pick_your_best_take_1080x1920.png",
        "07_one_tap_finished_video_1080x1920.png",
        "08_export_srt_vtt_wear_1080x1920.png",
    }
    for old in PHONE_OUT_DIR.glob("*.png"):
        if old.name not in expected_names:
            old.unlink()

    assembly_uri = img_data_uri(RAW_DIR / "16_phone_assembly_studio.png")
    wear_uri = img_data_uri(WEAR_VIEWFINDER_PATH)

    slides = [
        {
            "filename": "01_film_shot_by_shot_1080x1920.png",
            "eyebrow": "Shot-by-Shot Teleprompter",
            "headline": 'Film <span class="hl">shot by shot</span>,<br/>not in one long take',
            "subtitle": "Read natural lines right beside your lens with live direction banners and an external mic VU bar.",
            "accent": "#F5B82E",
            "glow": "rgba(245, 184, 46, 0.22)",
            "screenshot": RAW_DIR / "02_phone_teleprompter_direction_banners.png",
            "chips": [
                ("START / CUE / END banners", "#F5B82E"),
                ("DJI & RØDE VU meter", "#3DD68C"),
                ("Silence auto-stop", "#5BC4FF"),
            ],
        },
        {
            "filename": "02_3d_hook_titles_1080x1920.png",
            "eyebrow": "3D Opening Titles",
            "headline": '3D titles that<br/><span class="hl">stand behind you</span>',
            "subtitle": "Start with big 3D words set into the scene, lit to match, with you out in front.",
            "accent": "#5BC4FF",
            "glow": "rgba(91, 196, 255, 0.24)",
            # A real frame from a video made in the app, cropped to fill the phone.
            "screenshot": ROOT / "store-assets" / "source" / "hook_title_photo.jpg",
            "chips": [
                ("Matched lighting", "#5BC4FF"),
                ("Captions built in", "#F5B82E"),
                ("Pro, free to preview", "#3DD68C"),
            ],
        },
        {
            "filename": "03_hands_free_auto_zoom_1080x1920.png",
            "eyebrow": "Hands-Free Camera Direction",
            "headline": 'Automatic <span class="hl">punch-ins</span><br/>right on your cue',
            "subtitle": "Smooth hands-free zoom shifts and mid-shot framing notes keep talking-head shots dynamic.",
            "accent": "#3DD68C",
            "glow": "rgba(61, 214, 140, 0.22)",
            "screenshot": RAW_DIR / "03_phone_teleprompter_vpml_autozoom.png",
            "chips": [
                ("Smooth auto-zoom", "#3DD68C"),
                ("Mid-shot cue cards", "#D39BF0"),
                ("No tripod touches", "#5BC4FF"),
            ],
        },
        {
            "filename": "04_ai_directed_scripts_1080x1920.png",
            "eyebrow": "AI Script Studio",
            "headline": 'Turn rough notes into<br/><span class="hl">directed shots</span>',
            "subtitle": "Generate timed multi-shot scripts, custom brand voices, and 3 opening hooks — 5 scripts free.",
            "accent": "#D39BF0",
            "glow": "rgba(211, 155, 240, 0.22)",
            "screenshot": RAW_DIR / "11_phone_ai_script_studio_visual_result.png",
            "chips": [
                ("5 free AI scripts", "#D39BF0"),
                ("Custom brand voices", "#5BC4FF"),
                ("3 opening hooks", "#F5B82E"),
            ],
        },
        {
            "filename": "05_break_scripts_into_shots_1080x1920.png",
            "eyebrow": "Structured Shot Lists",
            "headline": 'Break any script into<br/><span class="hl">bite-sized shots</span>',
            "subtitle": "Rehearse pacing, check shot durations, and record one clean beat at a time without retaking the whole video.",
            "accent": "#5BC4FF",
            "glow": "rgba(91, 196, 255, 0.22)",
            "screenshot": RAW_DIR / "13_phone_multi_shot_breakdown.png",
            "chips": [
                ("Shot-by-shot progress", "#5BC4FF"),
                ("Rehearse mode", "#F5B82E"),
                ("Import script files", "#3DD68C"),
            ],
        },
        {
            "filename": "06_pick_your_best_take_1080x1920.png",
            "eyebrow": "Instant Take Review",
            "headline": 'Star your <span class="hl">best take</span><br/>on every shot',
            "subtitle": "Compare takes side-by-side, lock the keeper with one tap, and jump straight to the next shot.",
            "accent": "#F5B82E",
            "glow": "rgba(245, 184, 46, 0.20)",
            "screenshot": RAW_DIR / "15_phone_takes_review.png",
            "chips": [
                ("1-tap star keeper", "#F5B82E"),
                ("Zero folder digging", "#5BC4FF"),
                ("Instant reshoot", "#FF3B5C"),
            ],
        },
        {
            "filename": "07_one_tap_finished_video_1080x1920.png",
            "eyebrow": "100% On-Device Assembly",
            "headline": 'Finished video.<br/><span class="hl">Zero timeline.</span>',
            "subtitle": "Auto-crop dead air, match shot colours, level audio to -16 dBFS, and export privately on-device.",
            "accent": "#3DD68C",
            "glow": "rgba(61, 214, 140, 0.22)",
            "screenshot": RAW_DIR / "16_phone_assembly_studio.png",
            "chips": [
                ("Silence auto-crop", "#3DD68C"),
                ("GPU colour match", "#5BC4FF"),
                ("No watermark free export", "#F5B82E"),
            ],
        },
        {
            "filename": "08_export_srt_vtt_wear_1080x1920.png",
            "eyebrow": "Editor Handoff + Wear OS",
            "headline": 'Export <span class="hl">.SRT &amp; .VTT</span><br/>for any editor',
            "subtitle": "Hand off clean video + script-accurate subtitles to CapCut, Premiere, or YouTube — and roll from your wrist.",
            "accent": "#2EC4D6",
            "glow": "rgba(46, 196, 214, 0.24)",
            "custom_inner": build_export_captions_phone_inner(assembly_uri),
            "wear_uri": wear_uri,
            "chips": [
                ("CapCut · Premiere · DaVinci", "#2EC4D6"),
                ("Video + .SRT bundle", "#3DD68C"),
                ("Wear OS rear viewfinder", "#FF3B5C"),
            ],
        },
    ]

    for idx, slide in enumerate(slides, start=1):
        out_png = PHONE_OUT_DIR / slide["filename"]
        shot_uri = img_data_uri(slide["screenshot"]) if "screenshot" in slide else ""
        page_html = build_standard_slide_html(
            eyebrow=slide["eyebrow"],
            headline_html=slide["headline"],
            subtitle=slide["subtitle"],
            accent=slide["accent"],
            accent_glow=slide["glow"],
            screenshot_uri=shot_uri,
            chips=slide["chips"],
            wear_uri=slide.get("wear_uri"),
            custom_phone_inner_html=slide.get("custom_inner"),
        )
        render_html_to_rgb_png(page_html, 1080, 1920, out_png)
        # Also refresh preview JPEG for quick browsing
        preview_jpg = PREVIEWS_DIR / f"phone_slide_{idx}.jpg"
        Image.open(out_png).save(preview_jpg, format="JPEG", quality=88, optimize=True)
        print(f"Rendered {out_png.relative_to(ROOT)} ({out_png.stat().st_size // 1024} KB)")

    # Feature graphic 1024x500
    fg_out = GP_DIR / "feature-graphic-1024x500.png"
    fg_html = build_feature_graphic_html(
        icon_uri=img_data_uri(APP_ICON_PATH),
        phone_uri=img_data_uri(RAW_DIR / "02_phone_teleprompter_direction_banners.png"),
        wear_uri=wear_uri,
    )
    render_html_to_rgb_png(fg_html, 1024, 500, fg_out)
    Image.open(fg_out).save(
        PREVIEWS_DIR / "feature_graphic_preview.jpg", format="JPEG", quality=90, optimize=True
    )
    print(f"Rendered {fg_out.relative_to(ROOT)} ({fg_out.stat().st_size // 1024} KB)")


if __name__ == "__main__":
    main()
