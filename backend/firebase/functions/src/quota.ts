export type SubscriptionTier = "FREE" | "PRO" | "STUDIO";

export const FREE_TRIAL_SCRIPT_LIMIT = 5;
export const STUDIO_MONTHLY_SCRIPT_LIMIT = 200;
export const FREE_SHOT_EDITS_PER_SCENE = 10;
export const PAID_SHOT_EDITS_PER_CREDIT = 5;
export const MAX_TRIAL_FOLLOWUPS_PER_SCRIPT = 30;
export const MONTHLY_WINDOW_MS = 30 * 24 * 60 * 60 * 1000;

export type ScriptActionKind =
  | "GENERATE_FROM_IDEA"
  | "AUTO_DIRECT_SHOTS"
  | "GENERATE_HOOKS"
  | "TIGHTEN_TO_DURATION"
  | "POLISH_DELIVERY"
  | "REVISE_SCRIPT";

export interface EntitlementDoc {
  tier: SubscriptionTier;
  activeProductId?: string | null;
  /** Canonical lifetime Pro trial runs used (max 5 per account & device, never resets monthly). */
  trialRunsUsed: number;
  /** Legacy mirror of trialRunsUsed kept for backward compatibility with older reads. */
  freeTrialUsed: number;
  studioMonthlyUsed: number;
  studioResetAtEpochMs: number;
  subscriptionExpiryEpochMs?: number | null;
  updatedAtEpochMs: number;
}

export interface DeviceTrialDoc {
  trialRunsUsed: number;
  lastUid: string;
  updatedAtEpochMs: number;
}

export interface TrialScriptDoc {
  sceneKey: string;
  trialRunNumber: number;
  followUpsUsed: number;
  createdAtEpochMs: number;
  updatedAtEpochMs: number;
}

export interface SceneShotEditDoc {
  shotEditsUsed: number;
  updatedAtEpochMs: number;
}

export interface ShotEditAllowanceResponse {
  sceneKey: string;
  used: number;
  freeLimit: number;
  freeRemaining: number;
  paidBundleSize: number;
  paidBundleRemaining: number;
  chargedCreditThisRequest: boolean;
}

export interface QuotaResponse {
  tier: SubscriptionTier;
  used: number;
  limit: number;
  remaining: number;
  resetAtEpochMs: number | null;
  /** Lifetime Pro trial runs used (synced across account + device hash). */
  trialRunsUsed?: number;
  /** True only when this request newly consumed 1 of the 5 lifetime Pro trial runs. */
  consumedTrialRun?: boolean;
  /** 1-based trial run number (1..5) if this request consumed a trial run. */
  trialRunNumber?: number | null;
}

export interface QuotaEligibilityResult {
  allowed: boolean;
  willConsumeTrialRun: boolean;
  isTrialFollowUp: boolean;
  effectiveTrialRunsUsed: number;
  quota: QuotaResponse;
  reason?: "TRIAL_EXHAUSTED" | "PRO_MONTHLY_EXHAUSTED" | "FOLLOWUP_LIMIT_REACHED";
}

export interface CommitQuotaResult {
  allowed: boolean;
  nextDoc: EntitlementDoc;
  nextDeviceDoc: DeviceTrialDoc | null;
  nextTrialScriptDoc: TrialScriptDoc | null;
  quota: QuotaResponse;
  countedAgainst: "FREE_TRIAL" | "STUDIO_MONTHLY" | "TRIAL_FOLLOWUP" | "NONE";
}

export interface QuotaReservationResult {
  allowed: boolean;
  nextDoc: EntitlementDoc;
  quota: QuotaResponse;
  countedAgainst: "FREE_TRIAL" | "STUDIO_MONTHLY" | "NONE";
}

export interface SingleShotQuotaReservationResult extends QuotaReservationResult {
  nextSceneShotEditDoc: SceneShotEditDoc;
  shotEditAllowance: ShotEditAllowanceResponse;
  chargedCredit: boolean;
}

export function normalizeDeviceHash(raw: unknown): string | null {
  if (typeof raw !== "string") return null;
  const cleaned = raw.trim().toLowerCase();
  return /^[a-f0-9]{32,128}$/.test(cleaned) ? cleaned : null;
}

export function isNewTrialScriptAction(action: ScriptActionKind): boolean {
  return action === "GENERATE_FROM_IDEA" || action === "AUTO_DIRECT_SHOTS";
}

export function isTrialFollowUpAction(action: ScriptActionKind): boolean {
  return (
    action === "REVISE_SCRIPT" ||
    action === "TIGHTEN_TO_DURATION" ||
    action === "POLISH_DELIVERY" ||
    action === "GENERATE_HOOKS"
  );
}

export function defaultEntitlementDoc(nowMs: number): EntitlementDoc {
  return {
    tier: "FREE",
    activeProductId: null,
    trialRunsUsed: 0,
    freeTrialUsed: 0,
    studioMonthlyUsed: 0,
    studioResetAtEpochMs: 0,
    subscriptionExpiryEpochMs: null,
    updatedAtEpochMs: nowMs,
  };
}

export function normalizeEntitlementDoc(
  raw: Partial<EntitlementDoc> | undefined,
  nowMs: number,
): EntitlementDoc {
  const base = defaultEntitlementDoc(nowMs);
  if (!raw) return base;

  let tier: SubscriptionTier =
    raw.tier === "STUDIO" || raw.tier === "PRO" || raw.tier === "FREE"
      ? raw.tier
      : "FREE";

  // Automatically downgrade expired Pro subscriptions if expiry timestamp has passed.
  if (
    tier === "STUDIO" &&
    typeof raw.subscriptionExpiryEpochMs === "number" &&
    raw.subscriptionExpiryEpochMs > 0 &&
    raw.subscriptionExpiryEpochMs < nowMs
  ) {
    tier = "FREE";
  }

  const normalizedTrialRuns = Math.max(
    0,
    Math.floor(raw.trialRunsUsed ?? 0),
    Math.floor(raw.freeTrialUsed ?? 0),
  );

  return {
    tier,
    activeProductId: raw.activeProductId ?? null,
    trialRunsUsed: normalizedTrialRuns,
    freeTrialUsed: normalizedTrialRuns,
    studioMonthlyUsed: Math.max(0, Math.floor(raw.studioMonthlyUsed ?? 0)),
    studioResetAtEpochMs: Math.max(0, Math.floor(raw.studioResetAtEpochMs ?? 0)),
    subscriptionExpiryEpochMs: raw.subscriptionExpiryEpochMs ?? null,
    updatedAtEpochMs: raw.updatedAtEpochMs ?? nowMs,
  };
}

export function computeEffectiveTrialRunsUsed(
  userDoc: EntitlementDoc,
  deviceDoc?: Partial<DeviceTrialDoc> | null,
): number {
  const deviceUsed = Math.max(0, Math.floor(deviceDoc?.trialRunsUsed ?? 0));
  return Math.max(userDoc.trialRunsUsed, userDoc.freeTrialUsed, deviceUsed);
}

/**
 * Pre-flight eligibility check executed BEFORE calling Gemini.
 * Does NOT decrement or mutate any counters so failed Gemini calls never consume a run.
 */
export function checkScriptQuotaEligibility(params: {
  current: Partial<EntitlementDoc> | undefined;
  deviceDoc?: Partial<DeviceTrialDoc> | null;
  trialScriptDoc?: Partial<TrialScriptDoc> | null;
  action: ScriptActionKind;
  nowMs: number;
}): QuotaEligibilityResult {
  const doc = normalizeEntitlementDoc(params.current, params.nowMs);

  // Paid Pro subscribers use the monthly 200-script pool.
  if (doc.tier === "STUDIO") {
    const isResetDue = doc.studioResetAtEpochMs <= 0 || doc.studioResetAtEpochMs <= params.nowMs;
    const used = isResetDue ? 0 : doc.studioMonthlyUsed;
    const resetAt = isResetDue ? params.nowMs + MONTHLY_WINDOW_MS : doc.studioResetAtEpochMs;
    const allowed = used < STUDIO_MONTHLY_SCRIPT_LIMIT;
    return {
      allowed,
      willConsumeTrialRun: false,
      isTrialFollowUp: false,
      effectiveTrialRunsUsed: doc.trialRunsUsed,
      quota: {
        tier: "STUDIO",
        used,
        limit: STUDIO_MONTHLY_SCRIPT_LIMIT,
        remaining: Math.max(0, STUDIO_MONTHLY_SCRIPT_LIMIT - used),
        resetAtEpochMs: resetAt,
        trialRunsUsed: doc.trialRunsUsed,
        consumedTrialRun: false,
        trialRunNumber: null,
      },
      ...(allowed ? {} : { reason: "PRO_MONTHLY_EXHAUSTED" as const }),
    };
  }

  // Free (or non-subscription) users use the 5-run lifetime Pro trial (account + device capped).
  const effectiveUsed = computeEffectiveTrialRunsUsed(doc, params.deviceDoc);
  const remaining = Math.max(0, FREE_TRIAL_SCRIPT_LIMIT - effectiveUsed);
  const hasRegisteredTrialScript = Boolean(
    params.trialScriptDoc && typeof params.trialScriptDoc.sceneKey === "string",
  );

  // Rewrites, voice rewrites, scene edits, tighten/polish, and 3 opening hooks on a
  // trial script do NOT consume another trial run (even right after run 5 finishes).
  if (isTrialFollowUpAction(params.action)) {
    if (hasRegisteredTrialScript) {
      const followUpsUsed = Math.max(0, Math.floor(params.trialScriptDoc?.followUpsUsed ?? 0));
      const allowed = followUpsUsed < MAX_TRIAL_FOLLOWUPS_PER_SCRIPT;
      return {
        allowed,
        willConsumeTrialRun: false,
        isTrialFollowUp: true,
        effectiveTrialRunsUsed: effectiveUsed,
        quota: {
          tier: doc.tier,
          used: effectiveUsed,
          limit: FREE_TRIAL_SCRIPT_LIMIT,
          remaining,
          resetAtEpochMs: null,
          trialRunsUsed: effectiveUsed,
          consumedTrialRun: false,
          trialRunNumber: null,
        },
        ...(allowed ? {} : { reason: "FOLLOWUP_LIMIT_REACHED" as const }),
      };
    }

    // Hooks or editor edits requested while trial runs remain (before saving a script)
    // are allowed without consuming a new script run.
    if (effectiveUsed < FREE_TRIAL_SCRIPT_LIMIT) {
      return {
        allowed: true,
        willConsumeTrialRun: false,
        isTrialFollowUp: true,
        effectiveTrialRunsUsed: effectiveUsed,
        quota: {
          tier: doc.tier,
          used: effectiveUsed,
          limit: FREE_TRIAL_SCRIPT_LIMIT,
          remaining,
          resetAtEpochMs: null,
          trialRunsUsed: effectiveUsed,
          consumedTrialRun: false,
          trialRunNumber: null,
        },
      };
    }

    // No trial runs left and not attached to an active trial script.
    return {
      allowed: false,
      willConsumeTrialRun: false,
      isTrialFollowUp: false,
      effectiveTrialRunsUsed: effectiveUsed,
      quota: {
        tier: doc.tier,
        used: effectiveUsed,
        limit: FREE_TRIAL_SCRIPT_LIMIT,
        remaining: 0,
        resetAtEpochMs: null,
        trialRunsUsed: effectiveUsed,
        consumedTrialRun: false,
        trialRunNumber: null,
      },
      reason: "TRIAL_EXHAUSTED",
    };
  }

  // Primary new script generation (`GENERATE_FROM_IDEA` / `AUTO_DIRECT_SHOTS`):
  // requires effectiveUsed < 5 and will consume 1 trial run ONLY after Gemini succeeds.
  if (effectiveUsed >= FREE_TRIAL_SCRIPT_LIMIT) {
    return {
      allowed: false,
      willConsumeTrialRun: false,
      isTrialFollowUp: false,
      effectiveTrialRunsUsed: effectiveUsed,
      quota: {
        tier: doc.tier,
        used: effectiveUsed,
        limit: FREE_TRIAL_SCRIPT_LIMIT,
        remaining: 0,
        resetAtEpochMs: null,
        trialRunsUsed: effectiveUsed,
        consumedTrialRun: false,
        trialRunNumber: null,
      },
      reason: "TRIAL_EXHAUSTED",
    };
  }

  return {
    allowed: true,
    willConsumeTrialRun: true,
    isTrialFollowUp: false,
    effectiveTrialRunsUsed: effectiveUsed,
    quota: {
      tier: doc.tier,
      used: effectiveUsed,
      limit: FREE_TRIAL_SCRIPT_LIMIT,
      remaining,
      resetAtEpochMs: null,
      trialRunsUsed: effectiveUsed,
      consumedTrialRun: false,
      trialRunNumber: null,
    },
  };
}

/**
 * Commits quota usage atomically ONLY AFTER a successful Gemini response.
 * - Never called on Gemini failure, so errors never burn a Pro trial run.
 * - Re-checks the cap of 5 inside the Firestore transaction so concurrent calls cannot exceed 5.
 * - Updates both per-user `trialRunsUsed` and per-device `trialDevices/{deviceHash}`.
 */
export function commitSuccessfulScriptQuota(params: {
  uid: string;
  current: Partial<EntitlementDoc> | undefined;
  deviceDoc?: Partial<DeviceTrialDoc> | null;
  hasDeviceHash: boolean;
  trialScriptDoc?: Partial<TrialScriptDoc> | null;
  sceneKey?: string | null;
  action: ScriptActionKind;
  nowMs: number;
}): CommitQuotaResult {
  const doc = normalizeEntitlementDoc(params.current, params.nowMs);

  // Paid Pro monthly pool
  if (doc.tier === "STUDIO") {
    const isResetDue = doc.studioResetAtEpochMs <= 0 || doc.studioResetAtEpochMs <= params.nowMs;
    const usedBefore = isResetDue ? 0 : doc.studioMonthlyUsed;
    const resetAt = isResetDue ? params.nowMs + MONTHLY_WINDOW_MS : doc.studioResetAtEpochMs;

    if (usedBefore >= STUDIO_MONTHLY_SCRIPT_LIMIT) {
      return {
        allowed: false,
        nextDoc: { ...doc, studioMonthlyUsed: usedBefore, studioResetAtEpochMs: resetAt },
        nextDeviceDoc: null,
        nextTrialScriptDoc: null,
        quota: {
          tier: "STUDIO",
          used: usedBefore,
          limit: STUDIO_MONTHLY_SCRIPT_LIMIT,
          remaining: 0,
          resetAtEpochMs: resetAt,
          trialRunsUsed: doc.trialRunsUsed,
          consumedTrialRun: false,
          trialRunNumber: null,
        },
        countedAgainst: "NONE",
      };
    }

    const usedAfter = usedBefore + 1;
    return {
      allowed: true,
      nextDoc: {
        ...doc,
        studioMonthlyUsed: usedAfter,
        studioResetAtEpochMs: resetAt,
        updatedAtEpochMs: params.nowMs,
      },
      nextDeviceDoc: null,
      nextTrialScriptDoc: null,
      quota: {
        tier: "STUDIO",
        used: usedAfter,
        limit: STUDIO_MONTHLY_SCRIPT_LIMIT,
        remaining: Math.max(0, STUDIO_MONTHLY_SCRIPT_LIMIT - usedAfter),
        resetAtEpochMs: resetAt,
        trialRunsUsed: doc.trialRunsUsed,
        consumedTrialRun: false,
        trialRunNumber: null,
      },
      countedAgainst: "STUDIO_MONTHLY",
    };
  }

  // Free trial user
  const effectiveBefore = computeEffectiveTrialRunsUsed(doc, params.deviceDoc);
  const hasRegisteredTrialScript = Boolean(
    params.trialScriptDoc && typeof params.trialScriptDoc.sceneKey === "string",
  );

  // Follow-up rewrites & 3 opening hooks on a trial script NEVER consume another run.
  if (isTrialFollowUpAction(params.action)) {
    const syncedUserDoc: EntitlementDoc = {
      ...doc,
      trialRunsUsed: effectiveBefore,
      freeTrialUsed: effectiveBefore,
      updatedAtEpochMs: params.nowMs,
    };

    if (hasRegisteredTrialScript && params.trialScriptDoc) {
      const followUpsBefore = Math.max(0, Math.floor(params.trialScriptDoc.followUpsUsed ?? 0));
      if (followUpsBefore >= MAX_TRIAL_FOLLOWUPS_PER_SCRIPT) {
        return {
          allowed: false,
          nextDoc: syncedUserDoc,
          nextDeviceDoc: null,
          nextTrialScriptDoc: null,
          quota: {
            tier: doc.tier,
            used: effectiveBefore,
            limit: FREE_TRIAL_SCRIPT_LIMIT,
            remaining: Math.max(0, FREE_TRIAL_SCRIPT_LIMIT - effectiveBefore),
            resetAtEpochMs: null,
            trialRunsUsed: effectiveBefore,
            consumedTrialRun: false,
            trialRunNumber: null,
          },
          countedAgainst: "NONE",
        };
      }
      const nextScriptDoc: TrialScriptDoc = {
        sceneKey: params.trialScriptDoc.sceneKey ?? params.sceneKey ?? "",
        trialRunNumber: params.trialScriptDoc.trialRunNumber ?? Math.max(1, effectiveBefore),
        followUpsUsed: followUpsBefore + 1,
        createdAtEpochMs: params.trialScriptDoc.createdAtEpochMs ?? params.nowMs,
        updatedAtEpochMs: params.nowMs,
      };
      return {
        allowed: true,
        nextDoc: syncedUserDoc,
        nextDeviceDoc: null,
        nextTrialScriptDoc: nextScriptDoc,
        quota: {
          tier: doc.tier,
          used: effectiveBefore,
          limit: FREE_TRIAL_SCRIPT_LIMIT,
          remaining: Math.max(0, FREE_TRIAL_SCRIPT_LIMIT - effectiveBefore),
          resetAtEpochMs: null,
          trialRunsUsed: effectiveBefore,
          consumedTrialRun: false,
          trialRunNumber: null,
        },
        countedAgainst: "TRIAL_FOLLOWUP",
      };
    }

    if (effectiveBefore < FREE_TRIAL_SCRIPT_LIMIT) {
      return {
        allowed: true,
        nextDoc: syncedUserDoc,
        nextDeviceDoc: null,
        nextTrialScriptDoc: null,
        quota: {
          tier: doc.tier,
          used: effectiveBefore,
          limit: FREE_TRIAL_SCRIPT_LIMIT,
          remaining: Math.max(0, FREE_TRIAL_SCRIPT_LIMIT - effectiveBefore),
          resetAtEpochMs: null,
          trialRunsUsed: effectiveBefore,
          consumedTrialRun: false,
          trialRunNumber: null,
        },
        countedAgainst: "TRIAL_FOLLOWUP",
      };
    }

    return {
      allowed: false,
      nextDoc: syncedUserDoc,
      nextDeviceDoc: null,
      nextTrialScriptDoc: null,
      quota: {
        tier: doc.tier,
        used: effectiveBefore,
        limit: FREE_TRIAL_SCRIPT_LIMIT,
        remaining: 0,
        resetAtEpochMs: null,
        trialRunsUsed: effectiveBefore,
        consumedTrialRun: false,
        trialRunNumber: null,
      },
      countedAgainst: "NONE",
    };
  }

  // New trial script generation: enforce hard cap at 5 across user + device.
  if (effectiveBefore >= FREE_TRIAL_SCRIPT_LIMIT) {
    return {
      allowed: false,
      nextDoc: {
        ...doc,
        trialRunsUsed: effectiveBefore,
        freeTrialUsed: effectiveBefore,
        updatedAtEpochMs: params.nowMs,
      },
      nextDeviceDoc: params.hasDeviceHash
        ? {
            trialRunsUsed: effectiveBefore,
            lastUid: params.uid,
            updatedAtEpochMs: params.nowMs,
          }
        : null,
      nextTrialScriptDoc: null,
      quota: {
        tier: doc.tier,
        used: effectiveBefore,
        limit: FREE_TRIAL_SCRIPT_LIMIT,
        remaining: 0,
        resetAtEpochMs: null,
        trialRunsUsed: effectiveBefore,
        consumedTrialRun: false,
        trialRunNumber: null,
      },
      countedAgainst: "NONE",
    };
  }

  const usedAfter = Math.min(FREE_TRIAL_SCRIPT_LIMIT, effectiveBefore + 1);
  const nextDoc: EntitlementDoc = {
    ...doc,
    trialRunsUsed: usedAfter,
    freeTrialUsed: usedAfter,
    updatedAtEpochMs: params.nowMs,
  };
  const nextDeviceDoc: DeviceTrialDoc | null = params.hasDeviceHash
    ? {
        trialRunsUsed: usedAfter,
        lastUid: params.uid,
        updatedAtEpochMs: params.nowMs,
      }
    : null;
  const trimmedSceneKey = params.sceneKey?.trim() ?? "";
  const nextTrialScriptDoc: TrialScriptDoc | null = trimmedSceneKey
    ? {
        sceneKey: trimmedSceneKey,
        trialRunNumber: usedAfter,
        followUpsUsed: 0,
        createdAtEpochMs: params.nowMs,
        updatedAtEpochMs: params.nowMs,
      }
    : null;

  return {
    allowed: true,
    nextDoc,
    nextDeviceDoc,
    nextTrialScriptDoc,
    quota: {
      tier: doc.tier,
      used: usedAfter,
      limit: FREE_TRIAL_SCRIPT_LIMIT,
      remaining: Math.max(0, FREE_TRIAL_SCRIPT_LIMIT - usedAfter),
      resetAtEpochMs: null,
      trialRunsUsed: usedAfter,
      consumedTrialRun: true,
      trialRunNumber: usedAfter,
    },
    countedAgainst: "FREE_TRIAL",
  };
}

/**
 * Legacy helper kept for backward compatibility (delegates to commitSuccessfulScriptQuota).
 */
export function reserveScriptQuota(
  current: EntitlementDoc,
  nowMs: number,
): QuotaReservationResult {
  const res = commitSuccessfulScriptQuota({
    uid: "legacy",
    current,
    hasDeviceHash: false,
    action: "GENERATE_FROM_IDEA",
    nowMs,
  });
  return {
    allowed: res.allowed,
    nextDoc: res.nextDoc,
    quota: res.quota,
    countedAgainst:
      res.countedAgainst === "FREE_TRIAL" || res.countedAgainst === "STUDIO_MONTHLY"
        ? res.countedAgainst
        : "NONE",
  };
}

function buildCurrentQuotaSnapshot(doc: EntitlementDoc, nowMs: number): QuotaResponse {
  if (doc.tier === "STUDIO") {
    const isResetDue = doc.studioResetAtEpochMs <= 0 || doc.studioResetAtEpochMs <= nowMs;
    const used = isResetDue ? 0 : doc.studioMonthlyUsed;
    const resetAt = isResetDue ? nowMs + MONTHLY_WINDOW_MS : doc.studioResetAtEpochMs;
    return {
      tier: "STUDIO",
      used,
      limit: STUDIO_MONTHLY_SCRIPT_LIMIT,
      remaining: Math.max(0, STUDIO_MONTHLY_SCRIPT_LIMIT - used),
      resetAtEpochMs: resetAt,
      trialRunsUsed: doc.trialRunsUsed,
    };
  }
  return {
    tier: doc.tier,
    used: doc.trialRunsUsed,
    limit: FREE_TRIAL_SCRIPT_LIMIT,
    remaining: Math.max(0, FREE_TRIAL_SCRIPT_LIMIT - doc.trialRunsUsed),
    resetAtEpochMs: null,
    trialRunsUsed: doc.trialRunsUsed,
  };
}

/**
 * Reserves/commits quota for a single-shot targeted AI edit (`REVISE_SCRIPT` with 1 target shot)
 * for paid Pro accounts:
 * - Edits 1..10 per scene: FREE (0 credits).
 * - Edit 11 (and every 5th edit thereafter: 16, 21, ...): charges 1 script credit and
 *   unlocks a 5-edit bundle (edits 11..15, 16..20, ...).
 */
export function reserveSingleShotEditQuota(
  currentEntitlement: EntitlementDoc,
  currentSceneShotEdit: Partial<SceneShotEditDoc> | undefined,
  sceneKey: string,
  nowMs: number,
): SingleShotQuotaReservationResult {
  const doc = normalizeEntitlementDoc(currentEntitlement, nowMs);
  const usedBefore = Math.max(0, Math.floor(currentSceneShotEdit?.shotEditsUsed ?? 0));

  const isWithinFreeAllowance = usedBefore < FREE_SHOT_EDITS_PER_SCENE;
  const paidOffsetBefore = usedBefore - FREE_SHOT_EDITS_PER_SCENE;
  const needsNewPaidBundle =
    !isWithinFreeAllowance && paidOffsetBefore % PAID_SHOT_EDITS_PER_CREDIT === 0;

  let nextDoc = doc;
  let quota = buildCurrentQuotaSnapshot(doc, nowMs);
  let countedAgainst: "FREE_TRIAL" | "STUDIO_MONTHLY" | "NONE" = "NONE";

  if (needsNewPaidBundle) {
    const creditRes = reserveScriptQuota(doc, nowMs);
    if (!creditRes.allowed) {
      return {
        allowed: false,
        nextDoc: creditRes.nextDoc,
        quota: creditRes.quota,
        countedAgainst: "NONE",
        nextSceneShotEditDoc: {
          shotEditsUsed: usedBefore,
          updatedAtEpochMs: nowMs,
        },
        shotEditAllowance: {
          sceneKey,
          used: usedBefore,
          freeLimit: FREE_SHOT_EDITS_PER_SCENE,
          freeRemaining: 0,
          paidBundleSize: PAID_SHOT_EDITS_PER_CREDIT,
          paidBundleRemaining: 0,
          chargedCreditThisRequest: false,
        },
        chargedCredit: false,
      };
    }
    nextDoc = creditRes.nextDoc;
    quota = creditRes.quota;
    countedAgainst = creditRes.countedAgainst;
  }

  const usedAfter = usedBefore + 1;
  const freeRemaining = Math.max(0, FREE_SHOT_EDITS_PER_SCENE - usedAfter);
  let paidBundleRemaining = 0;
  if (usedAfter > FREE_SHOT_EDITS_PER_SCENE) {
    const usedInBundle =
      ((usedAfter - FREE_SHOT_EDITS_PER_SCENE - 1) % PAID_SHOT_EDITS_PER_CREDIT) + 1;
    paidBundleRemaining = PAID_SHOT_EDITS_PER_CREDIT - usedInBundle;
  }

  return {
    allowed: true,
    nextDoc,
    quota,
    countedAgainst,
    nextSceneShotEditDoc: {
      shotEditsUsed: usedAfter,
      updatedAtEpochMs: nowMs,
    },
    shotEditAllowance: {
      sceneKey,
      used: usedAfter,
      freeLimit: FREE_SHOT_EDITS_PER_SCENE,
      freeRemaining,
      paidBundleSize: PAID_SHOT_EDITS_PER_CREDIT,
      paidBundleRemaining,
      chargedCreditThisRequest: needsNewPaidBundle,
    },
    chargedCredit: needsNewPaidBundle,
  };
}
