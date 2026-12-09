import * as crypto from "node:crypto";
import * as admin from "firebase-admin";
import { onRequest } from "firebase-functions/v2/https";
import { onMessagePublished } from "firebase-functions/v2/pubsub";
import { defineSecret } from "firebase-functions/params";
import { logger } from "firebase-functions";
import {
  EntitlementDoc,
  MONTHLY_WINDOW_MS,
  normalizeEntitlementDoc,
  reserveScriptQuota,
  reserveSingleShotEditQuota,
  SceneShotEditDoc,
  ShotEditAllowanceResponse,
} from "./quota";
import {
  AiScriptAction,
  AiTone,
  callGeminiRepairWithFallback,
  callGeminiWithFallback,
  extractTitleFromVpml,
  GeminiUsageMetadata,
  parseHooks,
  ScriptGenerationRequest,
  spliceEditedShotIntoVpml,
} from "./vpmlPrompt";
import {
  checkVpmlTransitionVariety,
  TransitionCheckResult,
} from "./transitionVariety";
import { verifyGooglePlayPurchase } from "./playBilling";

admin.initializeApp();
const db = admin.firestore();

// Stored securely in Google Cloud Secret Manager:
// npx -y firebase-tools@latest functions:secrets:set GEMINI_API_KEY
const geminiApiKey = defineSecret("GEMINI_API_KEY");

const VALID_ACTIONS = new Set<AiScriptAction>([
  "GENERATE_FROM_IDEA",
  "AUTO_DIRECT_SHOTS",
  "GENERATE_HOOKS",
  "TIGHTEN_TO_DURATION",
  "POLISH_DELIVERY",
  "REVISE_SCRIPT",
]);

const VALID_TONES = new Set<AiTone>([
  "WARM_CONFIDENT",
  "ENERGETIC_SHORT",
  "CALM_EXPLAINER",
  "STORYTELLING",
]);

function hashPurchaseToken(token: string): string {
  return crypto.createHash("sha256").update(token).digest("hex");
}

function entitlementDocRef(uid: string) {
  return db.collection("users").doc(uid).collection("entitlement").doc("current");
}

function sceneShotEditDocRef(uid: string, sceneKey: string) {
  const keyHash = crypto.createHash("sha256").update(sceneKey).digest("hex").slice(0, 32);
  return db.collection("users").doc(uid).collection("sceneShotEdits").doc(keyHash);
}

async function authenticateRequest(req: {
  header(name: string): string | undefined;
}): Promise<{ uid: string }> {
  // 1. Verify Firebase App Check (Play Integrity) when enforced
  const enforceAppCheck = process.env.ALLOW_UNVERIFIED_APP_CHECK !== "true";
  const appCheckToken = req.header("X-Firebase-AppCheck");
  if (enforceAppCheck) {
    if (!appCheckToken) {
      throw new HttpError(401, "APP_CHECK_MISSING", "Missing Firebase App Check token.");
    }
    try {
      await admin.appCheck().verifyToken(appCheckToken);
    } catch {
      throw new HttpError(401, "APP_CHECK_INVALID", "Invalid Firebase App Check token.");
    }
  }

  // 2. Verify Firebase Auth Bearer ID token
  const authHeader = req.header("Authorization") ?? "";
  const match = authHeader.match(/^Bearer\s+(.+)$/i);
  if (!match) {
    throw new HttpError(401, "AUTH_MISSING", "Missing Firebase Auth Bearer token.");
  }
  try {
    const decoded = await admin.auth().verifyIdToken(match[1].trim());
    return { uid: decoded.uid };
  } catch {
    throw new HttpError(401, "AUTH_INVALID", "Invalid or expired Firebase Auth token.");
  }
}

class HttpError extends Error {
  constructor(
    public readonly statusCode: number,
    public readonly code: string,
    message: string,
  ) {
    super(message);
  }
}

async function syncPlayTokenIfPresent(
  uid: string,
  purchaseToken?: string,
  productId?: string,
): Promise<void> {
  if (!purchaseToken || purchaseToken.trim().length < 10) return;

  try {
    const verification = await verifyGooglePlayPurchase(purchaseToken.trim(), productId);
    const nowMs = Date.now();
    const tokenHash = hashPurchaseToken(purchaseToken.trim());

    await db.runTransaction(async (tx) => {
      const ref = entitlementDocRef(uid);
      const snap = await tx.get(ref);
      const current = normalizeEntitlementDoc(snap.data() as Partial<EntitlementDoc>, nowMs);

      const nextDoc: EntitlementDoc = {
        ...current,
        tier: verification.tier,
        activeProductId: verification.productId,
        subscriptionExpiryEpochMs: verification.expiryEpochMs,
        studioResetAtEpochMs:
          verification.tier === "STUDIO" && current.studioResetAtEpochMs <= nowMs
            ? nowMs + MONTHLY_WINDOW_MS
            : current.studioResetAtEpochMs,
        updatedAtEpochMs: nowMs,
      };
      tx.set(ref, nextDoc, { merge: true });
      tx.set(
        db.collection("playPurchaseTokens").doc(tokenHash),
        {
          uid,
          productId: verification.productId,
          tier: verification.tier,
          updatedAtEpochMs: nowMs,
        },
        { merge: true },
      );
    });
  } catch (err) {
    // Log but do not fail free-trial requests if Play Developer API permissions aren't granted yet.
    logger.warn("Play purchase verification skipped/failed", { uid, err: String(err) });
  }
}

/**
 * HTTPS Managed Cloud AI Script Proxy (`POST /generateScript`).
 *
 * Cross-platform contract (Android & future iOS/watchOS):
 * - Auth: `Authorization: Bearer <Firebase ID Token>` + `X-Firebase-AppCheck`
 *   (Play Integrity on Android; App Attest on iOS — verified identically by Admin SDK).
 * - Request JSON accepts optional `platform: "android" | "ios"` and store-specific receipt fields
 *   (`purchaseToken` on Android; future `appStoreTransactionId` on iOS).
 * - Enforces per-user Firestore quotas (5 free / 200 Studio monthly), then invokes Gemini
 *   using the server-side Secret Manager API key.
 */
export const generateScript = onRequest(
  {
    region: "europe-west2",
    secrets: [geminiApiKey],
    timeoutSeconds: 60,
    memory: "256MiB",
    maxInstances: 20,
  },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ code: "METHOD_NOT_ALLOWED", message: "Use POST." });
      return;
    }

    try {
      const { uid } = await authenticateRequest(req);
      const body = (req.body ?? {}) as Record<string, unknown>;

      const action = String(body.action ?? "GENERATE_FROM_IDEA") as AiScriptAction;
      if (!VALID_ACTIONS.has(action)) {
        throw new HttpError(400, "INVALID_ACTION", `Unsupported action: ${action}`);
      }
      const toneRaw = String(body.tone ?? "WARM_CONFIDENT") as AiTone;
      const tone: AiTone = VALID_TONES.has(toneRaw) ? toneRaw : "WARM_CONFIDENT";

      const topicOrTitle = String(body.topicOrTitle ?? "").trim().slice(0, 300);
      const notesOrScript = String(body.notesOrScript ?? "").trim().slice(0, 12000);
      const editInstruction =
        typeof body.editInstruction === "string"
          ? body.editInstruction.trim().slice(0, 500)
          : undefined;
      const targetShotIds = Array.isArray(body.targetShotIds)
        ? body.targetShotIds
            .map((id) => String(id ?? "").trim())
            .filter((id) => id.length > 0 && id.length <= 24)
            .slice(0, 12)
        : undefined;
      const sceneQuotaKey =
        typeof body.sceneQuotaKey === "string"
          ? body.sceneQuotaKey.trim().slice(0, 120)
          : undefined;
      const voiceName =
        typeof body.voiceName === "string"
          ? body.voiceName.trim().slice(0, 60) || undefined
          : undefined;
      const voiceInstructions =
        typeof body.voiceInstructions === "string"
          ? body.voiceInstructions.trim().slice(0, 600) || undefined
          : undefined;

      if (!topicOrTitle && !notesOrScript) {
        throw new HttpError(400, "EMPTY_INPUT", "Provide a topic or script notes.");
      }
      if (action === "REVISE_SCRIPT" && !editInstruction) {
        throw new HttpError(400, "EMPTY_EDIT_INSTRUCTION", "Provide an edit instruction.");
      }

      const scriptReq: ScriptGenerationRequest = {
        action,
        topicOrTitle,
        notesOrScript,
        targetDurationSec: Number(body.targetDurationSec ?? 45),
        tone,
        targetWpm: Number(body.targetWpm ?? 140),
        targetSecondsPerCut: Number(body.targetSecondsPerCut ?? 4.0),
        editInstruction,
        targetShotIds,
        sceneQuotaKey,
        voiceName,
        voiceInstructions,
      };

      const isSingleShotEdit =
        action === "REVISE_SCRIPT" &&
        (targetShotIds?.length ?? 0) === 1 &&
        Boolean(sceneQuotaKey && sceneQuotaKey.length > 0);
      const isMultiShotSpliceEdit = isSingleShotEdit && notesOrScript.includes("<shot");

      // Optionally refresh subscription status from attached Play purchase token
      if (typeof body.purchaseToken === "string" && body.purchaseToken.trim().length > 0) {
        await syncPlayTokenIfPresent(
          uid,
          body.purchaseToken,
          typeof body.productId === "string" ? body.productId : undefined,
        );
      }

      // Atomically check & reserve quota in Firestore:
      // - Full scripts & whole-scene edits: 1 script credit
      // - Single-shot edits: free for edits 1..10 per scene, then 1 credit per 5-edit pack
      const nowMs = Date.now();
      let shotEditAllowance: ShotEditAllowanceResponse | null = null;
      let chargedCredit = true;

      const reservation = await db.runTransaction(async (tx) => {
        const ref = entitlementDocRef(uid);
        const snap = await tx.get(ref);
        const current = normalizeEntitlementDoc(snap.data() as Partial<EntitlementDoc>, nowMs);

        if (isSingleShotEdit && sceneQuotaKey) {
          const shotEditRef = sceneShotEditDocRef(uid, sceneQuotaKey);
          const shotSnap = await tx.get(shotEditRef);
          const shotRes = reserveSingleShotEditQuota(
            current,
            shotSnap.data() as Partial<SceneShotEditDoc> | undefined,
            sceneQuotaKey,
            nowMs,
          );
          if (shotRes.allowed) {
            if (shotRes.chargedCredit) {
              tx.set(ref, shotRes.nextDoc, { merge: true });
            }
            tx.set(shotEditRef, shotRes.nextSceneShotEditDoc, { merge: true });
          }
          shotEditAllowance = shotRes.shotEditAllowance;
          chargedCredit = shotRes.chargedCredit;
          return shotRes;
        }

        const result = reserveScriptQuota(current, nowMs);
        if (result.allowed) {
          tx.set(ref, result.nextDoc, { merge: true });
        }
        chargedCredit = result.allowed;
        return result;
      });

      if (!reservation.allowed) {
        res.status(402).json({
          code: "QUOTA_EXCEEDED",
          message:
            reservation.quota.tier === "STUDIO"
              ? "You've reached your monthly Studio AI script limit (200/month). It resets automatically next cycle."
              : "You've used all 5 free Cloud AI scripts. Upgrade to Prod Pro Studio for 200 scripts/month.",
          quota: reservation.quota,
          ...(shotEditAllowance ? { shotEditAllowance } : {}),
        });
        return;
      }

      // Call Gemini using server-side secret key; refund quota/shot-edit on upstream failure.
      let rawText: string;
      let modelUsed: string;
      let usage: GeminiUsageMetadata | undefined;
      let apiKey: string;
      try {
        apiKey = geminiApiKey.value().trim();
        if (!apiKey) {
          throw new Error("Server GEMINI_API_KEY secret is not configured.");
        }
        const geminiRes = await callGeminiWithFallback(apiKey, scriptReq);
        rawText = geminiRes.rawText;
        modelUsed = geminiRes.modelUsed;
        usage = geminiRes.usage;
      } catch (upstreamErr) {
        logger.error("Gemini upstream failed; refunding quota", {
          uid,
          action,
          isSingleShotEdit,
          chargedCredit,
          err: String(upstreamErr),
        });
        await db.runTransaction(async (tx) => {
          if (chargedCredit) {
            const ref = entitlementDocRef(uid);
            const snap = await tx.get(ref);
            const current = normalizeEntitlementDoc(
              snap.data() as Partial<EntitlementDoc>,
              Date.now(),
            );
            if (reservation.countedAgainst === "STUDIO_MONTHLY") {
              current.studioMonthlyUsed = Math.max(0, current.studioMonthlyUsed - 1);
            } else if (reservation.countedAgainst === "FREE_TRIAL") {
              current.freeTrialUsed = Math.max(0, current.freeTrialUsed - 1);
            }
            tx.set(ref, current, { merge: true });
          }
          if (isSingleShotEdit && sceneQuotaKey) {
            const shotEditRef = sceneShotEditDocRef(uid, sceneQuotaKey);
            const shotSnap = await tx.get(shotEditRef);
            const usedNow = Number(shotSnap.data()?.shotEditsUsed ?? 0);
            if (usedNow > 0) {
              tx.set(
                shotEditRef,
                { shotEditsUsed: usedNow - 1, updatedAtEpochMs: Date.now() },
                { merge: true },
              );
            }
          }
        });
        res.status(503).json({
          code: "UPSTREAM_AI_UNAVAILABLE",
          message: "Cloud AI is temporarily busy. Your script credit was not deducted — please try again.",
        });
        return;
      }

      // Splice surgical single-shot edit cleanly back into the original multi-shot VPML
      if (isMultiShotSpliceEdit && targetShotIds && targetShotIds.length === 1) {
        rawText = spliceEditedShotIntoVpml(notesOrScript, targetShotIds[0], rawText);
      }

      // Server-side transition variety check + at most 1 repair attempt (zero extra quota charge;
      // enforces identical quality for both Android and future iOS clients).
      let transitionCheck: TransitionCheckResult | null = null;
      let varietyRepaired = false;
      const shouldCheckVariety =
        action === "GENERATE_FROM_IDEA" ||
        action === "AUTO_DIRECT_SHOTS" ||
        (action === "REVISE_SCRIPT" && rawText.includes("<shot"));
      if (shouldCheckVariety) {
        transitionCheck = checkVpmlTransitionVariety(rawText, tone, scriptReq.targetWpm);
        if (!transitionCheck.isPassing && !isSingleShotEdit) {
          try {
            const repairedRes = await callGeminiRepairWithFallback(
              apiKey,
              rawText,
              transitionCheck.violations,
            );
            if (repairedRes.rawText.includes("<shot")) {
              const repairedCheck = checkVpmlTransitionVariety(
                repairedRes.rawText,
                tone,
                scriptReq.targetWpm,
              );
              if (
                repairedCheck.isPassing ||
                repairedCheck.violations.length < transitionCheck.violations.length
              ) {
                rawText = repairedRes.rawText;
                transitionCheck = repairedCheck;
                varietyRepaired = true;
              }
            }
          } catch (repairErr) {
            logger.warn("Server-side transition variety repair skipped/failed", {
              uid,
              err: String(repairErr),
            });
          }
        }
      }

      // Log token usage so real per-action costs can be monitored in Cloud Logs
      logger.info("generateScript completed", {
        uid,
        action,
        isSingleShotEdit,
        modelUsed,
        chargedCredit,
        varietyRepaired,
        promptTokens: usage?.promptTokens ?? null,
        outputTokens: usage?.outputTokens ?? null,
        totalTokens: usage?.totalTokens ?? null,
      });

      const fallbackTitle = topicOrTitle || "AI Script";
      const hooks = action === "GENERATE_HOOKS" ? parseHooks(rawText) : [];
      const suggestedTitle =
        action === "GENERATE_HOOKS" ? fallbackTitle : extractTitleFromVpml(rawText, fallbackTitle);

      res.status(200).json({
        vpmlScript: rawText,
        suggestedTitle,
        hooks,
        modelUsed,
        quota: reservation.quota,
        ...(shotEditAllowance ? { shotEditAllowance } : {}),
        ...(transitionCheck
          ? {
              transitionVariety: {
                isPassing: transitionCheck.isPassing,
                repairedByServer: varietyRepaired,
                counts: transitionCheck.counts,
              },
            }
          : {}),
      });
    } catch (err) {
      if (err instanceof HttpError) {
        res.status(err.statusCode).json({ code: err.code, message: err.message });
        return;
      }
      logger.error("Unhandled generateScript error", { err: String(err) });
      res.status(500).json({
        code: "INTERNAL_ERROR",
        message: "Unexpected error generating script.",
      });
    }
  },
);

/**
 * Explicit Google Play receipt verification endpoint (`POST /verifyPlaySubscription`).
 */
export const verifyPlaySubscription = onRequest(
  {
    region: "europe-west2",
    timeoutSeconds: 30,
    memory: "256MiB",
  },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ code: "METHOD_NOT_ALLOWED", message: "Use POST." });
      return;
    }

    try {
      const { uid } = await authenticateRequest(req);
      const body = (req.body ?? {}) as Record<string, unknown>;
      const purchaseToken = String(body.purchaseToken ?? "").trim();
      const productId = typeof body.productId === "string" ? body.productId.trim() : undefined;

      if (purchaseToken.length < 10) {
        throw new HttpError(400, "INVALID_TOKEN", "Missing or invalid purchaseToken.");
      }

      await syncPlayTokenIfPresent(uid, purchaseToken, productId);
      const snap = await entitlementDocRef(uid).get();
      const doc = normalizeEntitlementDoc(snap.data() as Partial<EntitlementDoc>, Date.now());
      res.status(200).json({ entitlement: doc });
    } catch (err) {
      if (err instanceof HttpError) {
        res.status(err.statusCode).json({ code: err.code, message: err.message });
        return;
      }
      logger.error("verifyPlaySubscription failed", { err: String(err) });
      res.status(500).json({ code: "INTERNAL_ERROR", message: "Failed to verify purchase." });
    }
  },
);

/**
 * Pub/Sub listener for Google Play Real-Time Developer Notifications (RTDN).
 * Keeps renewals, grace periods, cancellations, and expirations synced in Firestore.
 */
export const playRtdnWebhook = onMessagePublished(
  {
    topic: "play-billing-rtdn",
    region: "europe-west2",
  },
  async (event) => {
    const rawData = event.data.message.data;
    if (!rawData) return;

    const decoded = JSON.parse(Buffer.from(rawData, "base64").toString("utf8")) as {
      subscriptionNotification?: {
        purchaseToken?: string;
        subscriptionId?: string;
        notificationType?: number;
      };
    };

    const subNotif = decoded.subscriptionNotification;
    if (!subNotif?.purchaseToken) return;

    const tokenHash = hashPurchaseToken(subNotif.purchaseToken);
    const mappingSnap = await db.collection("playPurchaseTokens").doc(tokenHash).get();
    const uid = mappingSnap.data()?.uid as string | undefined;
    if (!uid) {
      logger.info("RTDN received for unmapped purchase token", {
        notificationType: subNotif.notificationType,
      });
      return;
    }

    await syncPlayTokenIfPresent(uid, subNotif.purchaseToken, subNotif.subscriptionId);
  },
);
