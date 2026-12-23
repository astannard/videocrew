import {
  buildRepairPrompt,
  computeTransitionBudget,
  formatCloudVarietyPromptBlock,
  TransitionViolation,
} from "./transitionVariety";

export type AiScriptAction =
  | "GENERATE_FROM_IDEA"
  | "AUTO_DIRECT_SHOTS"
  | "GENERATE_HOOKS"
  | "TIGHTEN_TO_DURATION"
  | "POLISH_DELIVERY"
  | "REVISE_SCRIPT";

export type AiTone =
  | "WARM_CONFIDENT"
  | "ENERGETIC_SHORT"
  | "CALM_EXPLAINER"
  | "STORYTELLING";

export interface ScriptGenerationRequest {
  action: AiScriptAction;
  topicOrTitle: string;
  notesOrScript: string;
  targetDurationSec: number;
  tone: AiTone;
  targetWpm: number;
  targetSecondsPerCut: number;
  editInstruction?: string;
  targetShotIds?: string[];
  sceneQuotaKey?: string;
  voiceName?: string;
  voiceInstructions?: string;
}

export interface GeminiUsageMetadata {
  promptTokens: number;
  outputTokens: number;
  totalTokens: number;
}

export interface HookVariation {
  style: string;
  text: string;
}

const TONE_META: Record<AiTone, { displayName: string; directionTone: string; styleHint: string }> = {
  WARM_CONFIDENT: {
    displayName: "Warm & Confident",
    directionTone: "warm",
    styleHint: "conversational, encouraging, clear, expert friend speaking directly to camera",
  },
  ENERGETIC_SHORT: {
    displayName: "Energetic Short",
    directionTone: "energetic",
    styleHint: "fast-paced, punchy short sentences, high-retention social video style",
  },
  CALM_EXPLAINER: {
    displayName: "Calm Explainer",
    directionTone: "calm",
    styleHint: "measured, reassuring, structured tutorial cadence with clean pauses",
  },
  STORYTELLING: {
    displayName: "Storytelling",
    directionTone: "engaged",
    styleHint: "vivid narrative arc with relatable setup, turning point, and memorable takeaway",
  },
};

export const CLOUD_SYSTEM_INSTRUCTION = `You are an elite short-form video director and spoken-word scriptwriter for solo creators filming on a phone teleprompter.
Write scripts designed for the human voice — conversational, crisp, vivid, and rhythmic, never essay prose or corporate fluff.
Strict craft rules:
- Open with immediate tension, a sharp observation, a relatable misconception, or a concrete payoff. NEVER open with clichés like "Stop scrolling", "In today's video", "Want to make X feel effortless", "Hey guys", or "Let's dive in".
- Keep sentences short and breathable (6–16 words). Use contractions naturally ("you'll", "don't", "it's").
- Deliver real, concrete value specific to the topic — expand rough notes into sharp examples and clear takeaways instead of repeating generic filler.
- Match camera framing, pacing, and transitions to emotional shifts in the script.
- Write plain text inside tags and dialogue; do not HTML-escape &, < or >.
- Always follow the requested output format exactly with zero markdown code fences and zero extra commentary.`;

const HOOK_TITLE_RULES = [
  "## On-Screen Hook Title (frontmatter)",
  "- Add `hook_titles:` with 2-3 alternative on-screen title options separated by ` | `. Each is 2-6 words, UPPER CASE, max 36 characters, no hashtags or emoji.",
  "- Titles must ADD to the spoken hook, not repeat it word for word: a punchy promise, warning, number or question a sound-off scroller understands instantly.",
  "- Vary the options' angle (e.g. one warning, one question, one promise).",
  "- Add `hook_title: <best option>` (the first option).",
  "- Add `hook_title_fit: yes` when the opening is a question, number, list, bold claim or mistake; use `hook_title_fit: no` when the opening is personal, story-led or emotional and works better as pure face-to-camera.",
];

const CLOUD_VPML_EXAMPLE = `---
title: Why Exposure Locks Save Your Shoots
hook_title: STOP THE FLICKER
hook_titles: STOP THE FLICKER | YOUR VIDEO'S FLICKERING? | ONE SETTING FIXES THIS
hook_title_fit: yes
camera: front
---
<shot id="1" title="Hook" zoom="1.0x">
  <dir when="start" tone="warm">Direct eye contact, calm authority</dir>
  Have you ever watched a clip back and wondered why the brightness keeps flickering every time you move?
  <look-off role="exit" dir="left" />
</shot>

<shot id="2" title="The Cause" zoom="1.3x">
  <look-off role="entry" dir="left" />
  Your phone is constantly recalculating exposure mid-sentence. Even raising a hand shifts your skin tone.
  <punch-in />
</shot>

<shot id="3" title="The Fix" zoom="1.5x">
  <dir when="start" tone="warm">Lean in slightly on the key step</dir>
  Before you hit record, tap and hold on your face for two seconds until you see the lock icon.
  <angle-30 role="exit" dir="left" />
</shot>

<shot id="4" title="Payoff" zoom="1.0x">
  <angle-30 role="entry" dir="left" />
  One lock at the start gives every cut the exact same studio look — no fixing it in the edit.
  <hold sec="0.6" end="true" />
</shot>`;

// Server-side model fallback chain — can be updated instantly without an APK release.
export const GEMINI_MODEL_FALLBACK_CHAIN = [
  "gemini-flash-lite-latest",
  "gemini-3.5-flash-lite",
  "gemini-3.5-flash",
];

export function buildCloudPrompt(req: ScriptGenerationRequest): string {
  const safeDuration = clamp(Math.round(req.targetDurationSec || 45), 10, 300);
  const safeWpm = clamp(Math.round(req.targetWpm || 140), 60, 260);
  const safeCutSec = clamp(req.targetSecondsPerCut || 4.0, 2.5, 12.0);
  const targetWords = Math.max(25, Math.round((safeDuration / 60) * safeWpm));
  const shotCount = clamp(Math.round(safeDuration / safeCutSec), 4, 12);
  const wordsPerShot = clamp(Math.round(targetWords / shotCount), 10, 32);
  const tone = TONE_META[req.tone] ?? TONE_META.WARM_CONFIDENT;
  const topic = req.topicOrTitle.trim() || "Creator Video";
  const notes = req.notesOrScript.trim();
  const varietyBudget = computeTransitionBudget(safeDuration, shotCount, req.tone);
  const voiceLines = formatVoicePromptLines(req);

  switch (req.action) {
    case "GENERATE_FROM_IDEA":
      return [
        "## Task",
        "Write a complete, ready-to-film VPML v1.1 multi-shot teleprompter script that feels genuinely written by a top educator/creator — specific, human, engaging, and effortless to speak aloud.",
        "## Pacing & Structure",
        "- Output ONLY raw VPML (no markdown code fences, no intro or outro commentary).",
        "- Start with YAML frontmatter containing a sharp, natural `title:` and `camera: front`.",
        `- Write ${shotCount} sequential <shot id="N" title="..." zoom="1.0x|1.3x|1.5x"> blocks.`,
        `- Target ~${targetWords} total spoken words (~${wordsPerShot} words per shot, fitting ${safeDuration}s at ${safeWpm} WPM).`,
        "- Story arc: Shot 1 = compelling specific hook paired with a clear visual opening move (such as walking into frame, stepping into camera, or leaning in via <dir when=\"start\" ...>); middle shots = crisp, concrete points with real examples/insights; final shot = memorable takeaway or natural CTA.",
        `- Tone: ${tone.displayName} (${tone.styleHint}).`,
        ...voiceLines,
        "## VPML Directing Rules",
        "- Shot 1 MUST start with a practical <dir when=\"start\" ...> opening visual move (e.g., walking into frame, stepping toward camera, or turning to face lens) so the opening looks immediately alive.",
        "- Alternate `zoom` across consecutive shots (1.0x, 1.3x, 1.5x) so every cut feels intentional.",
        `- Use short, practical <dir when="start" tone="${tone.directionTone}">...</dir> performance cues on key emotional shifts.`,
        '- Vary visual transitions cleanly between shots using plain cuts by default, plus occasional paired tags (<look-off role="exit" dir="left" /> -> <look-off role="entry" dir="left" />, <angle-30 role="exit" dir="left" /> -> <angle-30 role="entry" dir="left" />) or single tags (<punch-in />, <pull-back />, <nod-cut />).',
        '- End the final shot with <hold sec="0.6" end="true" />.',
        ...HOOK_TITLE_RULES,
        "## Transition Variety",
        formatCloudVarietyPromptBlock(varietyBudget),
        "## Example Output",
        CLOUD_VPML_EXAMPLE,
        "## Topic",
        topic,
        ...(notes
          ? ["## Creator's Key Points (weave all of these in naturally with concrete detail)", notes]
          : []),
      ].join("\n");

    case "AUTO_DIRECT_SHOTS":
      return [
        "## Task",
        "Convert the creator's draft script into a ready-to-film VPML v1.1 multi-shot teleprompter script while keeping their authentic voice and key meaning.",
        "## Rules",
        "- Output ONLY raw VPML (no markdown code fences, no commentary).",
        "- Start with YAML frontmatter (title, camera: front).",
        `- Split into ~${shotCount} sequential <shot id="N" title="..." zoom="1.0x|1.3x|1.5x"> blocks alternating zoom on cuts.`,
        `- Shot 1 MUST open with a strong hook and an intentional visual opening move in <dir when="start" tone="${tone.directionTone}"> (such as walking into frame, stepping into camera, or turning toward the lens).`,
        `- Add concise <dir when="start" tone="${tone.directionTone}"> cues, mostly plain cuts with varied framing/gesture transitions (<punch-in />, <angle-30 />, <look-off />, <nod-cut />), and <hold sec="0.6" end="true" /> on the final shot.`,
        ...voiceLines,
        ...HOOK_TITLE_RULES,
        "## Transition Variety",
        formatCloudVarietyPromptBlock(varietyBudget),
        "## Title",
        topic,
        "## Draft Script",
        notes,
      ].join("\n");

    case "GENERATE_HOOKS":
      return [
        "## Task",
        "Write 3 scroll-stopping spoken opening hooks (under 18 words each) for a solo talking-head video.",
        "## Rules",
        "- Output ONLY 3 lines in exact format: Style | Hook sentence",
        "- Line 1 style: Curiosity",
        "- Line 2 style: Common Mistake",
        "- Line 3 style: Direct Promise",
        `- Tone: ${tone.displayName} (${tone.styleHint}).`,
        ...voiceLines,
        "- Avoid generic clichés ('Stop scrolling', 'In today's video', 'Hey guys').",
        "## Topic",
        topic,
        ...(notes ? ["## Context", notes] : []),
      ].join("\n");

    case "TIGHTEN_TO_DURATION":
      return [
        "## Task",
        `Tighten the spoken wording of this script to ~${targetWords} spoken words (~${safeDuration}s at ${safeWpm} WPM) while keeping every core takeaway punchy and conversational.`,
        "## Rules",
        "- Output ONLY the updated script (no markdown fences, no commentary).",
        "- Preserve existing YAML frontmatter and VPML <shot>/<dir>/transition tags if present.",
        ...voiceLines,
        "## Original Script",
        notes,
      ].join("\n");

    case "POLISH_DELIVERY":
      return [
        "## Task",
        "Polish the spoken wording for natural teleprompter delivery: shorter breathable sentences, stronger rhythm, zero filler words, crisp conversational phrasing.",
        "## Rules",
        "- Output ONLY the polished script (no markdown fences, no commentary).",
        "- Preserve existing YAML frontmatter and VPML <shot>/<dir>/transition tags if present.",
        ...voiceLines,
        "## Original Script",
        notes,
      ].join("\n");

    case "REVISE_SCRIPT": {
      const instruction = (req.editInstruction ?? "").trim() || "Improve clarity and spoken flow.";
      const targets = (req.targetShotIds ?? []).map((id) => id.trim()).filter((id) => id.length > 0);
      if (targets.length === 1 && notes.includes("<shot")) {
        const targetId = targets[0];
        return [
          "## Task",
          `Surgically revise ONLY <shot id="${targetId}"> in the VPML v1.1 script below to satisfy the creator's edit request.`,
          "## Rules",
          `- Output ONLY the single updated <shot id="${targetId}" ...>...</shot> block (no YAML frontmatter, no other shots, no markdown fences, no commentary).`,
          `- Keep the shot id="${targetId}" attribute and valid VPML v1.1 tags (<dir>, zoom, transitions, holds).`,
          `- Tone: ${tone.displayName} (${tone.styleHint}).`,
          "- Keep transitions compatible with the neighboring shots (avoid repeating adjacent non-plain transitions, preserve opposite exit/entry directions on <exit-enter />).",
          ...voiceLines,
          "## Creator's Edit Request",
          instruction,
          "## Full Script (for surrounding context — edit ONLY shot " + targetId + ")",
          notes,
        ].join("\n");
      }
      if (targets.length === 1) {
        return [
          "## Task",
          "Revise this single-shot teleprompter script according to the creator's edit request.",
          "## Rules",
          "- Output ONLY the revised shot script (no markdown code fences, no commentary).",
          "- Preserve existing YAML frontmatter and VPML tags (<dir>, <hold>, transitions) unless the request asks to change them.",
          `- Tone: ${tone.displayName} (${tone.styleHint}).`,
          ...voiceLines,
          "## Creator's Edit Request",
          instruction,
          "## Current Shot Script",
          notes,
        ].join("\n");
      }

      const targetNote =
        targets.length > 1
          ? `- Focus changes on shot IDs [${targets.join(", ")}] and keep all other shots unchanged unless a neighboring entry/exit tag needs to stay paired.`
          : "- Apply ONLY the requested changes and preserve untouched shots, YAML frontmatter, and VPML v1.1 structure.";
      return [
        "## Task",
        "Revise the VPML v1.1 teleprompter script below according to the creator's edit request.",
        "## Rules",
        "- Output ONLY the complete updated raw VPML script (no markdown code fences, no commentary).",
        targetNote,
        `- Tone: ${tone.displayName} (${tone.styleHint}).`,
        ...voiceLines,
        "## Transition Variety",
        formatCloudVarietyPromptBlock(varietyBudget),
        "## Creator's Edit Request",
        instruction,
        "## Current Script",
        notes,
      ].join("\n");
    }
  }
}

function formatVoicePromptLines(req: ScriptGenerationRequest): string[] {
  const voiceName = (req.voiceName ?? "").trim();
  const voiceInstructions = (req.voiceInstructions ?? "").trim();
  if (!voiceName && !voiceInstructions) return [];
  const lines = ["## Script Voice (keep consistent across every shot in this scene)"];
  if (voiceName) lines.push(`- Voice: ${voiceName}`);
  if (voiceInstructions) lines.push(`- Guidance: ${voiceInstructions}`);
  return lines;
}

export async function callGeminiWithFallback(
  apiKey: string,
  req: ScriptGenerationRequest,
): Promise<{ rawText: string; modelUsed: string; usage?: GeminiUsageMetadata }> {
  const prompt = buildCloudPrompt(req);
  const isSingleShotEdit =
    req.action === "REVISE_SCRIPT" && (req.targetShotIds?.length ?? 0) === 1;
  const temperature =
    req.action === "GENERATE_HOOKS"
      ? 0.8
      : req.action === "GENERATE_FROM_IDEA"
        ? 0.7
        : req.action === "REVISE_SCRIPT"
          ? 0.45
          : 0.4;

  const requestBody = JSON.stringify({
    systemInstruction: {
      parts: [{ text: CLOUD_SYSTEM_INSTRUCTION }],
    },
    contents: [
      {
        role: "user",
        parts: [{ text: prompt }],
      },
    ],
    generationConfig: {
      temperature,
      maxOutputTokens: isSingleShotEdit ? 1024 : 4096,
    },
  });

  let lastError: Error | null = null;
  for (const model of GEMINI_MODEL_FALLBACK_CHAIN) {
    const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(
      model,
    )}:generateContent?key=${encodeURIComponent(apiKey)}`;

    const res = await fetch(endpoint, {
      method: "POST",
      headers: { "Content-Type": "application/json; charset=UTF-8" },
      body: requestBody,
    });

    const text = await res.text();
    if (!res.ok) {
      const err = new Error(`Gemini ${model} HTTP ${res.status}: ${text.slice(0, 240)}`);
      lastError = err;
      if (res.status === 400 || res.status === 401 || res.status === 403) {
        throw err;
      }
      continue;
    }

    const extracted = extractTextFromGeminiJson(text);
    if (extracted) {
      return {
        rawText: stripCodeFences(extracted),
        modelUsed: model,
        usage: extractUsageFromGeminiJson(text),
      };
    }
    lastError = new Error(`Gemini ${model} returned an empty candidate`);
  }

  throw lastError ?? new Error("All Gemini models failed");
}

/**
 * Single-attempt server-side transition variety repair call.
 * Invoked at most once when the initial Gemini output violates R1–R10, without charging
 * an additional quota credit (benefits Android and future iOS clients equally).
 */
export async function callGeminiRepairWithFallback(
  apiKey: string,
  vpml: string,
  violations: TransitionViolation[],
): Promise<{ rawText: string; modelUsed: string }> {
  const repairPrompt = buildRepairPrompt(vpml, violations);
  const requestBody = JSON.stringify({
    systemInstruction: {
      parts: [{ text: CLOUD_SYSTEM_INSTRUCTION }],
    },
    contents: [
      {
        role: "user",
        parts: [{ text: repairPrompt }],
      },
    ],
    generationConfig: {
      temperature: 0.2,
      maxOutputTokens: 4096,
    },
  });

  let lastError: Error | null = null;
  for (const model of GEMINI_MODEL_FALLBACK_CHAIN) {
    const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(
      model,
    )}:generateContent?key=${encodeURIComponent(apiKey)}`;

    const res = await fetch(endpoint, {
      method: "POST",
      headers: { "Content-Type": "application/json; charset=UTF-8" },
      body: requestBody,
    });

    const text = await res.text();
    if (!res.ok) {
      const err = new Error(`Gemini repair ${model} HTTP ${res.status}: ${text.slice(0, 240)}`);
      lastError = err;
      if (res.status === 400 || res.status === 401 || res.status === 403) {
        throw err;
      }
      continue;
    }

    const extracted = extractTextFromGeminiJson(text);
    if (extracted) {
      return { rawText: stripCodeFences(extracted), modelUsed: model };
    }
    lastError = new Error(`Gemini repair ${model} returned an empty candidate`);
  }

  throw lastError ?? new Error("All Gemini models failed during variety repair");
}

function extractTextFromGeminiJson(body: string): string | null {
  const parsed = JSON.parse(body) as {
    candidates?: Array<{
      content?: { parts?: Array<{ text?: string; thought?: boolean }> };
    }>;
  };
  const parts = parsed.candidates?.[0]?.content?.parts ?? [];
  const spoken = parts
    .filter((p) => p.thought !== true && typeof p.text === "string" && p.text.trim().length > 0)
    .map((p) => p.text!.trim())
    .join("\n")
    .trim();
  return spoken.length > 0 ? spoken : null;
}

function extractUsageFromGeminiJson(body: string): GeminiUsageMetadata | undefined {
  try {
    const parsed = JSON.parse(body) as {
      usageMetadata?: {
        promptTokenCount?: number;
        candidatesTokenCount?: number;
        totalTokenCount?: number;
      };
    };
    const u = parsed.usageMetadata;
    if (!u) return undefined;
    const promptTokens = Number(u.promptTokenCount ?? 0);
    const outputTokens = Number(u.candidatesTokenCount ?? 0);
    const totalTokens = Number(u.totalTokenCount ?? promptTokens + outputTokens);
    return { promptTokens, outputTokens, totalTokens };
  } catch {
    return undefined;
  }
}

/**
 * Splices a model-returned single `<shot id="X">...</shot>` block back into the
 * original multi-shot VPML, guaranteeing untouched shots remain byte-for-byte identical.
 */
export function spliceEditedShotIntoVpml(
  originalVpml: string,
  targetShotId: string,
  modelOutput: string,
): string {
  const cleaned = stripCodeFences(modelOutput);
  const shotRe = /<shot\b([^>]*)>[\s\S]*?<\/shot>/gi;
  const idAttrRe = /\bid\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'/>]+))/i;

  const extractShotId = (attrStr: string, index1Based: number): string => {
    const m = attrStr.match(idAttrRe);
    const val = (m?.[1] ?? m?.[2] ?? m?.[3] ?? "").trim();
    return val.length > 0 ? val : String(index1Based);
  };

  // Find replacement block in model output (prefer matching id, else first <shot> block)
  const outputMatches = [...cleaned.matchAll(shotRe)];
  if (outputMatches.length === 0) {
    return originalVpml;
  }
  const replacementBlock =
    outputMatches.find((m, idx) => extractShotId(m[1] ?? "", idx + 1) === targetShotId)?.[0] ??
    outputMatches[0][0];

  // Replace ONLY the matching shot in originalVpml
  let shotIndex = 0;
  let replaced = false;
  const result = originalVpml.replace(shotRe, (fullMatch, attrs: string) => {
    shotIndex += 1;
    if (!replaced && extractShotId(attrs ?? "", shotIndex) === targetShotId) {
      replaced = true;
      return replacementBlock;
    }
    return fullMatch;
  });

  return replaced ? result : originalVpml;
}

export function stripCodeFences(raw: string): string {
  const trimmed = raw.trim();
  const fenced = trimmed.match(/^```[a-zA-Z0-9_-]*\s*\n([\s\S]*?)\n```$/);
  return (fenced ? fenced[1] : trimmed).trim();
}

export function extractTitleFromVpml(vpml: string, fallback: string): string {
  const match = vpml.match(/^title\s*:\s*(.+)$/im);
  const title = match?.[1]?.trim().replace(/^["']|["']$/g, "");
  return title && title.length > 0 ? title : fallback;
}

export function parseHooks(raw: string): HookVariation[] {
  const cleaned = stripCodeFences(raw);
  return cleaned
    .split(/\r?\n/)
    .map((line) => line.replace(/^\s*(?:\d+[.)]|[-*])\s*/, "").trim())
    .filter((line) => line.length > 0)
    .map((line) => {
      const idx = line.indexOf("|");
      if (idx > 0) {
        return {
          style: line.slice(0, idx).trim(),
          text: line.slice(idx + 1).trim(),
        };
      }
      return { style: "Hook", text: line };
    })
    .filter((h) => h.text.length > 0)
    .slice(0, 5);
}

function clamp(v: number, min: number, max: number): number {
  return Math.max(min, Math.min(max, v));
}
