# DJI Gimbal Control & Video Motion Markup Plan

Status: **Saved for later implementation**

---

## 1. Hardware & Protocol Reality Check

DJI does **not** provide an official Android SDK for modern handheld gimbals:
- **DJI Mobile SDK V5** supports Enterprise drones only (no Osmo Mobile 4/5/6/7/8/SE support).
- **DJI RS SDK** supports wired CAN bus only (no official BLE SDK for RS 3/4).

Each capability maps to the most reliable Android transport:

| Capability | Android Implementation | Works Without Gimbal? |
| :--- | :--- | :--- |
| **Pan, Tilt, Recenter, Mode** | Direct **BLE GATT** to DJI's `0xFFF0` service (`0xFFF5` TX `WRITE_TYPE_NO_RESPONSE`, `0xFFF4` RX notify) using DJI's binary **DUML** (`0x55` framing, CRC8/CRC16, `CmdSet 0x04`) | Dry-run HUD simulation |
| **Smooth Zoom** | **CameraX `CameraControl.setZoomRatio()`** with 60 fps eased interpolation; optionally map physical gimbal side-wheel events (`0xFFF4` / BLE HID) to zoom | **Yes (100% native)** |
| **Follow Subject / Face** | **CameraX `ImageAnalysis` + on-device ML Kit Face Detection** driving a 2-axis **PID controller** streaming `0x04 / 0x0C` angular velocity frames over BLE at ~20–25 Hz | Shows live tracking reticle on screen |

### Key DJI BLE / DUML Reference Notes
- **GATT Service:** `0xFFF0` (`0000fff0-0000-1000-8000-00805f9b34fb`)
  - **`0xFFF4` (RX):** Inbound DUML telemetry/acks/handle events (subscribe via CCCD `00002902-...`).
  - **`0xFFF5` (TX):** Outbound DUML commands — **must** use `BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE`.
  - **`0xFFF3`:** Do **not** write DUML commands here (writes return success but firmware silently drops them).
- **Android BLE Checklist:** Request `BLUETOOTH_SCAN` + `BLUETOOTH_CONNECT`, call `gatt.requestMtu(517)` before `discoverServices()`, and serialize all GATT descriptor/characteristic operations in a sequential queue.
- **DUML Frame Layout:**
  ```text
  [0x55] [LenLo] [(Ver << 2) | LenHi] [CRC8] [Sender] [Receiver] [SeqHi] [SeqLo] [Flags] [CmdSet] [CmdId] [Payload...] [CRC16_Lo] [CRC16_Hi]
  ```
  - **CRC8:** Polynomial `0x31`, init `0xEE`, reflected (over first 3 bytes).
  - **Target (`Sender`, `Receiver`):** App = `0x02`, Gimbal MCU = `0x04` (`02 04`).
  - **CRC16:** Polynomial `0x1021`, init `0x496C`, reflected (over full frame excluding trailing 2 bytes).
- **Gimbal `CmdSet = 0x04` Commands:**
  - `0x01`: Raw virtual joystick / PWM (3× `uint16 LE`, `363..1685`, center `1024`)
  - `0x05`: Position telemetry push (~20 Hz pitch/roll/yaw + mode)
  - `0x0A` / `0x14`: Absolute / timed angle control (`degrees × 10`, `-1800..1800`)
  - `0x0C`: Angular velocity control (`degrees × 10`, `-1800..1800`, flags bit `0` = enable)
  - `0x4C`: Mode switch (Follow / Tilt Lock / FPV) & Recenter (`FE 08`) / 180° flip (`FE 09`)
- **Model Notes:** Verify exact pairing/auth packets for your specific DJI model (Osmo Mobile 4/5/6/7/7P/8/SE vs. Ronin RS 3/RS 4, where RS uses Bluetooth password auth, default `12345678`). Use Android **Bluetooth HCI Snoop Log** + Wireshark (`dji-dumlv1-proto.lua`) if a specific model needs packet tuning.

---

## 2. Video Motion Markup Specification

Extends `ScriptMarkupParser` cleanly alongside `[START:]`, `[CUE:]`, and `[END:]`. All motion tags are stripped from `spokenScript` so they are never read aloud, and inline tags trigger automatically as the teleprompter scrolls past that line.

### Example Script (`.txt` / `.md` / `.zip`)
```text
---
title: Scene 1 - Studio Intro
gimbal_start: center, follow=face
cam_start: zoom=1.0x
---
[START: Look left off-camera, then turn and smile into the lens]

Hey everyone, welcome back to the studio! Today we're testing hands-free automated filming.

[CAM: zoom 1.4x over 3s ease=in-out]
[GIMBAL: pan right 20deg over 3s]

Notice how the shot smoothly pushes in while panning right as we hit the main point.

[GIMBAL: follow face on]
As I step over to the desk, the gimbal locks onto my face and tracks me automatically.

[GIMBAL: follow off]
[GIMBAL: center over 2s]
[CAM: zoom 1.0x over 2s]
[END: Look right and hold a relaxed smile for 2 seconds]
```

HTML comment variants (`<!-- GIMBAL: ... -->`, `<!-- CAM: ... -->`, `<!-- ZOOM: ... -->`) will also be supported for clean Markdown rendering.

### Supported Commands
- **Gimbal (`[GIMBAL: ...]`):**
  - `pan left|right <deg> [over <sec>]` (or signed `pan +20deg` / `pan -15deg`)
  - `tilt up|down <deg> [over <sec>]`
  - `move pan=<deg> tilt=<deg> [over <sec>]`
  - `center` / `recenter [over <sec>]`
  - `follow face [on|off]` / `follow subject [on|off]`
  - `mode follow|lock|fpv`
  - `stop`
- **Camera Zoom (`[CAM: ...]` or `[ZOOM: ...]`):**
  - `zoom <ratio>x [over <sec>] [ease=linear|in-out]` (clamped to `ZoomState.minZoomRatio..maxZoomRatio`)
  - `zoom reset` (returns smoothly to `1.0x`)

---

## 3. Planned Architecture & File Map

1. **Shared Motion Models & Parser (`:shared`)**
   - `shared/src/main/java/com/uppergrades/videoprodpro/shared/MotionCue.kt` (`GimbalAction`, `CameraAction`, `MotionCueMarker`)
   - `shared/src/main/java/com/uppergrades/videoprodpro/shared/MotionMarkupParser.kt` + unit tests
   - Optional active motion badge sync to Wear OS (`TRACKING`, `ZOOM 1.4x`, `PAN → 20°`).

2. **Script Parsing & Persistence (`:app`)**
   - `app/.../data/Models.kt`: Add `motionCues: List<MotionCueMarker> = emptyList()` to `Scene`.
   - `app/.../domain/ScriptMarkupParser.kt`: Parse frontmatter `gimbal_start`/`cam_start` and inline `[GIMBAL:]`/`[CAM:]`/`[ZOOM:]` tags mapped to `0f..1f` scroll fractions.

3. **CameraX Smooth Zoom & Face Analysis (`:app`)**
   - `app/.../camera/TeleprompterCameraController.kt`:
     - Retain bound `Camera` reference for `cameraControl.setZoomRatio(...)` and `cameraInfo.zoomState`.
     - Add coroutine-based `animateZoomTo(targetRatio, durationMs, easing)` at ~60 fps.
     - Attach optional `ImageAnalysis` (`STRATEGY_KEEP_ONLY_LATEST`) feeding **ML Kit Face Detection** (`com.google.mlkit:face-detection`) when `follow face` is active.

4. **DJI BLE Gimbal Engine (`app/.../gimbal/`)**
   - `DumlPacketCodec.kt` + unit tests: Pure-Kotlin DUML frame builder/decoder (`CRC8`, `CRC16`, `CmdSet 0x04`).
   - `GimbalController.kt` + `DjiBleGimbalController.kt` + `SimulatedGimbalController.kt`: Sequential Android `BluetoothGatt` client, 25 Hz command loop, safe stop on recording end/cancel/disconnect, and dry-run simulator.
   - `FaceTrackingPidController.kt` + unit tests: 2-axis PID controller with deadband, velocity clamping, and smooth deceleration on target loss.
   - `MotionCueExecutor.kt`: Orchestrates gimbal moves, follow-face mode, and CameraX zoom ramps in sync with `TeleprompterViewModel.onScrollProgressChanged(...)`.

5. **UI & Permissions (`:app`)**
   - `app/src/main/AndroidManifest.xml`: Add `BLUETOOTH_SCAN`.
   - `app/.../ui/teleprompter/TeleprompterScreen.kt`:
     - Gimbal HUD pill & bottom sheet (BLE scan/connect, manual Pan/Tilt/Recenter test pad, Follow Face toggle, Dry-Run toggle, and raw BLE diagnostics).
     - Live motion status pill during filming + subtle face-tracking reticle overlay when `follow face` is active.

---

## 4. Phased Implementation Checklist

- [ ] **Phase 1 — Markup + CameraX Smooth Zoom + Dry-Run Executor:** Parse `[GIMBAL:]`/`[CAM:]` tags, animate CameraX zoom during filming, show live motion cues in HUD, add unit tests.
- [ ] **Phase 2 — DJI BLE DUML Driver + Gimbal Control Sheet:** Implement `DumlPacketCodec`, `DjiBleGimbalController`, BLE scanner/connector sheet, manual test controls, and live script execution.
- [ ] **Phase 3 — On-Device Face Tracking (`follow face`):** Wire CameraX `ImageAnalysis` + ML Kit Face Detection + `FaceTrackingPidController` for smooth autonomous subject tracking.

### Open Questions for Later
- Exact DJI gimbal model(s) to target (e.g., Osmo Mobile 6/7/7P/8/SE vs. Ronin RS 3/RS 4).
- Whether to also map the gimbal's physical side wheel / shutter trigger into the Teleprompter controls.
