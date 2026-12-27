import * as crypto from "node:crypto";
import * as admin from "firebase-admin";
import { getFirestore } from "firebase-admin/firestore";
import { onRequest } from "firebase-functions/v2/https";
import { onMessagePublished } from "firebase-functions/v2/pubsub";
import { defineSecret } from "firebase-functions/params";
import { logger } from "firebase-functions";
import {
  checkScriptQuotaEligibility,
  commitSuccessfulScriptQuota,
  DeviceTrialDoc,
  EntitlementDoc,
  MONTHLY_WINDOW_MS,
  normalizeDeviceHash,
  normalizeEntitlementDoc,
  QuotaResponse,
  reserveSingleShotEditQuota,
  SceneShotEditDoc,
  ShotEditAllowanceResponse,
  TrialScriptDoc,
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
import {
  ANDROID_PACKAGE_NAME,
  PlayVerificationResult,
  verifyGooglePlayPurchase,
} from "./playBilling";
import {
  classifyRtdn,
  normalizeReviewCode,
  PlayPurchaseRecord,
  resolveEntitlementFromRecords,
  REVIEW_ACCESS_PRODUCT_ID,
  REVIEW_CODE_MIN_LENGTH,
  reviewAccessRecord,
  RtdnPayload,
} from "./billingState";

const app = admin.initializeApp();
const db = getFirestore(app, process.env.FIRESTORE_DATABASE_ID || "videocrewdb");

// Stored securely in Google Cloud Secret Manager:
// npx -y firebase-tools@latest functions:secrets:set GEMINI_API_KEY
const geminiApiKey = defineSecret("GEMINI_API_KEY");

// Code given to Google Play's reviewers so they can open Pro without paying:
// npx -y firebase-tools@latest functions:secrets:set REVIEW_ACCESS_CODE
const reviewAccessCode = defineSecret("REVIEW_ACCESS_CODE");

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

function hashSceneKey(sceneKey: string): string {
  return crypto.createHash("sha256").update(sceneKey).digest("hex").slice(0, 32);
}

function entitlementDocRef(uid: string) {
  return db.collection("users").doc(uid).collection("entitlement").doc("current");
}

function deviceTrialDocRef(deviceHash: string) {
  return db.collection("trialDevices").doc(deviceHash);
}

function trialScriptDocRef(uid: string, sceneKey: string) {
  return db.collection("users").doc(uid).collection("trialScripts").doc(hashSceneKey(sceneKey));
}

function sceneShotEditDocRef(uid: string, sceneKey: string) {
  return db.collection("users").doc(uid).collection("sceneShotEdits").doc(hashSceneKey(sceneKey));
}

async function authenticateRequest(
  req: { header(name: string): string | undefined },
  options: { requireAppCheck?: boolean } = {},
): Promise<{ uid: string }> {
  // 1. Verify Firebase App Check (Play Integrity / App Attest) when enforced
  const enforceAppCheck =
    (options.requireAppCheck ?? true) && process.env.ALLOW_UNVERIFIED_APP_CHECK !== "true";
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

function purchaseRecordsCol(uid: string) {
  return db.collection("users").doc(uid).collection("playPurchases");
}

function tokenMappingRef(tokenHash: string) {
  return db.collection("playPurchaseTokens").doc(tokenHash);
}

/** Builds the entitlement doc from the user's purchase records (best active one wins). */
function entitlementFromRecords(
  currentRaw: Partial<EntitlementDoc> | undefined,
  records: PlayPurchaseRecord[],
  nowMs: number,
): EntitlementDoc {
  const current = normalizeEntitlementDoc(currentRaw, nowMs);
  const resolved = resolveEntitlementFromRecords(records, nowMs);
  return {
    ...current,
    tier: resolved.tier,
    activeProductId: resolved.activeProductId,
    subscriptionExpiryEpochMs: resolved.subscriptionExpiryEpochMs,
    studioResetAtEpochMs:
      resolved.tier === "STUDIO" && current.studioResetAtEpochMs <= nowMs
        ? nowMs + MONTHLY_WINDOW_MS
        : current.studioResetAtEpochMs,
    updatedAtEpochMs: nowMs,
  };
}

/**
 * Verifies a Play purchase token with Google and stores it against [uid]:
 * - one record per token under users/{uid}/playPurchases, so a lapsed subscription
 *   never cancels a separate one-time unlock (the best active purchase wins);
 * - a token that was bound to another uid (e.g. after a reinstall gave a new anonymous
 *   account) moves to [uid], and the old account loses it;
 * - the token an upgrade/downgrade replaced (linkedPurchaseToken) is marked SUPERSEDED.
 * Throws if Google Play can't verify it.
 */
async function syncPlayToken(
  uid: string,
  purchaseToken: string,
  productId?: string | null,
  preVerified?: PlayVerificationResult,
): Promise<PlayVerificationResult> {
  const token = purchaseToken.trim();
  const verification = preVerified ?? (await verifyGooglePlayPurchase(token, productId));
  const nowMs = Date.now();
  const tokenHash = hashPurchaseToken(token);
  const linkedHash = verification.linkedPurchaseToken
    ? hashPurchaseToken(verification.linkedPurchaseToken)
    : null;

  if (verification.obfuscatedAccountId && verification.obfuscatedAccountId !== uid) {
    logger.info("Play purchase was made from another app account; rebinding to caller", {
      tokenHash: tokenHash.slice(0, 12),
    });
  }

  await db.runTransaction(async (tx) => {
    // ---- reads ----
    const mappingSnap = await tx.get(tokenMappingRef(tokenHash));
    const previousUid = mappingSnap.data()?.uid as string | undefined;
    const linkedSnap = linkedHash ? await tx.get(tokenMappingRef(linkedHash)) : null;
    const linkedUid = linkedSnap?.data()?.uid as string | undefined;

    const uids = new Set<string>([uid]);
    if (previousUid) uids.add(previousUid);
    if (linkedUid) uids.add(linkedUid);

    const records = new Map<string, Map<string, PlayPurchaseRecord>>();
    const entitlements = new Map<string, Partial<EntitlementDoc> | undefined>();
    for (const u of uids) {
      const snap = await tx.get(purchaseRecordsCol(u));
      records.set(u, new Map(snap.docs.map((d) => [d.id, d.data() as PlayPurchaseRecord])));
      entitlements.set(u, (await tx.get(entitlementDocRef(u))).data() as Partial<EntitlementDoc>);
    }

    // ---- in-memory changes ----
    const changed = new Set<string>([uid]);
    if (previousUid && previousUid !== uid) {
      records.get(previousUid)!.delete(tokenHash);
      tx.delete(purchaseRecordsCol(previousUid).doc(tokenHash));
      changed.add(previousUid);
    }
    const record: PlayPurchaseRecord = {
      productId: verification.productId,
      tier: verification.tier,
      state: verification.isValid ? "ACTIVE" : "INACTIVE",
      expiryEpochMs: verification.expiryEpochMs,
      updatedAtEpochMs: nowMs,
    };
    records.get(uid)!.set(tokenHash, record);
    tx.set(purchaseRecordsCol(uid).doc(tokenHash), record);

    if (linkedHash && linkedUid) {
      const old = records.get(linkedUid)!.get(linkedHash);
      if (old) {
        const superseded: PlayPurchaseRecord = { ...old, state: "SUPERSEDED", updatedAtEpochMs: nowMs };
        records.get(linkedUid)!.set(linkedHash, superseded);
        tx.set(purchaseRecordsCol(linkedUid).doc(linkedHash), superseded);
        changed.add(linkedUid);
      }
    }

    // ---- entitlement writes ----
    for (const u of changed) {
      const doc = entitlementFromRecords(entitlements.get(u), [...records.get(u)!.values()], nowMs);
      tx.set(entitlementDocRef(u), doc, { merge: true });
    }
    tx.set(
      tokenMappingRef(tokenHash),
      { uid, productId: verification.productId, tier: verification.tier, updatedAtEpochMs: nowMs },
      { merge: true },
    );
  });

  return verification;
}

/** Ends access for a refunded / charged-back purchase (RTDN voidedPurchaseNotification). */
async function revokePlayToken(purchaseToken: string): Promise<boolean> {
  const tokenHash = hashPurchaseToken(purchaseToken.trim());
  const nowMs = Date.now();
  return db.runTransaction(async (tx) => {
    const mappingSnap = await tx.get(tokenMappingRef(tokenHash));
    const uid = mappingSnap.data()?.uid as string | undefined;
    if (!uid) return false;
    const snap = await tx.get(purchaseRecordsCol(uid));
    const entSnap = await tx.get(entitlementDocRef(uid));
    const recs = new Map(snap.docs.map((d) => [d.id, d.data() as PlayPurchaseRecord]));
    const old = recs.get(tokenHash);
    const revoked: PlayPurchaseRecord = {
      productId: old?.productId ?? null,
      tier: old?.tier ?? "FREE",
      state: "REVOKED",
      expiryEpochMs: old?.expiryEpochMs ?? null,
      updatedAtEpochMs: nowMs,
    };
    recs.set(tokenHash, revoked);
    tx.set(purchaseRecordsCol(uid).doc(tokenHash), revoked);
    tx.set(
      entitlementDocRef(uid),
      entitlementFromRecords(entSnap.data() as Partial<EntitlementDoc>, [...recs.values()], nowMs),
      { merge: true },
    );
    tx.set(tokenMappingRef(tokenHash), { tier: "FREE", revoked: true, updatedAtEpochMs: nowMs }, { merge: true });
    return true;
  });
}

/**
 * HTTPS Managed Cloud AI Script Proxy (`POST /generateScript`).
 *
 * Cross-platform contract (Android & future iOS/watchOS):
 * - Auth: `Authorization: Bearer <Firebase ID Token>` + `X-Firebase-AppCheck`
 *   (Play Integrity on Android; App Attest on iOS — verified identically by Admin SDK).
 * - Abuse protection: tracks `trialRunsUsed` on both `users/{uid}/entitlement/current` and
 *   `trialDevices/{deviceHash}` so reinstalling or creating new accounts on the same device
 *   does not reset the 5-run lifetime Pro trial.
 * - Decrements ONLY after Gemini succeeds (never on failure). Follow-up rewrites and 3 opening
 *   hooks on a trial script do not consume another run.
 */
export const generateScript = onRequest(
  {
    region: "europe-west2",
    secrets: [geminiApiKey],
    timeoutSeconds: 60,
    memory: "256MiB",
    maxInstances: 5,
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
      const deviceHash = normalizeDeviceHash(body.deviceHash);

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
        // A failed check must not block the free trial, but it is logged as an error
        // so a missing Play Console permission is visible.
        try {
          await syncPlayToken(
            uid,
            body.purchaseToken,
            typeof body.productId === "string" ? body.productId : undefined,
          );
        } catch (err) {
          logger.error("Play purchase verification failed during generateScript", {
            uid,
            err: String(err),
          });
        }
      }

      // 1. Pre-flight eligibility check BEFORE calling Gemini (zero counter mutation).
      //    If Gemini fails, nothing was decremented.
      const preflightNowMs = Date.now();
      const userSnap = await entitlementDocRef(uid).get();
      const currentEntitlement = normalizeEntitlementDoc(
        userSnap.data() as Partial<EntitlementDoc> | undefined,
        preflightNowMs,
      );
      const deviceSnap = deviceHash ? await deviceTrialDocRef(deviceHash).get() : null;
      const deviceDoc = deviceSnap?.data() as Partial<DeviceTrialDoc> | undefined;
      const trialScriptSnap =
        sceneQuotaKey && currentEntitlement.tier !== "STUDIO"
          ? await trialScriptDocRef(uid, sceneQuotaKey).get()
          : null;
      const trialScriptDoc = trialScriptSnap?.data() as Partial<TrialScriptDoc> | undefined;

      let preflightAllowed = true;
      let preflightQuota: QuotaResponse;
      let preflightShotEditAllowance: ShotEditAllowanceResponse | null = null;

      if (currentEntitlement.tier === "STUDIO" && isSingleShotEdit && sceneQuotaKey) {
        const shotSnap = await sceneShotEditDocRef(uid, sceneQuotaKey).get();
        const dryRun = reserveSingleShotEditQuota(
          currentEntitlement,
          shotSnap.data() as Partial<SceneShotEditDoc> | undefined,
          sceneQuotaKey,
          preflightNowMs,
        );
        preflightAllowed = dryRun.allowed;
        preflightQuota = dryRun.quota;
        preflightShotEditAllowance = dryRun.shotEditAllowance;
      } else {
        const eligibility = checkScriptQuotaEligibility({
          current: currentEntitlement,
          deviceDoc,
          trialScriptDoc,
          action,
          nowMs: preflightNowMs,
        });
        preflightAllowed = eligibility.allowed;
        preflightQuota = eligibility.quota;

        // If device history already exceeded this account's local count, sync the account doc.
        if (
          !eligibility.allowed &&
          currentEntitlement.tier !== "STUDIO" &&
          eligibility.effectiveTrialRunsUsed > currentEntitlement.trialRunsUsed
        ) {
          await entitlementDocRef(uid).set(
            {
              trialRunsUsed: eligibility.effectiveTrialRunsUsed,
              freeTrialUsed: eligibility.effectiveTrialRunsUsed,
              updatedAtEpochMs: preflightNowMs,
            },
            { merge: true },
          );
        }
      }

      if (!preflightAllowed) {
        res.status(402).json({
          code: "QUOTA_EXCEEDED",
          message:
            preflightQuota.tier === "STUDIO"
              ? "You've reached your monthly Pro AI script limit (200/month). It resets automatically next cycle."
              : "You've used all 5 Pro trial scripts on this account or device. Upgrade to VideoCrew Pro for 200 scripts/month.",
          quota: preflightQuota,
          ...(preflightShotEditAllowance ? { shotEditAllowance: preflightShotEditAllowance } : {}),
        });
        return;
      }

      // 2. Call Gemini using server-side secret key. On failure, return 503 with ZERO deduction.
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
        logger.error("Gemini upstream failed; no trial run or quota deducted", {
          uid,
          action,
          isSingleShotEdit,
          err: String(upstreamErr),
        });
        res.status(503).json({
          code: "UPSTREAM_AI_UNAVAILABLE",
          message: "Cloud AI is temporarily busy. Your script run was not deducted — please try again.",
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

      // 3. Commit quota atomically ONLY AFTER Gemini succeeded (enforcing hard cap at 5 across
      //    user + device even under concurrent requests).
      const commitNowMs = Date.now();
      let shotEditAllowance: ShotEditAllowanceResponse | null = null;
      let finalQuota: QuotaResponse = preflightQuota;
      let commitAllowed = true;
      let countedAgainst = "NONE";

      await db.runTransaction(async (tx) => {
        const userRef = entitlementDocRef(uid);
        const txUserSnap = await tx.get(userRef);
        const txCurrent = normalizeEntitlementDoc(
          txUserSnap.data() as Partial<EntitlementDoc> | undefined,
          commitNowMs,
        );

        if (txCurrent.tier === "STUDIO" && isSingleShotEdit && sceneQuotaKey) {
          const shotRef = sceneShotEditDocRef(uid, sceneQuotaKey);
          const txShotSnap = await tx.get(shotRef);
          const shotRes = reserveSingleShotEditQuota(
            txCurrent,
            txShotSnap.data() as Partial<SceneShotEditDoc> | undefined,
            sceneQuotaKey,
            commitNowMs,
          );
          commitAllowed = shotRes.allowed;
          finalQuota = shotRes.quota;
          shotEditAllowance = shotRes.shotEditAllowance;
          countedAgainst = shotRes.countedAgainst;
          if (shotRes.allowed) {
            if (shotRes.chargedCredit) {
              tx.set(userRef, shotRes.nextDoc, { merge: true });
            }
            tx.set(shotRef, shotRes.nextSceneShotEditDoc, { merge: true });
          }
          return;
        }

        const txDeviceRef = deviceHash ? deviceTrialDocRef(deviceHash) : null;
        const txDeviceSnap = txDeviceRef ? await tx.get(txDeviceRef) : null;
        const txTrialScriptRef =
          sceneQuotaKey && txCurrent.tier !== "STUDIO"
            ? trialScriptDocRef(uid, sceneQuotaKey)
            : null;
        const txTrialScriptSnap = txTrialScriptRef ? await tx.get(txTrialScriptRef) : null;

        const commitRes = commitSuccessfulScriptQuota({
          uid,
          current: txCurrent,
          deviceDoc: txDeviceSnap?.data() as Partial<DeviceTrialDoc> | undefined,
          hasDeviceHash: Boolean(txDeviceRef),
          trialScriptDoc: txTrialScriptSnap?.data() as Partial<TrialScriptDoc> | undefined,
          sceneKey: sceneQuotaKey ?? null,
          action,
          nowMs: commitNowMs,
        });

        commitAllowed = commitRes.allowed;
        finalQuota = commitRes.quota;
        countedAgainst = commitRes.countedAgainst;

        if (commitRes.allowed) {
          tx.set(userRef, commitRes.nextDoc, { merge: true });
          if (txDeviceRef && commitRes.nextDeviceDoc) {
            tx.set(txDeviceRef, commitRes.nextDeviceDoc, { merge: true });
          }
          if (txTrialScriptRef && commitRes.nextTrialScriptDoc) {
            tx.set(txTrialScriptRef, commitRes.nextTrialScriptDoc, { merge: true });
          }
        }
      });

      if (!commitAllowed) {
        res.status(402).json({
          code: "QUOTA_EXCEEDED",
          message:
            finalQuota.tier === "STUDIO"
              ? "You've reached your monthly Pro AI script limit (200/month). It resets automatically next cycle."
              : "You've used all 5 Pro trial scripts on this account or device. Upgrade to VideoCrew Pro for 200 scripts/month.",
          quota: finalQuota,
          ...(shotEditAllowance ? { shotEditAllowance } : {}),
        });
        return;
      }

      // Log token usage so real per-action costs can be monitored in Cloud Logs
      logger.info("generateScript completed", {
        uid,
        action,
        isSingleShotEdit,
        modelUsed,
        countedAgainst,
        trialRunsUsed: finalQuota.trialRunsUsed ?? null,
        consumedTrialRun: finalQuota.consumedTrialRun ?? false,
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
        quota: finalQuota,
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
    maxInstances: 5,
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

      try {
        await syncPlayToken(uid, purchaseToken, productId);
      } catch (err) {
        logger.error("Play purchase verification failed", { uid, err: String(err) });
        throw new HttpError(
          502,
          "PLAY_VERIFY_FAILED",
          "Google Play could not verify this purchase right now. Try again later.",
        );
      }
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
 * Gives an app-store reviewer time-limited Pro (`POST /redeemReviewCode`).
 *
 * App Check is not required here: review devices can fail Play Integrity, and the secret
 * code is what grants access. The grant is stored like a purchase, so later Play syncs keep it.
 */
export const redeemReviewCode = onRequest(
  {
    region: "europe-west2",
    timeoutSeconds: 30,
    memory: "256MiB",
    maxInstances: 2,
    secrets: [reviewAccessCode],
  },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ code: "METHOD_NOT_ALLOWED", message: "Use POST." });
      return;
    }
    try {
      const { uid } = await authenticateRequest(req, { requireAppCheck: false });
      const expected = normalizeReviewCode(reviewAccessCode.value());
      if (expected.length < REVIEW_CODE_MIN_LENGTH) {
        logger.error("REVIEW_ACCESS_CODE is missing or too short", { length: expected.length });
        throw new HttpError(503, "REVIEW_CODE_NOT_SET", "Review access isn't set up.");
      }
      const given = normalizeReviewCode((req.body ?? {}).code);
      const digest = (s: string) => crypto.createHash("sha256").update(s).digest();
      if (!crypto.timingSafeEqual(digest(given), digest(expected))) {
        throw new HttpError(403, "INVALID_CODE", "That code isn't right.");
      }

      const nowMs = Date.now();
      const record = reviewAccessRecord(nowMs);
      const recordId = REVIEW_ACCESS_PRODUCT_ID;
      await db.runTransaction(async (tx) => {
        const snap = await tx.get(purchaseRecordsCol(uid));
        const current = (await tx.get(entitlementDocRef(uid))).data() as Partial<EntitlementDoc>;
        const others = snap.docs
          .filter((d) => d.id !== recordId)
          .map((d) => d.data() as PlayPurchaseRecord);
        tx.set(purchaseRecordsCol(uid).doc(recordId), record);
        tx.set(entitlementDocRef(uid), entitlementFromRecords(current, [...others, record], nowMs), {
          merge: true,
        });
      });
      logger.info("Review access granted", { uid });
      res.status(200).json({ expiresAtEpochMs: record.expiryEpochMs });
    } catch (err) {
      if (err instanceof HttpError) {
        res.status(err.statusCode).json({ code: err.code, message: err.message });
        return;
      }
      logger.error("redeemReviewCode failed", { err: String(err) });
      res.status(500).json({ code: "INTERNAL_ERROR", message: "Couldn't check the code." });
    }
  },
);

/**
 * Pub/Sub listener for Google Play Real-Time Developer Notifications (RTDN).
 * Keeps renewals, grace periods, cancellations, expirations, upgrades, one-time
 * purchases and refunds synced in Firestore.
 */
export const playRtdnWebhook = onMessagePublished(
  {
    topic: "play-billing-rtdn",
    region: "europe-west2",
    maxInstances: 5,
  },
  async (event) => {
    const rawData = event.data.message.data;
    if (!rawData) return;

    let payload: RtdnPayload;
    try {
      payload = JSON.parse(Buffer.from(rawData, "base64").toString("utf8")) as RtdnPayload;
    } catch {
      logger.warn("RTDN message was not valid JSON");
      return;
    }

    const action = classifyRtdn(payload, ANDROID_PACKAGE_NAME);
    try {
      switch (action.kind) {
        case "TEST":
          logger.info("RTDN test notification received");
          return;
        case "IGNORE":
          logger.info("RTDN ignored", { reason: action.reason });
          return;
        case "REVOKE": {
          const found = await revokePlayToken(action.purchaseToken);
          logger.info("RTDN voided purchase", { mapped: found });
          return;
        }
        case "SYNC": {
          const tokenHash = hashPurchaseToken(action.purchaseToken);
          const mapped = (await tokenMappingRef(tokenHash).get()).data()?.uid as string | undefined;
          if (mapped) {
            await syncPlayToken(mapped, action.purchaseToken, action.productId);
            return;
          }
          // Not seen yet (e.g. the app was offline after buying): the app attaches the
          // user's uid as the obfuscated account id, so Google tells us who bought it.
          const verification = await verifyGooglePlayPurchase(action.purchaseToken, action.productId);
          if (verification.obfuscatedAccountId) {
            await syncPlayToken(
              verification.obfuscatedAccountId,
              action.purchaseToken,
              action.productId,
              verification,
            );
          } else {
            logger.info("RTDN for unmapped purchase token without account id");
          }
          return;
        }
      }
    } catch (err) {
      logger.error("RTDN processing failed", { kind: action.kind, err: String(err) });
    }
  },
);
