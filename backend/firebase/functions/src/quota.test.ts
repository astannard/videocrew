import { describe, it } from "node:test";
import * as assert from "node:assert/strict";
import {
  checkScriptQuotaEligibility,
  commitSuccessfulScriptQuota,
  defaultEntitlementDoc,
  DeviceTrialDoc,
  EntitlementDoc,
  FREE_TRIAL_SCRIPT_LIMIT,
  normalizeDeviceHash,
  TrialScriptDoc,
} from "./quota";

describe("Pro trial allowance & device abuse protection", () => {
  const now = 1_700_000_000_000;

  it("pre-flight check never mutates counters so upstream failures do not decrement", () => {
    const userDoc: EntitlementDoc = defaultEntitlementDoc(now);
    const eligibility = checkScriptQuotaEligibility({
      current: userDoc,
      action: "GENERATE_FROM_IDEA",
      nowMs: now,
    });

    assert.equal(eligibility.allowed, true);
    assert.equal(eligibility.willConsumeTrialRun, true);
    assert.equal(eligibility.quota.used, 0);
    assert.equal(eligibility.quota.remaining, FREE_TRIAL_SCRIPT_LIMIT);
    assert.equal(userDoc.trialRunsUsed, 0);
  });

  it("decrements on each successful generation and caps strictly at 5 lifetime runs", () => {
    let userDoc: EntitlementDoc | undefined = undefined;
    let deviceDoc: DeviceTrialDoc | null = null;

    for (let run = 1; run <= FREE_TRIAL_SCRIPT_LIMIT; run++) {
      const pre = checkScriptQuotaEligibility({
        current: userDoc,
        deviceDoc,
        action: "GENERATE_FROM_IDEA",
        nowMs: now + run * 1_000,
      });
      assert.equal(pre.allowed, true);

      const commit = commitSuccessfulScriptQuota({
        uid: "uid-1",
        current: userDoc,
        deviceDoc,
        hasDeviceHash: true,
        sceneKey: `scene-${run}`,
        action: "GENERATE_FROM_IDEA",
        nowMs: now + run * 1_000,
      });
      assert.equal(commit.allowed, true);
      assert.equal(commit.quota.used, run);
      assert.equal(commit.quota.trialRunsUsed, run);
      assert.equal(commit.quota.remaining, FREE_TRIAL_SCRIPT_LIMIT - run);
      assert.equal(commit.quota.consumedTrialRun, true);
      assert.equal(commit.quota.trialRunNumber, run);

      userDoc = commit.nextDoc;
      deviceDoc = commit.nextDeviceDoc;
    }

    // 6th run must be blocked both pre-flight and at commit time.
    const sixthPre = checkScriptQuotaEligibility({
      current: userDoc,
      deviceDoc,
      action: "GENERATE_FROM_IDEA",
      nowMs: now + 99_000,
    });
    assert.equal(sixthPre.allowed, false);
    assert.equal(sixthPre.reason, "TRIAL_EXHAUSTED");
    assert.equal(sixthPre.quota.remaining, 0);

    const sixthCommit = commitSuccessfulScriptQuota({
      uid: "uid-1",
      current: userDoc,
      deviceDoc,
      hasDeviceHash: true,
      sceneKey: "scene-6",
      action: "GENERATE_FROM_IDEA",
      nowMs: now + 99_000,
    });
    assert.equal(sixthCommit.allowed, false);
    assert.equal(sixthCommit.nextDoc.trialRunsUsed, 5);
  });

  it("blocks trial reset when a new account or reinstall reuses the same deviceHash", () => {
    const existingDevice: DeviceTrialDoc = {
      trialRunsUsed: 5,
      lastUid: "old-uid",
      updatedAtEpochMs: now - 10_000,
    };
    const freshAccount = defaultEntitlementDoc(now);

    const pre = checkScriptQuotaEligibility({
      current: freshAccount,
      deviceDoc: existingDevice,
      action: "GENERATE_FROM_IDEA",
      nowMs: now,
    });
    assert.equal(pre.allowed, false);
    assert.equal(pre.effectiveTrialRunsUsed, 5);
    assert.equal(pre.quota.remaining, 0);

    // Partial usage on an earlier account carries over cleanly to a new account on same device.
    const partialDevice: DeviceTrialDoc = {
      trialRunsUsed: 3,
      lastUid: "old-uid",
      updatedAtEpochMs: now - 5_000,
    };
    const commit = commitSuccessfulScriptQuota({
      uid: "new-uid",
      current: freshAccount,
      deviceDoc: partialDevice,
      hasDeviceHash: true,
      sceneKey: "scene-4",
      action: "GENERATE_FROM_IDEA",
      nowMs: now,
    });
    assert.equal(commit.allowed, true);
    assert.equal(commit.quota.trialRunNumber, 4);
    assert.equal(commit.nextDoc.trialRunsUsed, 4);
    assert.equal(commit.nextDeviceDoc?.trialRunsUsed, 4);
    assert.equal(commit.nextDeviceDoc?.lastUid, "new-uid");
  });

  it("allows rewrites, tighten, polish, and 3 opening hooks on a trial script without burning another run", () => {
    const userAfterRun5: EntitlementDoc = {
      ...defaultEntitlementDoc(now),
      trialRunsUsed: 5,
      freeTrialUsed: 5,
    };
    const deviceAfterRun5: DeviceTrialDoc = {
      trialRunsUsed: 5,
      lastUid: "uid-1",
      updatedAtEpochMs: now,
    };
    const registeredScript: TrialScriptDoc = {
      sceneKey: "studio-scene-5",
      trialRunNumber: 5,
      followUpsUsed: 0,
      createdAtEpochMs: now,
      updatedAtEpochMs: now,
    };

    const followUpActions = [
      "REVISE_SCRIPT",
      "GENERATE_HOOKS",
      "TIGHTEN_TO_DURATION",
      "POLISH_DELIVERY",
    ] as const;

    let scriptDoc: TrialScriptDoc = registeredScript;
    for (const action of followUpActions) {
      const pre = checkScriptQuotaEligibility({
        current: userAfterRun5,
        deviceDoc: deviceAfterRun5,
        trialScriptDoc: scriptDoc,
        action,
        nowMs: now + 5_000,
      });
      assert.equal(pre.allowed, true);
      assert.equal(pre.willConsumeTrialRun, false);
      assert.equal(pre.isTrialFollowUp, true);

      const commit = commitSuccessfulScriptQuota({
        uid: "uid-1",
        current: userAfterRun5,
        deviceDoc: deviceAfterRun5,
        hasDeviceHash: true,
        trialScriptDoc: scriptDoc,
        sceneKey: scriptDoc.sceneKey,
        action,
        nowMs: now + 5_000,
      });
      assert.equal(commit.allowed, true);
      assert.equal(commit.countedAgainst, "TRIAL_FOLLOWUP");
      assert.equal(commit.quota.trialRunsUsed, 5);
      assert.equal(commit.quota.consumedTrialRun, false);
      assert.ok(commit.nextTrialScriptDoc);
      scriptDoc = commit.nextTrialScriptDoc;
    }

    assert.equal(scriptDoc.followUpsUsed, 4);
  });

  it("validates hex device hashes strictly", () => {
    assert.equal(normalizeDeviceHash("short"), null);
    assert.equal(normalizeDeviceHash("zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz"), null);
    const valid = "a".repeat(64);
    assert.equal(normalizeDeviceHash(`  ${valid.toUpperCase()} `), valid);
  });
});
