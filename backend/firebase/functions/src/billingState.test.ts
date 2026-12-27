import { describe, it } from "node:test";
import * as assert from "node:assert/strict";
import {
  classifyRtdn,
  normalizeReviewCode,
  PlayPurchaseRecord,
  resolveEntitlementFromRecords,
  REVIEW_ACCESS_WINDOW_MS,
  reviewAccessRecord,
  subscriptionStateGrantsAccess,
} from "./billingState";

const now = 1_700_000_000_000;
const day = 24 * 60 * 60 * 1000;

function rec(p: Partial<PlayPurchaseRecord>): PlayPurchaseRecord {
  return { productId: "x", tier: "FREE", state: "ACTIVE", expiryEpochMs: null, updatedAtEpochMs: now, ...p };
}

describe("review access", () => {
  it("normalises typed codes and rejects non-strings", () => {
    assert.equal(normalizeReviewCode(" abcd-efgh 1234 "), "ABCDEFGH1234");
    assert.equal(normalizeReviewCode(undefined), "");
  });

  it("grants Pro until the window ends", () => {
    const r = reviewAccessRecord(now);
    assert.equal(resolveEntitlementFromRecords([r], now).tier, "STUDIO");
    assert.equal(resolveEntitlementFromRecords([r], now + REVIEW_ACCESS_WINDOW_MS).tier, "FREE");
  });
});

describe("entitlement from purchase records", () => {
  it("is FREE with no purchases", () => {
    assert.equal(resolveEntitlementFromRecords([], now).tier, "FREE");
  });

  it("keeps a one-time Pro unlock when a Studio subscription lapses", () => {
    const r = resolveEntitlementFromRecords(
      [
        rec({ productId: "videocrew_pro_monthly", tier: "STUDIO", state: "INACTIVE", expiryEpochMs: now - day }),
        rec({ productId: "videocrew_pro_unlock", tier: "PRO" }),
      ],
      now,
    );
    assert.equal(r.tier, "PRO");
    assert.equal(r.activeProductId, "videocrew_pro_unlock");
  });

  it("prefers an active Studio subscription over a Pro unlock", () => {
    const r = resolveEntitlementFromRecords(
      [
        rec({ productId: "videocrew_pro_unlock", tier: "PRO" }),
        rec({ productId: "videocrew_pro_annual", tier: "STUDIO", expiryEpochMs: now + 300 * day }),
      ],
      now,
    );
    assert.equal(r.tier, "STUDIO");
    assert.equal(r.subscriptionExpiryEpochMs, now + 300 * day);
  });

  it("ignores expired, superseded and refunded purchases", () => {
    const r = resolveEntitlementFromRecords(
      [
        rec({ tier: "STUDIO", expiryEpochMs: now - 1 }),
        rec({ tier: "STUDIO", state: "SUPERSEDED", expiryEpochMs: now + day }),
        rec({ tier: "PRO", state: "REVOKED" }),
      ],
      now,
    );
    assert.equal(r.tier, "FREE");
  });
});

describe("subscription states", () => {
  it("a cancelled subscription keeps access until the paid period ends", () => {
    assert.equal(subscriptionStateGrantsAccess("SUBSCRIPTION_STATE_CANCELED", now + day, now), true);
    assert.equal(subscriptionStateGrantsAccess("SUBSCRIPTION_STATE_CANCELED", now - day, now), false);
  });

  it("on hold, paused and expired lose access; grace period keeps it", () => {
    assert.equal(subscriptionStateGrantsAccess("SUBSCRIPTION_STATE_ON_HOLD", now + day, now), false);
    assert.equal(subscriptionStateGrantsAccess("SUBSCRIPTION_STATE_PAUSED", now + day, now), false);
    assert.equal(subscriptionStateGrantsAccess("SUBSCRIPTION_STATE_EXPIRED", null, now), false);
    assert.equal(subscriptionStateGrantsAccess("SUBSCRIPTION_STATE_IN_GRACE_PERIOD", now - day, now), true);
  });
});

describe("RTDN classification", () => {
  const pkg = "com.uppergrades.videocrew";
  it("handles test, refund, subscription and one-time notifications", () => {
    assert.deepEqual(classifyRtdn({ packageName: pkg, testNotification: {} }, pkg), { kind: "TEST" });
    assert.deepEqual(
      classifyRtdn({ packageName: pkg, voidedPurchaseNotification: { purchaseToken: "t1" } }, pkg),
      { kind: "REVOKE", purchaseToken: "t1" },
    );
    assert.deepEqual(
      classifyRtdn({ packageName: pkg, subscriptionNotification: { purchaseToken: "t2", subscriptionId: "videocrew_pro_annual" } }, pkg),
      { kind: "SYNC", purchaseToken: "t2", productId: "videocrew_pro_annual" },
    );
    assert.deepEqual(
      classifyRtdn({ packageName: pkg, oneTimeProductNotification: { purchaseToken: "t3", sku: "videocrew_pro_unlock" } }, pkg),
      { kind: "SYNC", purchaseToken: "t3", productId: "videocrew_pro_unlock" },
    );
  });
  it("ignores other packages", () => {
    assert.equal(classifyRtdn({ packageName: "other", testNotification: {} }, pkg).kind, "IGNORE");
  });
});
