import { google } from "googleapis";
import { SubscriptionTier } from "./quota";
import { subscriptionStateGrantsAccess } from "./billingState";

export const ANDROID_PACKAGE_NAME = "com.uppergrades.videocrew";
export const STUDIO_SUBSCRIPTION_IDS = new Set([
  "videocrew_pro_monthly",
  "videocrew_pro_annual",
]);
export const PRO_UNLOCK_PRODUCT_ID = "videocrew_pro_unlock";

export interface PlayVerificationResult {
  isValid: boolean;
  tier: SubscriptionTier;
  productId: string | null;
  expiryEpochMs: number | null;
  subscriptionState?: string;
  /** Token this purchase replaced (upgrade/downgrade/resubscribe); its access must end. */
  linkedPurchaseToken: string | null;
  /** The account id the app attached at purchase time (the Firebase uid). */
  obfuscatedAccountId: string | null;
}

/**
 * Verifies a Google Play subscription or one-time purchase token via the
 * Google Play Developer API (androidpublisher v3). Throws if the API call fails,
 * e.g. when the service account has not been granted access in Play Console.
 *
 * Uses Application Default Credentials (the Cloud Functions service account).
 * Grant that service account "View financial data" + "Manage orders and subscriptions"
 * in Google Play Console → Users & permissions.
 */
export async function verifyGooglePlayPurchase(
  purchaseToken: string,
  productId?: string | null,
  nowMs: number = Date.now(),
): Promise<PlayVerificationResult> {
  const auth = new google.auth.GoogleAuth({
    scopes: ["https://www.googleapis.com/auth/androidpublisher"],
  });
  const publisher = google.androidpublisher({ version: "v3", auth });

  // One-time Pro unlock. purchaseState: 0 purchased, 1 canceled/refunded, 2 pending.
  if (productId === PRO_UNLOCK_PRODUCT_ID) {
    const res = await publisher.purchases.products.get({
      packageName: ANDROID_PACKAGE_NAME,
      productId,
      token: purchaseToken,
    });
    const purchased = res.data.purchaseState === 0;
    return {
      isValid: purchased,
      tier: purchased ? "PRO" : "FREE",
      productId,
      expiryEpochMs: null,
      linkedPurchaseToken: null,
      obfuscatedAccountId: res.data.obfuscatedExternalAccountId ?? null,
    };
  }

  // Subscriptions (monthly and annual Studio SKUs).
  const subRes = await publisher.purchases.subscriptionsv2.get({
    packageName: ANDROID_PACKAGE_NAME,
    token: purchaseToken,
  });

  const subState = subRes.data.subscriptionState ?? "SUBSCRIPTION_STATE_UNSPECIFIED";
  // Pick the Studio line item that runs longest.
  let resolvedProductId: string | null = null;
  let expiryEpochMs: number | null = null;
  for (const item of subRes.data.lineItems ?? []) {
    if (!item.productId || !STUDIO_SUBSCRIPTION_IDS.has(item.productId)) continue;
    const exp = item.expiryTime ? Date.parse(item.expiryTime) : NaN;
    const expMs = Number.isFinite(exp) ? exp : null;
    if (resolvedProductId === null || (expMs ?? 0) > (expiryEpochMs ?? 0)) {
      resolvedProductId = item.productId;
      expiryEpochMs = expMs;
    }
  }

  const active =
    resolvedProductId !== null && subscriptionStateGrantsAccess(subState, expiryEpochMs, nowMs);

  return {
    isValid: active,
    tier: active ? "STUDIO" : "FREE",
    productId: resolvedProductId ?? productId ?? null,
    expiryEpochMs,
    subscriptionState: subState,
    linkedPurchaseToken: subRes.data.linkedPurchaseToken ?? null,
    obfuscatedAccountId:
      subRes.data.externalAccountIdentifiers?.obfuscatedExternalAccountId ?? null,
  };
}
