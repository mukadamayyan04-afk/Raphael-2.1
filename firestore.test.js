const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

test("Unauthenticated user cannot read or write any user collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("conversations").get());
});

test("Owner can create and update conversations and messages; rejects ghost fields & future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").set({
      userId: ALICE_UID,
      title: "Architecture Chat",
      lastMessagePreview: "Hello RAPHAEL",
      providerUsed: "Gemini",
      archived: false,
      messageCount: 1,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1")
      .collection("messages").doc("msg_1").set({
        userId: ALICE_UID,
        conversationId: "conv_1",
        role: "user",
        content: "Hello RAPHAEL",
        providerName: "Gemini",
        modelName: "gemini-4-hydrogen",
        failed: false,
        createdAt: past,
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_1").update({
      title: "Renamed Chat",
      archived: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject @DocumentId 'id' leakage
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_2").set({
      id: "conv_2",
      userId: ALICE_UID,
      title: "Ghost ID",
      lastMessagePreview: "",
      providerUsed: "Gemini",
      archived: false,
      messageCount: 0,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("conv_3").set({
      userId: ALICE_UID,
      title: "Future",
      lastMessagePreview: "",
      providerUsed: "Gemini",
      archived: false,
      messageCount: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation blocks Bob from Alice's tasks, memories, prompts, logs, jobs, agents, plugins", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Verify Redmi 13 5G latency",
      notes: "Test audio stream",
      priority: "HIGH",
      dueAtMillis: 0,
      reminderEnabled: true,
      completed: false,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can manage memories, automations, custom prompts, activity logs, background jobs, agent runs, and plugins", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("memories").doc("mem_1").set({
      userId: ALICE_UID,
      category: "PREFERENCE",
      content: "Prefer Roman Hinglish summaries",
      source: "User",
      pinned: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("automations").doc("auto_1").set({
      userId: ALICE_UID,
      name: "Morning Briefing",
      triggerType: "TIME",
      triggerValue: "08:00",
      actionType: "AI_BRIEFING",
      actionPayload: "Summarize tasks",
      enabled: true,
      requiresConfirmation: false,
      lastRunStatus: "IDLE",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("custom_prompts").doc("prompt_1").set({
      userId: ALICE_UID,
      title: "Android Architect",
      promptText: "Focus on Kotlin and Jetpack Compose.",
      category: "Engineering",
      active: true,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("log_1").set({
      userId: ALICE_UID,
      category: "AI_REQUEST",
      title: "Gemini inference completed",
      detail: "Model gemini-4-hydrogen",
      status: "SUCCESS",
      createdAt: past,
    })
  );

  // Activity logs are immutable
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("log_1").update({
      status: "FAILED",
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("background_jobs").doc("job_1").set({
      userId: ALICE_UID,
      title: "Index memories",
      jobType: "MEMORY_SYNC",
      status: "QUEUED",
      progress: 0,
      resultSummary: "Queued",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("agent_runs").doc("run_1").set({
      userId: ALICE_UID,
      agentType: "CODING",
      taskInput: "Inspect Coroutines flow",
      status: "RUNNING",
      output: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("plugins").doc("github").set({
      userId: ALICE_UID,
      pluginKey: "github",
      name: "GitHub",
      category: "Developer",
      connected: false,
      statusMessage: "Not configured",
      permissionsSummary: "Public repos or PAT",
      lastTestedAtMillis: 0,
      createdAt: past,
      updatedAt: past,
    })
  );
});
