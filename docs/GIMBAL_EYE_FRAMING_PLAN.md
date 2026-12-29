# Gimbal eye framing plan

Status: planning. Started 27 December 2026. Part of version 2, gimbal stage B (see `V2_PLAN.md`).
Target gimbal: DJI Osmo Mobile 6.

## What it does

Each shot has a framing: where the person's eyes and head should sit in the picture. A close-up
wants the eyes higher and the face bigger than a wide shot; an interview look puts the person
off to one side with space in front of them.

The person picks the framing for the shot and taps **Frame me**. The app finds their eyes and
turns and tilts the gimbal until the eyes are in the right place. The gimbal then holds still for
the take.

It builds on two other version 2 pieces:
- **The camera positioning guide**, for face detection and the framing targets. Without a gimbal,
  the guide tells the person "Raise the phone" or "Move left". With a gimbal, the gimbal does it.
- **The gimbal pan shot** (`GIMBAL_PAN_PLAN.md`), for the Bluetooth connection, the phone's
  motion sensor and the code that steers the gimbal to a heading.

## Framings

Starting values, to be tuned on real footage. Positions are measured on the portrait video
frame: 0% is the top or left edge, 100% the bottom or right.

| Framing | Eyes from top | Eyes across | Head height | Use |
| --- | --- | --- | --- | --- |
| Wide | 30% | Centre | About 8% of frame | Showing the room, walking in |
| Medium | 33% | Centre | About 15% | Most talking to camera |
| Medium close-up | 36% | Centre | About 22% | Making a point |
| Close-up | 40% | Centre | About 32% | Emphasis, punch-ins |
| Interview left / right | 35% | Left or right third | About 18% | Looking just off the lens, with space in front of you |

Across: the gimbal fixes it by panning. Up and down: the gimbal fixes it by tilting.

**Head size can't be fixed by the gimbal**, because it depends on how far away the person is.
For that:
- **Zoom:** the app can zoom in a little to reach the head size, using the camera's existing
  smooth zoom. It warns if that would go past about 2× and look soft.
- **Distance:** otherwise it tells the person "Step closer" or "Step back", as the positioning
  guide does.

Zooming to fix head size is on by default; the person can turn it off for a shot.

## How the person uses it

1. **Before the take:** on the filming screen, a **Framing** chip shows the shot's framing, e.g.
   "Medium". Tap it to change it. It's saved per shot.
2. **Framing runs on its own during the recording countdown,** because the person is already
   standing in position by then. The countdown stretches by up to 2 seconds if the gimbal is
   still moving. They can also tap **Frame me** at any time, on the phone or the watch, to check
   the framing before recording. The watch matters, because they're standing away from the
   phone.
3. When they tap **Frame me**, the app counts "3, 2, 1" so they can settle and look at the lens,
   then moves the gimbal. During the recording countdown it moves straight away.
   - Most of the turn is done in one smooth move, from where the eyes are now.
   - It then checks the face again and makes a small correction.
   - "Framed" plus a short beep and a watch buzz mean it's done, usually within 2–3 seconds.
4. **The gimbal holds still for the take.** It doesn't chase small movements, because a camera
   that keeps adjusting looks amateurish. A "keep me framed" mode that follows the person is a
   later step.

**Shots where they walk in:** the person isn't in the picture when recording starts, so the
countdown doesn't try to find them. Instead they stand on their mark, tap **Frame me**, then walk
out of shot and start the take; the countdown returns the gimbal to those saved angles. The framing is
saved as gimbal angles, so the gimbal goes back to it even with nobody in view.

**Match last shot:** framing saved from the previous shot can be reused, so cuts between takes
line up.

**With a pan shot:** if the shot also has a pan, framing sets only the tilt (eye height) at the
start point, and the pan handles left and right.

## How it works

1. **Find the eyes.** ML Kit face detection, on the phone, gives both eye positions and the face
   size. It uses the camera stream that already feeds the watch preview (320×240), so it doesn't
   need another camera stream. If several people are in shot, it picks the largest face.
2. **Turn the picture error into angles.** The camera's field of view comes from the lens
   details Android reports, adjusted for the current zoom. With that, "the eyes are 12% too low"
   becomes "tilt down 4.1°". The front camera's mirror image and the phone's rotation are
   allowed for.
3. **Move.** The target heading and tilt are handed to the same steering code as the pan shot,
   which checks progress against the phone's own motion sensor. The gimbal isn't known to report
   its angles.
4. **Check and correct.** Detect the face again. If the eyes are within about 3% of the target,
   stop. Otherwise correct, at most two more times.
5. **Give up cleanly.** If no face is found within about 5 seconds, it says "Can't see you: stand
   where you'll film and face the camera". It never moves the gimbal without a face to aim at,
   except when returning to saved angles.

Nothing from the camera leaves the phone.

## How it's built

| File | What it does |
| --- | --- |
| `domain/framing/ShotFraming.kt` | The framings in the table above, as data, shared with the positioning guide. |
| `domain/framing/FramingError.kt` | From eye positions, face size and target, works out how far off the framing is and in which direction. Pure Kotlin, unit tested. |
| `domain/framing/FrameToAngles.kt` | Turns that error into pan and tilt angles, using field of view, zoom, mirroring and rotation. Unit tested. |
| `domain/framing/FrameMeSequence.kt` | The steps: countdown, big move, check, correct, done or give up. Runs against `SimulatedGimbal` in tests. |
| `camera/FaceFramingAnalyzer.kt` | ML Kit face detection on the shared stream (also used by the positioning guide). |
| `domain/gimbal/MoveFollower.kt` | From the pan plan, extended to steer tilt as well as pan. |
| `ui/teleprompter/FramingChip.kt` | The Framing chip, the framing picker and the **Frame me** button. |
| Watch app | A **Frame me** button and a "Framed" buzz. |

**Saved per shot** (optional fields on `Scene`, so old scenes still load): framing type, whether
zoom is allowed, and the saved gimbal heading and tilt once framed.

**Script support later:** the AI could suggest a framing per shot, as a `framing: close-up`
setting at the top of a shot, the same way it now suggests hook titles.

## Steps

1. **Gimbal check, part of the pan plan's step 0.** Also confirm that tilt can be steered the
   same way as pan, and how far it can tilt.
2. **The maths, tested on the computer:** `ShotFraming`, `FramingError`, `FrameToAngles` and
   `FrameMeSequence` with the simulated gimbal. Tests cover eyes too low or high, too far left or
   right, the front camera's mirroring, a zoomed lens, no face, and two faces.
3. **Face detection on the phone,** shared with the positioning guide. Check it finds the eyes
   reliably at wide-shot distances. A face that's only 8% of the frame is small in a 320×240
   stream, and the stream may need to be larger for wide shots.
4. **Frame me with the gimbal:** the chip, the picker, the button, the watch button and the
   beep.
5. **Walk-in support and Match last shot.**
6. **Later: keep me framed.** Gentle correction during the take, with a large dead zone and slow
   movement so it doesn't keep adjusting.

## Done when

- For each framing, **Frame me** puts the eyes within 3% of the target, 10 times in a row,
  within 4 seconds.
- It works with the front camera and the back camera, and with the phone zoomed in.
- With nobody in shot, the gimbal doesn't move, apart from going back to saved angles.
- A walk-in shot framed beforehand looks the same as one framed with the person standing there.
- Two shots framed with Match last shot cut together without the eyes visibly jumping.
- Like all gimbal features: behind the Pro-only experimental switch, and stops on any problem.

## Decided

- Framing runs automatically during the recording countdown, and **Frame me** can also be tapped
  at any time (27 December 2026). Walk-in shots use framing saved beforehand instead.
- The app may zoom to fix head size by default; it can be turned off per shot (27 December 2026).
