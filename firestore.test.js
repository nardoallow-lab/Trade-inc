const test = require('node:test');
const fs = require('node:fs');
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require('@firebase/rules-unit-testing');

const PROJECT_ID = 'gen-lang-client-0388951533';
const rules = fs.readFileSync('firestore.rules', 'utf8');

function validBroker(userId) {
  const now = new Date();
  return {
    userId,
    brokerKey: 'ic_markets',
    displayName: 'IC Markets Raw',
    protocol: 'CTRADER_OPEN_API',
    environment: 'PAPER_DEMO',
    serverHost: 'demo.ctraderapi.com',
    accountNumber: 'ICM-501928',
    baseCurrency: 'USD',
    balance: 10000,
    equity: 10000,
    leverage: 500,
    commissionPerLot: 7.0,
    connected: true,
    defaultBroker: true,
    hasStoredApiToken: false,
    notes: '',
    createdAt: now,
    updatedAt: now,
  };
}

function validOpenTrade(userId) {
  const now = new Date();
  return {
    userId,
    brokerId: 'broker-1',
    brokerName: 'IC Markets Raw',
    strategyId: 'manual',
    strategyName: 'Risk Desk',
    symbol: 'EURUSD',
    direction: 'BUY',
    lots: 0.5,
    entryPrice: 1.0842,
    stopLossPrice: 1.0822,
    takeProfitPrice: 1.0882,
    initialStopLossPrice: 1.0822,
    exitPrice: null,
    riskAmountUsd: 100.0,
    riskPercent: 1.0,
    status: 'OPEN',
    pnlUsd: 0.0,
    rMultiple: 0.0,
    closeReason: null,
    breakEvenTriggered: false,
    openedAt: now,
    closedAt: null,
    updatedAt: now,
  };
}

function validRiskEvent(userId) {
  return {
    userId,
    eventType: 'DRAWDOWN_HALT',
    severity: 'CRITICAL',
    title: 'Daily Drawdown Halt',
    detail: 'Equity breached 3.0% daily limit.',
    createdAt: new Date(),
  };
}

test('Trade Inc Firestore Security Rules', async (t) => {
  const testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: '127.0.0.1',
      port: 8085,
    },
  });

  t.after(async () => {
    await testEnv.cleanup();
  });

  await t.test('owner can create and read own broker account', async () => {
    const db = testEnv.authenticatedContext('alice').firestore();
    const ref = db.doc('users/alice/brokers/icm-1');
    await assertSucceeds(ref.set(validBroker('alice')));
    await assertSucceeds(ref.get());
  });

  await t.test('cross-user read and write are denied', async () => {
    const aliceDb = testEnv.authenticatedContext('alice').firestore();
    await assertSucceeds(aliceDb.doc('users/alice/brokers/icm-2').set(validBroker('alice')));

    const bobDb = testEnv.authenticatedContext('bob').firestore();
    await assertFails(bobDb.doc('users/alice/brokers/icm-2').get());
    await assertFails(bobDb.doc('users/alice/brokers/evil').set(validBroker('alice')));
  });

  await t.test('unauthenticated requests are denied', async () => {
    const unauthDb = testEnv.unauthenticatedContext().firestore();
    await assertFails(unauthDb.doc('users/alice/brokers/unauth').set(validBroker('alice')));
  });

  await t.test('raw API secret fields in brokers are rejected', async () => {
    const db = testEnv.authenticatedContext('alice').firestore();
    await assertFails(
      db.doc('users/alice/brokers/bad-secret').set({
        ...validBroker('alice'),
        apiToken: 'live-secret-token',
      }),
    );
  });

  await t.test('closed trades are terminally locked against update or delete', async () => {
    const db = testEnv.authenticatedContext('alice').firestore();
    const ref = db.doc('users/alice/trades/t-1');
    await assertSucceeds(ref.set(validOpenTrade('alice')));
    await assertSucceeds(
      ref.update({
        status: 'CLOSED',
        exitPrice: 1.0882,
        pnlUsd: 200.0,
        rMultiple: 2.0,
        closeReason: 'TP',
        closedAt: new Date(),
        updatedAt: new Date(),
      }),
    );
    await assertFails(ref.update({ pnlUsd: 9999.0, updatedAt: new Date() }));
    await assertFails(ref.delete());
  });

  await t.test('risk_events are append-only (update and delete denied)', async () => {
    const db = testEnv.authenticatedContext('alice').firestore();
    const ref = db.doc('users/alice/risk_events/ev-1');
    await assertSucceeds(ref.set(validRiskEvent('alice')));
    await assertFails(ref.update({ detail: 'tampered' }));
    await assertFails(ref.delete());
  });
});
