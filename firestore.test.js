const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "Trader Alice",
    email: "alice@example.com",
    autoTradingEnabled: false,
    lotMode: "RISK_PERCENT",
    fixedLotSize: 0.05,
    riskPercent: 1.0,
    maxOpenTrades: 3,
    maxDailyLossUsd: 500.0,
    maxDailyTrades: 10,
    maxAllowedSpreadPips: 35.0,
    breakEvenEnabled: true,
    trailingStopEnabled: true,
    partialTpEnabled: true,
    confidenceThreshold: 85,
    emergencyStopped: false,
    cloudEngineUrl: "",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validInstrumentConfig(uid, instrument, ts) {
  return {
    userId: uid,
    instrument,
    autoTrailingEnabled: true,
    breakEvenEnabled: true,
    breakEvenTriggerPips: 25.0,
    breakEvenOffsetPips: 2.0,
    profitLockEnabled: true,
    profitLockTriggerPips: 45.0,
    profitLockAmountPips: 20.0,
    stepTrailingEnabled: true,
    stepTrailingDistancePips: 30.0,
    stepTrailingStepPips: 10.0,
    maxSpreadPips: 35.0,
    defaultLotSize: 0.05,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validBroker(uid, ts) {
  return {
    userId: uid,
    brokerName: "Exness",
    platformType: "MT5",
    accountMode: "DEMO",
    serverName: "Exness-MT5Trial",
    accountLogin: "12345678",
    encryptedCredential: "AESGCM:v1:encrypted_blob",
    connectionStatus: "CONNECTED",
    autoTradeActive: true,
    xauSymbol: "XAUUSDm",
    btcSymbol: "BTCUSDm",
    gbpSymbol: "GBPUSDm",
    eurSymbol: "EURUSDm",
    jpySymbol: "USDJPYm",
    minLot: 0.01,
    lotStep: 0.01,
    maxLot: 100.0,
    contractSizeXau: 100.0,
    minStopDistancePts: 15.0,
    bridgeEndpoint: "https://cloud-bridge.example.run.app",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validSignal(uid, ts, instrument = "XAU/USD") {
  return {
    userId: uid,
    instrument,
    direction: "BUY",
    entryPrice: 2650.5,
    entryZoneLow: 2648.0,
    entryZoneHigh: 2652.0,
    stopLoss: 2640.0,
    takeProfit1: 2661.0,
    takeProfit2: 2671.5,
    takeProfit3: 2682.0,
    riskRewardRatio: 2.5,
    confidenceScore: 88,
    h4Trend: "BULLISH",
    d1Trend: "BULLISH",
    h1Trend: "BULLISH",
    m15Confirmation: "BOS + Bullish Engulfing Close",
    indicatorAgreement: "13/16 Indicators Bullish",
    structureExplanation: "H4/D1 higher highs with demand retest on M15",
    executionMode: "MANUAL",
    accountMode: "LIVE_MARKET",
    status: "ACTIVE",
    pnlUsd: 0.0,
    timeframePrimary: "H1",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validTrade(uid, ts, instrument = "EUR/USD") {
  return {
    userId: uid,
    signalId: "sig_001",
    instrument,
    direction: "BUY",
    executionMode: "MANUAL",
    accountMode: "DEMO",
    brokerName: "Exness",
    lotSize: 0.1,
    entryPrice: 1.085,
    exitPrice: 0.0,
    stopLoss: 1.081,
    takeProfit: 1.093,
    pnlUsd: 0.0,
    riskRewardAchieved: 0.0,
    outcome: "OPEN",
    timeframe: "H1",
    executionNote: "Manual order placed",
    createdAt: ts,
    updatedAt: ts,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated access is denied across all user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("instrumentConfigs").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("brokers").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("signals").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("trades").get());
});

test("Owner can create and update separate per-instrument trailing configs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("instrumentConfigs").doc("XAU_USD").set(
      validInstrumentConfig(ALICE_UID, "XAU/USD", ts)
    )
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("instrumentConfigs").doc("USD_JPY").set(
      validInstrumentConfig(ALICE_UID, "USD/JPY", ts)
    )
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("instrumentConfigs").doc("XAU_USD").update({
      stepTrailingStepPips: 15.0,
      profitLockEnabled: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Reject invalid instrument
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("instrumentConfigs").doc("DOGE_USD").set(
      validInstrumentConfig(ALICE_UID, "DOGE/USD", ts)
    )
  );
});

test("Cross-user read and write isolation is strictly enforced", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfile(BOB_UID, ts));
    await db.collection("users").doc(BOB_UID).collection("brokers").doc("b1").set(validBroker(BOB_UID, ts));
    await db.collection("users").doc(BOB_UID).collection("trades").doc("t1").set(validTrade(BOB_UID, ts));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("brokers").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("trades").doc("t1").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("brokers").doc("b2").set(validBroker(ALICE_UID, ts))
  );
});

test("Broker, Signal, Trade trailing SL updates, and terminal state locking", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("brokers").doc("exness_1").set(validBroker(ALICE_UID, ts))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("signals").doc("sig_001").set(validSignal(ALICE_UID, ts, "GBP/USD"))
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("signals").doc("sig_001").update({
      status: "STOP_LOSS_HIT",
      pnlUsd: -50.0,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("signals").doc("sig_001").update({
      status: "TP3_HIT",
      pnlUsd: 150.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trades").doc("tr_001").set(validTrade(ALICE_UID, ts, "EUR/USD"))
  );
  // Trailing SL / Break-Even / Profit-lock update on OPEN trade succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trades").doc("tr_001").update({
      stopLoss: 1.0865,
      executionNote: "Profit-Lock SL moved +15 pips",
      updatedAt: new Date(Date.now() - 1500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("trades").doc("tr_001").update({
      exitPrice: 1.093,
      pnlUsd: 80.0,
      riskRewardAchieved: 2.0,
      outcome: "WIN",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  // Terminal lock prevents modifying finalized trade
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("trades").doc("tr_001").update({
      pnlUsd: 500.0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
