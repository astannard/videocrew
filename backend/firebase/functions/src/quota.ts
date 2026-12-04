export type SubscriptionTier = "FREE" | "PRO" | "STUDIO";

export const FREE_TRIAL_SCRIPT_LIMIT = 5;
export const STUDIO_MONTHLY_SCRIPT_LIMIT = 200;
export const FREE_SHOT_EDITS_PER_SCENE = 10;
export const PAID_SHOT_EDITS_PER_CREDIT = 5;
export const MONTHLY_WINDOW_MS = 30 * 24 * 60 * 60 * 1000;

export interface EntitlementDoc {
  tier: SubscriptionTier;
  activeProductId?: string | null;
  freeTrialUsed: number;
  studioMonthlyUsed: number;
  studioResetAtEpochMs: number;
  subscriptionExpiryEpochMs?: number | null;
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

export function defaultEntitlementDoc(nowMs: number): EntitlementDoc {
  return {
    tier: "FREE",
    activeProductId: null,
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

  // Automatically downgrade expired Studio subscriptions if expiry timestamp has passed.
  if (
    tier === "STUDIO" &&
    typeof raw.subscriptionExpiryEpochMs === "number" &&
    raw.subscriptionExpiryEpochMs > 0 &&
    raw.subscriptionExpiryEpochMs < nowMs
  ) {
    tier = "FREE";
  }

  return {
    tier,
    activeProductId: raw.activeProductId ?? null,
    freeTrialUsed: Math.max(0, Math.floor(raw.freeTrialUsed ?? 0)),
    studioMonthlyUsed: Math.max(0, Math.floor(raw.studioMonthlyUsed ?? 0)),
    studioResetAtEpochMs: Math.max(0, Math.floor(raw.studioResetAtEpochMs ?? 0)),
    subscriptionExpiryEpochMs: raw.subscriptionExpiryEpochMs ?? null,
    updatedAtEpochMs: raw.updatedAtEpochMs ?? nowMs,
  };
}

/**
 * Evaluates and reserves 1 script credit atomically.
 * Call [refundQuotaReservation] if the upstream Gemini call fails transiently.
 */
export function reserveScriptQuota(
  current: EntitlementDoc,
  nowMs: number,
): QuotaReservationResult {
  const doc = normalizeEntitlementDoc(current, nowMs);

  if (doc.tier === "STUDIO") {
    const isResetDue = doc.studioResetAtEpochMs <= 0 || doc.studioResetAtEpochMs <= nowMs;
    const usedBefore = isResetDue ? 0 : doc.studioMonthlyUsed;
    const resetAt = isResetDue ? nowMs + MONTHLY_WINDOW_MS : doc.studioResetAtEpochMs;

    if (usedBefore >= STUDIO_MONTHLY_SCRIPT_LIMIT) {
      return {
        allowed: false,
        nextDoc: { ...doc, studioMonthlyUsed: usedBefore, studioResetAtEpochMs: resetAt },
        quota: {
          tier: "STUDIO",
          used: usedBefore,
          limit: STUDIO_MONTHLY_SCRIPT_LIMIT,
          remaining: 0,
          resetAtEpochMs: resetAt,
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
        updatedAtEpochMs: nowMs,
      },
      quota: {
        tier: "STUDIO",
        used: usedAfter,
        limit: STUDIO_MONTHLY_SCRIPT_LIMIT,
        remaining: Math.max(0, STUDIO_MONTHLY_SCRIPT_LIMIT - usedAfter),
        resetAtEpochMs: resetAt,
      },
      countedAgainst: "STUDIO_MONTHLY",
    };
  }

  // FREE or PRO tier: 5 lifetime zero-setup trial scripts.
  if (doc.freeTrialUsed >= FREE_TRIAL_SCRIPT_LIMIT) {
    return {
      allowed: false,
      nextDoc: doc,
      quota: {
        tier: doc.tier,
        used: doc.freeTrialUsed,
        limit: FREE_TRIAL_SCRIPT_LIMIT,
        remaining: 0,
        resetAtEpochMs: null,
      },
      countedAgainst: "NONE",
    };
  }

  const usedAfter = doc.freeTrialUsed + 1;
  return {
    allowed: true,
    nextDoc: {
      ...doc,
      freeTrialUsed: usedAfter,
      updatedAtEpochMs: nowMs,
    },
    quota: {
      tier: doc.tier,
      used: usedAfter,
      limit: FREE_TRIAL_SCRIPT_LIMIT,
      remaining: Math.max(0, FREE_TRIAL_SCRIPT_LIMIT - usedAfter),
      resetAtEpochMs: null,
    },
    countedAgainst: "FREE_TRIAL",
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
    };
  }
  return {
    tier: doc.tier,
    used: doc.freeTrialUsed,
    limit: FREE_TRIAL_SCRIPT_LIMIT,
    remaining: Math.max(0, FREE_TRIAL_SCRIPT_LIMIT - doc.freeTrialUsed),
    resetAtEpochMs: null,
  };
}

/**
 * Reserves quota for a single-shot targeted AI edit (`REVISE_SCRIPT` with 1 target shot).
 *
 * Pricing rule:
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
