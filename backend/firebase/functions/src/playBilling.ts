import { google } from "googleapis";
import { SubscriptionTier } from "./quota";

export const ANDROID_PACKAGE_NAME = "com.uppergrades.videoprodpro";
export const STUDIO_SUBSCRIPTION_IDS = new Set([
  "videoprodpro_studio_monthly",
  "videoprodpro_studio_annual",
]);
export const PRO_UNLOCK_PRODUCT_ID = "videoprodpro_pro_unlock";

export interface PlayVerificationResult {
  isValid: boolean;
  tier: SubscriptionTier;
  productId: string | null;
  expiryEpochMs: number | null;
  subscriptionState?: string;
}

/**
 * Verifies a Google Play subscription or one-time purchase token via the
 * Google Play Developer API (androidpublisher v3).
 *
 * Uses Application Default Credentials (the Firebase Cloud Functions service account).
 * Grant that service account "View financial data" + "Manage orders and subscriptions"
 * in Google Play Console → Users & permissions.
 */
export async function verifyGooglePlayPurchase(
  purchaseToken: string,
  productId?: string | null,
): Promise<PlayVerificationResult> {
  const auth = new google.auth.GoogleAuth({
    scopes: ["https://www.googleapis.com/auth/androidpublisher"],
  });
  const publisher = google.androidpublisher({ version: "v3", auth });

  // One-time Pro unlock verification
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
      productId: purchased ? productId : null,
      expiryEpochMs: null,
    };
  }

  // Subscription v2 verification (works for both monthly and annual Studio SKUs)
  const subRes = await publisher.purchases.subscriptionsv2.get({
    packageName: ANDROID_PACKAGE_NAME,
    token: purchaseToken,
  });

  const subState = subRes.data.subscriptionState ?? "SUBSCRIPTION_STATE_UNSPECIFIED";
  const lineItems = subRes.data.lineItems ?? [];
  const activeLineItem = lineItems[0];
  const resolvedProductId = activeLineItem?.productId ?? productId ?? null;
  const expiryEpochMs = activeLineItem?.expiryTime
    ? Date.parse(activeLineItem.expiryTime)
    : null;

  const isActive =
    subState === "SUBSCRIPTION_STATE_ACTIVE" ||
    subState === "SUBSCRIPTION_STATE_IN_GRACE_PERIOD";

  const isStudioSku =
    resolvedProductId !== null && STUDIO_SUBSCRIPTION_IDS.has(resolvedProductId);

  return {
    isValid: isActive && isStudioSku,
    tier: isActive && isStudioSku ? "STUDIO" : "FREE",
    productId: isActive && isStudioSku ? resolvedProductId : null,
    expiryEpochMs: Number.isFinite(expiryEpochMs) ? expiryEpochMs : null,
    subscriptionState: subState,
  };
}
