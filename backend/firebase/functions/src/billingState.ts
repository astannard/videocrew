import { SubscriptionTier } from "./quota";

/**
 * Pure (Firestore-free) helpers for turning Google Play purchase states into a
 * user's entitlement. Kept separate so they can be unit-tested without the Play API.
 */

export type PurchaseRecordState = "ACTIVE" | "INACTIVE" | "REVOKED" | "SUPERSEDED";

/** One Play purchase token's latest known state, stored at users/{uid}/playPurchases/{tokenHash}. */
export interface PlayPurchaseRecord {
  productId: string | null;
  tier: SubscriptionTier;
  state: PurchaseRecordState;
  expiryEpochMs: number | null;
  updatedAtEpochMs: number;
}

const TIER_RANK: Record<SubscriptionTier, number> = { FREE: 0, PRO: 1, STUDIO: 2 };

export interface ResolvedEntitlement {
  tier: SubscriptionTier;
  activeProductId: string | null;
  subscriptionExpiryEpochMs: number | null;
}

/**
 * The user's tier is the best of all their purchases that are still active, so an
 * expiring subscription never wipes out a separately bought one-time unlock.
 */
export function resolveEntitlementFromRecords(
  records: PlayPurchaseRecord[],
  nowMs: number,
): ResolvedEntitlement {
  let best: PlayPurchaseRecord | null = null;
  for (const r of records) {
    if (r.state !== "ACTIVE" || r.tier === "FREE") continue;
    if (r.expiryEpochMs !== null && r.expiryEpochMs <= nowMs) continue;
    if (
      best === null ||
      TIER_RANK[r.tier] > TIER_RANK[best.tier] ||
      (r.tier === best.tier && (r.expiryEpochMs ?? Infinity) > (best.expiryEpochMs ?? Infinity))
    ) {
      best = r;
    }
  }
  if (!best) return { tier: "FREE", activeProductId: null, subscriptionExpiryEpochMs: null };
  return {
    tier: best.tier,
    activeProductId: best.productId,
    subscriptionExpiryEpochMs: best.expiryEpochMs,
  };
}

/**
 * Whether a subscriptionsv2 state still grants access. A CANCELED subscription has only
 * stopped auto-renewing: the user keeps access until the paid period's expiry.
 */
export function subscriptionStateGrantsAccess(
  state: string,
  expiryEpochMs: number | null,
  nowMs: number,
): boolean {
  switch (state) {
    case "SUBSCRIPTION_STATE_ACTIVE":
    case "SUBSCRIPTION_STATE_IN_GRACE_PERIOD":
      return true;
    case "SUBSCRIPTION_STATE_CANCELED":
      return expiryEpochMs !== null && expiryEpochMs > nowMs;
    default:
      // ON_HOLD, PAUSED, EXPIRED, PENDING, PENDING_PURCHASE_CANCELED, UNSPECIFIED
      return false;
  }
}

/** Product id recorded for app-store review access; never a real Play product. */
export const REVIEW_ACCESS_PRODUCT_ID = "review_access";
export const REVIEW_ACCESS_WINDOW_MS = 30 * 24 * 60 * 60 * 1000;
/** A shorter configured code is refused, because the endpoint has no attempt limit. */
export const REVIEW_CODE_MIN_LENGTH = 16;

/** Drops spaces and dashes and ignores case, so a code can be typed in groups. */
export function normalizeReviewCode(raw: unknown): string {
  return typeof raw === "string" ? raw.slice(0, 200).replace(/[\s-]/g, "").toUpperCase() : "";
}

/** Time-limited Pro access for someone who entered the review code. */
export function reviewAccessRecord(nowMs: number): PlayPurchaseRecord {
  return {
    productId: REVIEW_ACCESS_PRODUCT_ID,
    tier: "STUDIO",
    state: "ACTIVE",
    expiryEpochMs: nowMs + REVIEW_ACCESS_WINDOW_MS,
    updatedAtEpochMs: nowMs,
  };
}

/** Real-time developer notification payload (the parts we use). */
export interface RtdnPayload {
  packageName?: string;
  testNotification?: { version?: string };
  subscriptionNotification?: { purchaseToken?: string; subscriptionId?: string; notificationType?: number };
  oneTimeProductNotification?: { purchaseToken?: string; sku?: string; notificationType?: number };
  voidedPurchaseNotification?: { purchaseToken?: string; orderId?: string; productType?: number };
}

export type RtdnAction =
  | { kind: "TEST" }
  | { kind: "SYNC"; purchaseToken: string; productId: string | null }
  | { kind: "REVOKE"; purchaseToken: string }
  | { kind: "IGNORE"; reason: string };

/** Decides what an RTDN message asks us to do. */
export function classifyRtdn(payload: RtdnPayload, expectedPackage: string): RtdnAction {
  if (payload.packageName && payload.packageName !== expectedPackage) {
    return { kind: "IGNORE", reason: "other package" };
  }
  if (payload.testNotification) return { kind: "TEST" };
  const voided = payload.voidedPurchaseNotification;
  if (voided?.purchaseToken) return { kind: "REVOKE", purchaseToken: voided.purchaseToken };
  const sub = payload.subscriptionNotification;
  if (sub?.purchaseToken) {
    return { kind: "SYNC", purchaseToken: sub.purchaseToken, productId: sub.subscriptionId ?? null };
  }
  const oneTime = payload.oneTimeProductNotification;
  if (oneTime?.purchaseToken) {
    return { kind: "SYNC", purchaseToken: oneTime.purchaseToken, productId: oneTime.sku ?? null };
  }
  return { kind: "IGNORE", reason: "no purchase token" };
}
