# Gimbal pan shot plan

Status: planning. Started 27 December 2026. Part of version 2, gimbal stage B (see `V2_PLAN.md`).
Target gimbal: DJI Osmo Mobile 6.

## What the first version does

One move: a slow pan left or right during a take.

Before filming, the person:
1. Connects the gimbal.
2. Turns the camera to where the shot should start and taps **Set start**.
3. Turns it to where the shot should end and taps **Set end**.
4. Checks the direction (left or right) and sets how long the pan takes, in seconds.
5. Optionally taps **Try it** to watch the move without recording.

When they start recording, the gimbal first turns back to the start point, then pans smoothly to
the end point over the chosen time, and stops there. Stopping the take stops the gimbal.

Everything else (tilt, several points, following a face, moves written in the script) builds on
the same pieces later. See "Growing it later".

## The main problem: knowing where the gimbal is pointing

The Osmo Mobile 6 can be told to turn at a speed, but it isn't known to report its angle. So
"set start" and "set end" can't just read the gimbal.

**Use the phone's own motion sensor instead.** The phone is clamped in the gimbal, so when the
gimbal pans, the phone turns by the same amount. Android's game rotation vector sensor (gyroscope
plus accelerometer, no compass) gives the phone's heading many times a second and drifts very
little over a minute or two.

- **Set start / Set end** store the phone's heading at that moment.
- While moving, the app keeps counting how far the phone has turned, including past 180°. So
  direction and total angle come from how the person actually moved, not from guessing the
  shorter way round.
- During the pan, the app compares the phone's heading with where it should be at that moment and
  adjusts the gimbal's speed. That closed loop keeps the pan even and lands it on the end point.
- **Fallback if a phone has no gyroscope:** time-based. Measure how many degrees a second the
  gimbal turns at a set speed, once, and pan for the matching time. Less accurate, and the app
  says so.

The compass isn't used, because metal tripods and nearby speakers throw it off.

## Before filming: the setup sheet

It's opened from a **Pan** button on the filming screen, shown only when gimbal control is
switched on. It's saved per shot, like walk-in.

| Step | What the person sees |
| --- | --- |
| Connect | "Looking for your Osmo Mobile 6…", then "Connected". If it fails: "Close the DJI Mimo app and try again." |
| Start | **◀ ▶** buttons. Hold to turn: slow at first, faster the longer it's held. Or move it with the gimbal's own joystick. Then **Set start**. |
| End | The same buttons, then **Set end**. Shows "Pans 40° to the right". |
| Direction | **Left** or **Right**, preset from how they moved. Choosing the other way means "go the long way round" and is only offered if the total stays under about 300°. |
| Time | The person sets exactly how long the pan takes: quick picks of 5, 10, 20 or 30 seconds, or any time from 2 to 60 seconds with a slider. Shows the speed it works out to, and warns if it's very fast (jerky footage) or very slow. |
| Easing | On by default: starts and finishes gently. |
| Try it | Goes to the start point, runs the pan, then returns. Nothing is recorded. |

**Tripod advice on the sheet:** for a steady pan, the gimbal's handle should be on a tripod, not
held.

## During a take

1. The person taps record. During the countdown, the gimbal turns back to the start point. If it
   isn't there by the end of the countdown, recording waits up to 2 seconds, then starts anyway
   and shows "Pan started late".
2. Recording starts, then the pan begins after a short pause (0.5 s by default), so the take
   doesn't open mid-move.
3. The pan runs to the end point and stops. It holds there until the take ends.
4. The gimbal stops straight away if:
   - recording stops or is cancelled;
   - the app goes into the background or closes;
   - the Bluetooth connection drops (the gimbal is sent a stop first, if possible);
   - the phone's heading stops changing while the gimbal is being told to move, for about a
     second (blocked, or the phone slipped in the clamp).
5. After the take, the gimbal goes back to the start point on its own, ready for the next take.

## How it's built

Pure Kotlin where possible, so most of it can be tested without the gimbal.

| File | What it does |
| --- | --- |
| `domain/gimbal/GimbalMove.kt` | The move as data: a list of keyframes (heading, time) plus easing and the pause before it starts. A pan is just two keyframes. |
| `domain/gimbal/PanPlanner.kt` | Turns start, end, direction and time into a `GimbalMove`. Works out the total angle and speed, and the warnings. |
| `domain/gimbal/MoveFollower.kt` | Each tick: given the target heading now and the phone's real heading, returns the speed to send. Planned speed plus a correction, limited and smoothed. Decides when the move is done. |
| `domain/gimbal/SimulatedGimbal.kt` | A fake gimbal with lag and a speed limit, for unit tests and a "no gimbal" demo mode. |
| `gimbal/DumlCodec.kt` | Builds the gimbal's message frames (CRC8 and CRC16 as in `DJI_GIMBAL_CONTROL_PLAN.md`). Unit tested against bytes captured from the real gimbal. |
| `gimbal/OsmoMobileDriver.kt` | Bluetooth, behind the `GimbalDriver` interface: scan, connect, sending speed commands about 25 times a second while moving, and stop on any problem. |
| `gimbal/PhoneHeadingSensor.kt` | Reads the game rotation vector sensor and gives a continuous heading in degrees. |
| `ui/teleprompter/GimbalPanSheet.kt` | The setup sheet. |
| `TeleprompterViewModel.kt` | Runs the move with recording: go to start during the countdown, pan, then stop. |

**Saved per shot** (optional fields on `Scene`, so old scenes still load): pan on or off, start
heading, end heading, direction, duration, easing, pause before.

Headings are relative to the phone's heading when the gimbal connected. If the phone is taken
out of the clamp, the saved points no longer line up, so the sheet asks to set them again when it
can't trust them.

**Permissions:** `BLUETOOTH_SCAN` (with `neverForLocation`) and `BLUETOOTH_CONNECT`, asked for
only when the person turns gimbal control on.

**Access:** behind Settings > Experimental > Gimbal control, Pro only, as `V2_PLAN.md` describes.
With the switch off, none of this runs.

## What the protocol write-up already confirms

From github.com/BlushTTV/om6-ble-protocol (MIT licence), tested on one Osmo Mobile 6:
- No pairing is needed: the gimbal's own Bluetooth service (FFF0) works straight after connecting.
- The speed command turns it. A frame sent to a real OM6 is used as a test in `DumlCodec`.
- Positive yaw on the wire turns it **left**; the app flips that so "right" is positive. The tilt
  sign wasn't tested.
- Each speed command lasts a set time (0.2 s) and then the gimbal stops by itself. The app re-sends
  25 times a second while moving, so if the app stops sending for any reason, the gimbal stops.
- The gimbal doesn't report its angle, which is why the phone's motion sensor is used.
- The checksums are CRC-8 init 0x77 and CRC-16 init 0x3692. `DJI_GIMBAL_CONTROL_PLAN.md` gives
  different values, which the write-up found to be wrong.

## What's built (27 December 2026, version-2 branch)

- `domain/gimbal/DumlCodec.kt`: frames, checksums, the speed command, and reading the joystick,
  battery and model code. Tested against real frames.
- `domain/gimbal/GimbalMotion.kt`: `GimbalMove`, `PanPlanner`, `MoveFollower` and
  `SimulatedGimbal`, with tests (a 40° pan lands within 1°, weak motors are corrected, a jammed
  gimbal stops, no speed jumps).
- `domain/gimbal/ShotFraming.kt`: the eye-framing maths, with tests.
- A driver layer (`domain/gimbal/GimbalDriver.kt`): everything above it works with any gimbal,
  because angles come from the phone's motion sensor. Drivers so far: `gimbal/OsmoMobileDriver.kt`
  (any DJI Osmo Mobile; built and checked against an Osmo Mobile 6) and
  `gimbal/SimulatedGimbalDriver.kt` (practice, nothing moves). Adding a gimbal means adding a
  driver.
- `gimbal/PhoneHeadingSensor.kt` and `gimbal/GimbalTestController.kt`.
- A test screen in test builds only: Settings > the test-builds card > **Gimbal test**. It can
  connect, move while a button is held, show the phone's heading, check directions, and run a
  pan from a set start to a set end. It also has a practice mode with a simulated gimbal.

## Steps

**Step 0: check the gimbal (half a day, needs the Osmo Mobile 6).** A hidden debug screen with
Connect, **◀ ▶** and a live heading readout. It answers:
- Does the speed command turn it, and which sign is left?
- Does a speed keep going on its own, or must it be sent repeatedly? How fast must it be sent?
- What are the slowest smooth speed and the top speed?
- Does it need a handshake after connecting? Does the DJI Mimo app have to be closed?
- Does the phone's heading follow the gimbal's pan closely?

If the speed command doesn't work, stop here and fall back to stage A (buttons and zoom only).

**Step 1: the moving parts, tested on the computer.** `GimbalMove`, `PanPlanner`,
`MoveFollower` and `SimulatedGimbal`, with unit tests:
- a 40° pan over 10 s lands within 1° of the end;
- easing gives no sudden jumps in speed;
- it stops when the heading stops changing;
- headings past 180° and the long way round are handled;
- very short and very long durations are handled.

**Step 2: Bluetooth and the sensor.** `DumlCodec`, `OsmoMobileDriver` and `PhoneHeadingSensor`. The
debug screen from step 0 now uses them.

**Step 3: the setup sheet and recording.** The sheet, saving per shot, and running the move with
recording, plus the safety stops.

**Step 4: polish.**
- **Try it.**
- **Back to start.**
- Showing the pan's progress on the watch.

## Done when

- A 30° pan over 10 seconds lands within 2° of the end point, 10 times in a row.
- The footage shows no visible jerks at the start, middle or end.
- Left and right both work, and so does a pan past the 180° mark.
- Stopping the take, closing the app or turning the gimbal off stops the motors within half a
  second.
- 20 takes in a row with no runaway movement.
- With gimbal control switched off, nothing about the gimbal runs.

## Growing it later

Each of these reuses `GimbalMove` and `MoveFollower`:
- **Tilt:** add pitch to the keyframes (the phone sensor gives pitch too).
- **More than two points:** "pan right, pause, pan back".
- **Return or loop:** back to start, or back and forth.
- **Eye framing:** turn and tilt so the eyes sit where the shot's framing wants them; see
  `GIMBAL_EYE_FRAMING_PLAN.md`.
- **Follow my face:** the target heading comes from where the face is in the frame instead of a
  keyframe, using the positioning guide's face detection.
- **Moves in the script:** a `<gimbal pan from="…" to="…" />` tag; that tag name is already
  reserved in the markup spec.
- **Other gimbals:** add a `GimbalDriver`; nothing above it changes.

## Decided

- After each take the gimbal goes back to the start point on its own, ready for the next take
  (27 December 2026). It waits until the take has stopped, and the person can turn this off on
  the setup sheet.
- The pan takes exactly the time the person sets, in seconds. There is no automatic timing from
  the script (27 December 2026).
