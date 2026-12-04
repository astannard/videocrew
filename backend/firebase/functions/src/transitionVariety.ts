import { AiTone } from "./vpmlPrompt";

export type TransitionTier = "plain" | "framing" | "gesture" | "signature";

export interface TransitionBudget {
  runtimeSec: number;
  tone: AiTone;
  boundaries: number;
  signatureMax: number;
  gestureAndSignatureMax: number;
  plainMin: number;
  toneRateSec: number;
  plainFloorFraction: number;
}

export interface TransitionViolation {
  rule: string;
  shotIds: string[];
  message: string;
}

export interface TransitionSummaryCounts {
  totalBoundaries: number;
  plainCount: number;
  framingCount: number;
  gestureCount: number;
  signatureCount: number;
}

export interface TransitionCheckResult {
  isPassing: boolean;
  violations: TransitionViolation[];
  counts: TransitionSummaryCounts;
  budget: TransitionBudget;
}

const FRAMING_TAGS = new Set(["punch-in", "pull-back", "angle-30", "high-low", "zoom"]);
const GESTURE_TAGS = new Set(["look-off", "look-down-up", "turn-to-cam", "nod-cut", "step-in", "prop-cut"]);
const SIGNATURE_TAGS = new Set(["exit-enter", "whip-pan", "hand-wipe", "tilt-up", "sit-stand"]);
const ANGLE_CHANGE_TAGS = new Set(["angle-30", "high-low"]);

const TONE_LABELS: Record<AiTone, string> = {
  WARM_CONFIDENT: "Warm & Confident",
  ENERGETIC_SHORT: "Energetic Short",
  CALM_EXPLAINER: "Calm Explainer",
  STORYTELLING: "Storytelling",
};

export function computeTransitionBudget(
  runtimeSec: number,
  shotCount: number,
  tone: AiTone,
): TransitionBudget {
  const safeRuntime = Math.max(1, Math.round(runtimeSec));
  const boundaries = Math.max(0, shotCount - 1);

  const toneRateSec =
    tone === "CALM_EXPLAINER" ? 60 : tone === "ENERGETIC_SHORT" ? 30 : 45;
  const plainFloorFraction =
    tone === "CALM_EXPLAINER" ? 0.5 : tone === "ENERGETIC_SHORT" ? 0.3 : 0.4;

  const r3Base = safeRuntime <= 180 ? 1 : safeRuntime <= 600 ? 2 : 3;
  const rawSignatureMax =
    boundaries === 0
      ? 0
      : tone === "CALM_EXPLAINER"
        ? Math.max(0, r3Base - 1)
        : safeRuntime < 60
          ? Math.min(1, r3Base)
          : r3Base;

  const byRuntime = Math.floor(safeRuntime / toneRateSec);
  const byBoundaryShare = boundaries === 0 ? 0 : Math.ceil(boundaries * 0.25);
  const gestureAndSignatureMax = Math.max(0, Math.min(byRuntime, byBoundaryShare));
  const signatureMax = Math.min(rawSignatureMax, gestureAndSignatureMax);
  const plainMin = Math.min(boundaries, Math.max(0, Math.ceil(boundaries * plainFloorFraction)));

  return {
    runtimeSec: safeRuntime,
    tone,
    boundaries,
    signatureMax,
    gestureAndSignatureMax,
    plainMin,
    toneRateSec,
    plainFloorFraction,
  };
}

export function formatCloudVarietyPromptBlock(budget: TransitionBudget): string {
  const toneLabel = TONE_LABELS[budget.tone] ?? "Warm & Confident";
  return [
    "TRANSITION VARIETY (hard rules, a script that breaks them is rejected)",
    `This video is ${budget.runtimeSec} seconds, tone ${toneLabel}, about ${budget.boundaries} shot changes.`,
    `- Most shot changes are a plain cut or <hold />. Use at least ${budget.plainMin} of them.`,
    `- Gesture transitions (<look-off />, <look-down-up />, <turn-to-cam />, <nod-cut />, <step-in />, <prop-cut />): at most ${budget.gestureAndSignatureMax} in the whole script.`,
    `- Signature moves (<exit-enter />, <whip-pan />, <hand-wipe />, <tilt-up />, <sit-stand />, or a look-off leading into an exit): at most ${budget.signatureMax} in the whole script. Zero is fine. Never in consecutive scenes.`,
    "- Never use the same non-plain transition on two shot changes in a row.",
    "- Never send the subject the same direction (left or right) twice within 3 shot changes.",
    "- Never repeat a pattern of transitions. Viewers notice repeated tricks and mock them.",
    "- Every non-plain transition must have a reason: a new topic, a reveal, a punchline, or a change of place. If there is no reason, use a plain cut.",
    "- Consecutive shots from the same angle must change zoom preset (1.0x, 1.3x, 1.5x) without A-B-A-B ping-pong for more than 4 shots.",
    '- If <exit-enter role="exit" dir="right" /> is used, the next shot MUST use <exit-enter role="entry" dir="left" /> (and the reverse).',
    "Before answering, count your transitions and fix any rule you broke.",
  ].join("\n");
}

export function buildRepairPrompt(vpml: string, violations: TransitionViolation[]): string {
  const list = violations
    .map((v) => {
      const shotsPart = v.shotIds.length > 0 ? ` [shots ${v.shotIds.join(", ")}]` : "";
      return `- ${v.rule}${shotsPart}: ${v.message}`;
    })
    .join("\n");
  return [
    "The VPML v1.1 script below breaks these transition variety rules:",
    list,
    "",
    "Change ONLY the transition tags, shot zoom presets (1.0x / 1.3x / 1.5x), and START/END <dir> directions on the listed shots so every rule passes.",
    "Keep ALL spoken dialogue, YAML frontmatter, shot count, and shot order completely unchanged. Output ONLY raw VPML with no markdown code fences or commentary.",
    "",
    vpml.trim(),
  ].join("\n");
}

interface ParsedShot {
  id: string;
  zoom: number;
  angle?: string;
  body: string;
}

interface ParsedTag {
  name: string;
  attrs: Record<string, string>;
  body: string;
}

interface Boundary {
  index: number;
  fromShotId: string;
  toShotId: string;
  tag: string;
  tier: TransitionTier;
  direction?: string;
  entryDirection?: string;
  isExitEnter: boolean;
  isAngleChange: boolean;
  timestampSec: number;
}

const SHOT_RE = /<shot\b([^>]*)>([\s\S]*?)<\/shot>/gi;
const TAG_RE = /<([a-z][a-z0-9-]*)\b([^>]*?)(?:\/>|>([\s\S]*?)<\/\1>)/gi;
const ATTR_RE = /([a-zA-Z0-9_-]+)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'/>]+))/g;
const EXIT_TEXT_RE = /\b(?:walk\s+(?:out|off)|exit(?:s|ing)?\s+(?:frame|right|left))\b/i;

function parseAttrs(raw: string): Record<string, string> {
  const attrs: Record<string, string> = {};
  for (const m of raw.matchAll(ATTR_RE)) {
    const k = m[1].toLowerCase();
    const v = (m[2] ?? m[3] ?? m[4] ?? "").trim();
    attrs[k] = v;
  }
  return attrs;
}

function parseZoom(raw?: string): number {
  if (!raw) return 1.0;
  const m = raw.match(/(\d+(?:\.\d+)?)/);
  return m ? Math.max(0.5, Math.min(8.0, Number(m[1]))) : 1.0;
}

function snapZoom(z: number): number {
  const presets = [1.0, 1.3, 1.5];
  return presets.reduce((best, p) => (Math.abs(p - z) < Math.abs(best - z) ? p : best), 1.0);
}

function oppositeDir(dir?: string): string | undefined {
  if (dir === "left") return "right";
  if (dir === "right") return "left";
  return undefined;
}

/**
 * Lightweight server-side checker mirroring the Android Kotlin TransitionVarietyChecker.
 * Used by Managed Cloud AI to trigger at most ONE server-side repair call before responding
 * (without charging the user a second quota credit, benefitting Android & future iOS clients).
 */
export function checkVpmlTransitionVariety(
  vpml: string,
  tone: AiTone,
  targetWpm = 140,
): TransitionCheckResult {
  const shots: ParsedShot[] = [];
  let idx = 0;
  for (const m of vpml.matchAll(SHOT_RE)) {
    idx += 1;
    const attrs = parseAttrs(m[1] ?? "");
    shots.push({
      id: attrs.id || String(idx),
      zoom: parseZoom(attrs.zoom),
      angle: attrs.angle?.toLowerCase(),
      body: (m[2] ?? "").trim(),
    });
  }

  const wpmPerSec = Math.max(60, Math.min(260, targetWpm)) / 60;
  const boundaries: Boundary[] = [];
  let cumulativeSec = 0;

  for (let i = 0; i < shots.length - 1; i++) {
    const shotA = shots[i];
    const shotB = shots[i + 1];
    const spokenA = shotA.body.replace(TAG_RE, " ").trim();
    const wordsA = spokenA ? spokenA.split(/\s+/).length : 0;
    cumulativeSec += Math.max(2.5, wordsA / wpmPerSec);

    const tagsA: ParsedTag[] = [...shotA.body.matchAll(TAG_RE)].map((tm) => ({
      name: tm[1].toLowerCase(),
      attrs: parseAttrs(tm[2] ?? ""),
      body: (tm[3] ?? "").trim(),
    }));
    const tagsB: ParsedTag[] = [...shotB.body.matchAll(TAG_RE)].map((tm) => ({
      name: tm[1].toLowerCase(),
      attrs: parseAttrs(tm[2] ?? ""),
      body: (tm[3] ?? "").trim(),
    }));

    const transA = tagsA.filter(
      (t) =>
        (FRAMING_TAGS.has(t.name) || GESTURE_TAGS.has(t.name) || SIGNATURE_TAGS.has(t.name)) &&
        t.attrs.role?.toLowerCase() !== "entry",
    );
    const entryB = tagsB.filter(
      (t) =>
        (FRAMING_TAGS.has(t.name) || GESTURE_TAGS.has(t.name) || SIGNATURE_TAGS.has(t.name)) &&
        t.attrs.role?.toLowerCase() === "entry",
    );
    const allTags = [...transA, ...entryB];
    const sigTag = allTags.find((t) => SIGNATURE_TAGS.has(t.name));
    const gestTag = allTags.find((t) => GESTURE_TAGS.has(t.name));
    const framTag = allTags.find((t) => FRAMING_TAGS.has(t.name));
    const holdA = tagsA.find((t) => t.name === "hold" && t.attrs.when?.toLowerCase() !== "start");
    const endDirText = tagsA
      .filter((t) => t.name === "dir" && t.attrs.when?.toLowerCase() === "end")
      .map((t) => `${t.body} ${t.attrs.note ?? ""}`)
      .join(" ");
    const hasExitText = EXIT_TEXT_RE.test(endDirText);
    const isExitEnter = sigTag?.name === "exit-enter" || hasExitText;

    let tag = "cut";
    let tier: TransitionTier = "plain";
    if (isExitEnter) {
      tag = "exit-enter";
      tier = "signature";
    } else if (sigTag) {
      tag = sigTag.name;
      tier = "signature";
    } else if (gestTag) {
      tag = gestTag.name;
      tier = "gesture";
    } else if (framTag) {
      tag = framTag.name;
      tier = "framing";
    } else if (holdA) {
      tag = "hold";
      tier = "plain";
    }

    const exitTag = transA.find((t) => t.name === tag) ?? transA.find((t) => t.attrs.dir);
    const entryTag = entryB.find((t) => t.name === tag) ?? entryB.find((t) => t.attrs.dir);
    const dirRaw = exitTag?.attrs.dir?.toLowerCase();
    const direction = dirRaw === "left" || dirRaw === "right" ? dirRaw : undefined;
    const entryDirRaw = entryTag?.attrs.dir?.toLowerCase();
    const entryDirection = entryDirRaw === "left" || entryDirRaw === "right" ? entryDirRaw : undefined;

    const isAngleChange =
      allTags.some((t) => ANGLE_CHANGE_TAGS.has(t.name)) ||
      (Boolean(shotA.angle) && Boolean(shotB.angle) && shotA.angle !== shotB.angle);

    boundaries.push({
      index: i,
      fromShotId: shotA.id,
      toShotId: shotB.id,
      tag,
      tier,
      direction,
      entryDirection,
      isExitEnter,
      isAngleChange,
      timestampSec: cumulativeSec,
    });
  }

  const lastSpoken = shots.length > 0 ? shots[shots.length - 1].body.replace(TAG_RE, " ").trim() : "";
  const lastWords = lastSpoken ? lastSpoken.split(/\s+/).length : 0;
  const totalRuntime = Math.max(1, Math.round(cumulativeSec + Math.max(2.5, lastWords / wpmPerSec)));
  const budget = computeTransitionBudget(totalRuntime, shots.length, tone);

  const counts: TransitionSummaryCounts = {
    totalBoundaries: boundaries.length,
    plainCount: boundaries.filter((b) => b.tier === "plain").length,
    framingCount: boundaries.filter((b) => b.tier === "framing").length,
    gestureCount: boundaries.filter((b) => b.tier === "gesture").length,
    signatureCount: boundaries.filter((b) => b.tier === "signature").length,
  };

  if (boundaries.length === 0) {
    return { isPassing: true, violations: [], counts, budget };
  }

  const violations: TransitionViolation[] = [];

  // R1
  for (let i = 1; i < boundaries.length; i++) {
    if (boundaries[i].tier !== "plain" && boundaries[i].tag === boundaries[i - 1].tag) {
      violations.push({
        rule: "R1",
        shotIds: [boundaries[i - 1].fromShotId, boundaries[i].fromShotId],
        message: `Back-to-back <${boundaries[i].tag} /> on shots ${boundaries[i - 1].fromShotId} and ${boundaries[i].fromShotId}.`,
      });
    }
  }

  // R2
  for (let i = 0; i < boundaries.length; i++) {
    const dir = boundaries[i].direction;
    if (!dir || boundaries[i].tier === "plain") continue;
    for (let j = Math.max(0, i - 3); j < i; j++) {
      if (boundaries[j].tier !== "plain" && boundaries[j].direction === dir) {
        violations.push({
          rule: "R2",
          shotIds: [boundaries[j].fromShotId, boundaries[i].fromShotId],
          message: `Direction '${dir}' repeated within 3 boundaries.`,
        });
        break;
      }
    }
  }

  // R3
  const sigs = boundaries.filter((b) => b.tier === "signature");
  if (sigs.length > budget.signatureMax) {
    violations.push({
      rule: "R3",
      shotIds: sigs.map((s) => s.fromShotId),
      message: `${sigs.length} signature moves exceed cap of ${budget.signatureMax}.`,
    });
  }
  for (let k = 1; k < sigs.length; k++) {
    if (sigs[k].index - sigs[k - 1].index < 4 || sigs[k].timestampSec - sigs[k - 1].timestampSec < 90) {
      violations.push({
        rule: "R3",
        shotIds: [sigs[k - 1].fromShotId, sigs[k].fromShotId],
        message: "Signature moves are too close together (need >= 4 boundaries and >= 90s).",
      });
    }
  }

  // R4
  const gestAndSig = boundaries.filter((b) => b.tier === "gesture" || b.tier === "signature");
  if (gestAndSig.length > budget.gestureAndSignatureMax) {
    violations.push({
      rule: "R4",
      shotIds: gestAndSig.map((b) => b.fromShotId),
      message: `${gestAndSig.length} gesture/signature moves exceed cap of ${budget.gestureAndSignatureMax}.`,
    });
  }

  // R5
  const byTag = new Map<string, Boundary[]>();
  for (const b of boundaries.filter((x) => x.tier !== "plain")) {
    const list = byTag.get(b.tag) ?? [];
    list.push(b);
    byTag.set(b.tag, list);
  }
  for (const [tag, list] of byTag.entries()) {
    if (list.length >= 2 && list.length / boundaries.length > 0.4001) {
      violations.push({
        rule: "R5",
        shotIds: list.map((b) => b.fromShotId),
        message: `<${tag} /> exceeds 40% of shot boundaries.`,
      });
    }
  }
  if (boundaries.length >= 6) {
    const distinct = new Set(boundaries.map((b) => (b.tier === "plain" ? "plain" : b.tag)));
    if (distinct.size < 3) {
      violations.push({
        rule: "R5",
        shotIds: shots.map((s) => s.id),
        message: `Only ${distinct.size} distinct transition types across ${boundaries.length} boundaries (need >= 3).`,
      });
    }
  }

  // R6
  if (counts.plainCount < budget.plainMin) {
    violations.push({
      rule: "R6",
      shotIds: boundaries.filter((b) => b.tier !== "plain").map((b) => b.fromShotId),
      message: `Only ${counts.plainCount} plain cuts/holds (need at least ${budget.plainMin}).`,
    });
  }

  // R7: No repeated sequence of >= 2 transitions appearing >= 3 times (or X-Y-X-Y-X alternation)
  if (boundaries.length >= 5) {
    const seq = boundaries.map((b) => (b.tier === "plain" ? "plain" : b.tag));
    let foundPattern = false;
    const maxLen = Math.floor(seq.length / 3);
    for (let len = 2; len <= maxLen && !foundPattern; len++) {
      for (let start = 0; start <= seq.length - len * 3 && !foundPattern; start++) {
        const pat = seq.slice(start, start + len);
        if (pat.every((t) => t === "plain")) continue;
        let count = 0;
        const matchedShots: string[] = [];
        let cursor = start;
        while (cursor <= seq.length - len) {
          const matches = pat.every((t, k) => seq[cursor + k] === t);
          if (matches) {
            count++;
            for (let k = 0; k < len; k++) {
              if (boundaries[cursor + k].tier !== "plain") {
                matchedShots.push(boundaries[cursor + k].fromShotId);
              }
            }
            cursor += len;
          } else {
            cursor++;
          }
        }
        if (count >= 3) {
          violations.push({
            rule: "R7",
            shotIds: [...new Set(matchedShots)],
            message: `Transition pattern [${pat.join(" -> ")}] repeats too predictably.`,
          });
          foundPattern = true;
        }
      }
    }
    if (!foundPattern) {
      for (let i = 0; i <= seq.length - 5; i++) {
        const x = seq[i];
        const y = seq[i + 1];
        if (x !== "plain" && x !== y && seq[i + 2] === x && seq[i + 3] === y && seq[i + 4] === x) {
          violations.push({
            rule: "R7",
            shotIds: [boundaries[i].fromShotId, boundaries[i + 2].fromShotId, boundaries[i + 4].fromShotId],
            message: `Transition pattern [${x} -> ${y}] repeats too predictably.`,
          });
          break;
        }
      }
    }
  }

  // R8
  for (let i = 0; i < boundaries.length; i++) {
    if (!boundaries[i].isAngleChange && Math.abs(shots[i].zoom - shots[i + 1].zoom) < 0.14) {
      violations.push({
        rule: "R8",
        shotIds: [shots[i].id, shots[i + 1].id],
        message: `Consecutive same-angle shots ${shots[i].id} and ${shots[i + 1].id} share zoom ${shots[i].zoom}x.`,
      });
    }
  }
  for (let start = 0; start <= shots.length - 5; start++) {
    const staticAngle = [0, 1, 2, 3].every((o) => !boundaries[start + o].isAngleChange);
    if (!staticAngle) continue;
    const zs = [0, 1, 2, 3, 4].map((o) => snapZoom(shots[start + o].zoom));
    if (zs[0] !== zs[1] && zs[0] === zs[2] && zs[2] === zs[4] && zs[1] === zs[3]) {
      violations.push({
        rule: "R8",
        shotIds: [0, 1, 2, 3, 4].map((o) => shots[start + o].id),
        message: "Zoom ping-pongs A-B-A-B across more than 4 consecutive shots.",
      });
      break;
    }
  }

  // R10
  for (const b of boundaries) {
    if (b.isExitEnter && b.direction && b.entryDirection) {
      const expected = oppositeDir(b.direction);
      if (expected && b.entryDirection !== expected) {
        violations.push({
          rule: "R10",
          shotIds: [b.fromShotId, b.toShotId],
          message: `Exit goes ${b.direction}, so shot ${b.toShotId} must enter from the ${expected}.`,
        });
      }
    }
  }

  return {
    isPassing: violations.length === 0,
    violations,
    counts,
    budget,
  };
}
