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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validPrefs(overrides = {}) {
  const ts = new Date(Date.now() - 2000);
  return {
    preferredGeminiMode: "BALANCED",
    defaultProvider: "GEMINI",
    defaultOpenRouterModelId: "google/gemma-4-31b-it:free",
    copyOnlyLocked: true,
    defaultRelayOrder: ["CHATGPT", "CLAUDE", "DEEPSEEK", "GROK", "QWEN"],
    hapticsEnabled: true,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validPreset(overrides = {}) {
  const ts = new Date(Date.now() - 2000);
  return {
    title: "Free 3-Step Build",
    description: "Plan, draft, and critique with $0 models.",
    step1Role: "Architect",
    step2Role: "Specialist",
    step3Role: "Reviewer",
    step1ModelId: "google/gemma-4-31b-it:free",
    step2ModelId: "z-ai/glm-5.3:free",
    step3ModelId: "nvidia/nemotron-3-ultra-550b-a55b:free",
    step1PromptTemplate: "Break down this goal into clear steps: {{goal}}",
    step2PromptTemplate: "Draft a concrete solution based on:\n{{prev}}",
    step3PromptTemplate: "Review and tighten this output:\n{{prev}}",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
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

test("Unauthenticated users cannot read or write preferences or presets", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("preferences").doc("settings").get()
  );
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("preferences").doc("settings").set(validPrefs())
  );
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("teamPresets").get()
  );
});

test("Owner can create, read, and partially update preferences while copyOnlyLocked stays true", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const docRef = aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("settings");

  await assertSucceeds(docRef.set(validPrefs()));
  await assertSucceeds(docRef.get());

  // Valid partial update preserving createdAt
  await assertSucceeds(
    docRef.update({
      preferredGeminiMode: "FAST",
      defaultProvider: "CLAUDE",
      hapticsEnabled: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject disabling copyOnlyLocked
  await assertFails(
    docRef.update({
      copyOnlyLocked: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow/secret field (e.g. apiKey)
  await assertFails(
    docRef.update({
      openRouterApiKey: "sk-secret-must-fail",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject mutating createdAt
  await assertFails(
    docRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject future timestamp
  await assertFails(
    docRef.update({
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Owner can CRUD teamPresets and list empty/populated subcollection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("teamPresets");

  // Empty list allowed via wildcard owner rule
  await assertSucceeds(col.get());

  // Create without optional description and without @DocumentId id field
  const noDesc = validPreset();
  delete noDesc.description;
  await assertSucceeds(col.doc("preset_1").set(noDesc));
  await assertSucceeds(col.doc("preset_2").set(validPreset({ title: "Gemini Studio Chain" })));

  // Reject ghost id field in payload
  await assertFails(col.doc("preset_bad").set(validPreset({ id: "preset_bad" })));

  // Partial update
  await assertSucceeds(
    col.doc("preset_1").update({
      title: "Updated Free Chain",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(col.get());
  await assertSucceeds(col.doc("preset_1").delete());
});

test("Cross-user access to preferences and teamPresets is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).collection("preferences").doc("settings").set(validPrefs());
    await db.collection("users").doc(BOB_UID).collection("teamPresets").doc("p1").set(validPreset());
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("preferences").doc("settings").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("preferences").doc("settings").update({
      hapticsEnabled: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("teamPresets").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("teamPresets").doc("p1").delete()
  );
});
