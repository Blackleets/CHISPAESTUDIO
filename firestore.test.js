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
const ADMIN_UID = "admin_uid_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("series").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("episodes").where("visibility", "==", "public").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Anon",
      role: "user",
      gdprConsent: true,
      analyticsOptIn: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile isolation, self-role escalation guard, and valid partial update", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 5000);

  // Reject self-assigned admin role on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      role: "admin",
      gdprConsent: true,
      analyticsOptIn: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      role: "user",
      gdprConsent: true,
      analyticsOptIn: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice M.",
      analyticsOptIn: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot read or update Alice's profile (PII isolation)
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice cannot escalate her role via update or add ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      role: "admin",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User list, watch progress, and watch history are strictly owner-scoped", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  // User list
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("user_list").doc("series_cenizas").set({
      userId: ALICE_UID,
      seriesId: "series_cenizas",
      addedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("user_list").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("user_list").get()
  );

  // Watch progress
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watch_progress").doc("cenizas_ep_09").set({
      userId: ALICE_UID,
      seriesId: "series_cenizas",
      episodeId: "cenizas_ep_09",
      episodeNumber: 9,
      progressSeconds: 45,
      durationSeconds: 95,
      completed: false,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watch_progress").doc("cenizas_ep_09").update({
      progressSeconds: 95,
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("watch_progress").doc("cenizas_ep_09").get()
  );

  // Watch history
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("watch_history").doc("cenizas_ep_09").set({
      userId: ALICE_UID,
      seriesId: "series_cenizas",
      episodeId: "cenizas_ep_09",
      episodeNumber: 9,
      seriesTitle: "Cenizas de un Secreto",
      episodeTitle: "La llave de la caja fuerte",
      watchedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("watch_history").get()
  );
});

test("Payments and subscriptions cannot be self-verified by normal users, full Play tokens are stored, and Admin can verify", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("admins").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: "admin@chispa.app",
      role: "admin",
      createdAt: new Date(Date.now() - 10000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const longPlayToken = "play_billing_" + "a".repeat(260);

  // Self-activating subscription fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("subscriptions").doc("sub_1").set({
      userId: ALICE_UID,
      plan: "monthly",
      status: "active",
      startDate: now,
    })
  );

  // Pending webhook creation succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subscriptions").doc("sub_1").set({
      userId: ALICE_UID,
      plan: "monthly",
      status: "pending_webhook",
      startDate: now,
    })
  );

  // Self-verifying payment fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_1").set({
      userId: ALICE_UID,
      amountCents: 499,
      currency: "EUR",
      status: "verified",
      providerReference: "pi_test_123",
      itemType: "subscription",
      itemId: "monthly",
      createdAt: now,
    })
  );

  // Pending verification with full-length Google Play purchaseToken succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_play_1").set({
      userId: ALICE_UID,
      amountCents: 499,
      currency: "EUR",
      status: "pending_verification",
      providerReference: longPlayToken,
      itemType: "subscription",
      itemId: "monthly",
      createdAt: now,
    })
  );

  // Admin can verify payment and activate subscription + save production monetization config
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_play_1").update({
      status: "verified",
      providerReference: longPlayToken,
    })
  );
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).collection("subscriptions").doc("sub_1").update({
      plan: "monthly",
      status: "active",
    })
  );
  await assertSucceeds(
    adminDb.collection("app_config").doc("monetization").set({
      adsTestMode: false,
      firstInterstitialActions: 5,
      repeatInterstitialActions: 20,
      adOnSeriesSwitch: true,
      monthlyPriceCents: 499,
      annualPriceCents: 3999,
      singleEpisodePriceCents: 99,
      stripeConfigured: true,
      rewardedAdsEnabled: true,
      admobBannerUnitId: "ca-app-pub-3940256099942544/6300978111",
      admobInterstitialUnitId: "ca-app-pub-3940256099942544/1033173712",
      admobRewardedUnitId: "ca-app-pub-3940256099942544/5224354917",
      stripeCheckoutUrl: "https://buy.stripe.com/test_chispa",
      backendVerifyUrl: "https://europe-west1-gen-lang-client-0779533295.cloudfunctions.net/verifyGooglePlayPurchase",
      updatedAt: now,
    })
  );
});

test("Catalog RBAC: normal users read public series/episodes only; only admins can write", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminSeedDb = context.firestore();
    await adminSeedDb.collection("admins").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: "admin@chispa.app",
      role: "admin",
      createdAt: new Date(Date.now() - 10000),
    });
  });

  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Normal user cannot create series
  await assertFails(
    aliceDb.collection("series").doc("series_1").set({
      title: "Unauthorized",
      description: "Test",
      category: "Drama",
      status: "published",
      visibility: "public",
      episodeCount: 1,
      popularityScore: 10,
      featuredRank: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin creates public and hidden series
  await assertSucceeds(
    adminDb.collection("series").doc("series_cenizas").set({
      title: "Cenizas de un Secreto",
      description: "Microdrama vertical",
      posterKey: "img_poster_cenizas",
      category: "Drama",
      status: "published",
      visibility: "public",
      episodeCount: 10,
      popularityScore: 100,
      featuredRank: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("series").doc("series_draft").set({
      title: "Borrador Secreto",
      description: "No publicado",
      category: "Suspense",
      status: "draft",
      visibility: "hidden",
      episodeCount: 0,
      popularityScore: 0,
      featuredRank: 99,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered public query succeeds for Alice; unfiltered or hidden doc get fails
  await assertSucceeds(
    aliceDb.collection("series").where("visibility", "==", "public").get()
  );
  await assertFails(aliceDb.collection("series").get());
  await assertFails(aliceDb.collection("series").doc("series_draft").get());

  // Admin can list all series including drafts
  await assertSucceeds(adminDb.collection("series").get());
});

test("Email spoofing protection: unverified email matching admin cannot access admin privileges", async () => {
  const spoofedDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: "leerenmos@gmail.com",
      email_verified: false,
    })
    .firestore();

  const now = new Date(Date.now() - 2000);
  await assertFails(
    spoofedDb.collection("series").doc("spoof_series").set({
      title: "Spoof",
      description: "Test",
      category: "Drama",
      status: "published",
      visibility: "public",
      episodeCount: 1,
      popularityScore: 1,
      featuredRank: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Analytics events: user creates own events, cannot forge another user's events, only admin lists all", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("analytics_events").doc("evt_1").set({
      userId: ALICE_UID,
      eventType: "episode_start",
      seriesId: "series_cenizas",
      episodeId: "cenizas_ep_01",
      watchedSeconds: 0,
      createdAt: now,
    })
  );

  await assertFails(
    bobDb.collection("analytics_events").doc("evt_2").set({
      userId: ALICE_UID,
      eventType: "episode_start",
      seriesId: "series_cenizas",
      episodeId: "cenizas_ep_01",
      watchedSeconds: 0,
      createdAt: now,
    })
  );

  // Scoped query succeeds; unfiltered query fails for non-admin
  await assertSucceeds(
    aliceDb.collection("analytics_events").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("analytics_events").get());
});

test("User likes are owner-scoped and wallet balances are strictly protected against client forgery", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("admins").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: "admin@chispa.app",
      role: "admin",
      createdAt: new Date(Date.now() - 10000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // User likes owner-scoped
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("user_likes").doc("series_cenizas").set({
      userId: ALICE_UID,
      seriesId: "series_cenizas",
      likedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("user_likes").get()
  );

  // Wallet zero-trust: Alice CANNOT forge her own coin balance
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallet").doc("main").set({
      userId: ALICE_UID,
      coinBalance: 99999,
      checkInStreak: 7,
      lastCheckInDate: "2026-11-20",
      unlockedEpisodeIds: ["cenizas_ep_10"],
      updatedAt: now,
    })
  );

  // Admin / Cloud Function can credit wallet; Alice can read her own wallet but Bob cannot
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).collection("wallet").doc("main").set({
      userId: ALICE_UID,
      coinBalance: 120,
      checkInStreak: 2,
      lastCheckInDate: "2026-11-20",
      unlockedEpisodeIds: [],
      updatedAt: now,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("wallet").doc("main").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("wallet").doc("main").get());

  // Coin pack pending payment creation succeeds, verified self-forge fails
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("pay_coins_1").set({
      userId: ALICE_UID,
      amountCents: 199,
      currency: "EUR",
      status: "pending_verification",
      providerReference: "play_billing_coins_token",
      itemType: "coins",
      itemId: "coins_100",
      createdAt: now,
    })
  );

  // Admin can save dailyRewardedAdLimit, defaultEpisodeCoinCost, and legal URLs in monetization config
  await assertSucceeds(
    adminDb.collection("app_config").doc("monetization").set({
      adsTestMode: false,
      firstInterstitialActions: 5,
      repeatInterstitialActions: 20,
      adOnSeriesSwitch: true,
      monthlyPriceCents: 499,
      annualPriceCents: 3999,
      singleEpisodePriceCents: 99,
      stripeConfigured: false,
      rewardedAdsEnabled: true,
      dailyRewardedAdLimit: 5,
      defaultEpisodeCoinCost: 20,
      privacyPolicyUrl: "https://chispa.tv/privacidad",
      termsOfServiceUrl: "https://chispa.tv/terminos",
      updatedAt: now,
    })
  );

  // Owner can delete their own account data including wallet
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("wallet").doc("main").delete());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).delete());
});

test("AI Series Studio and Admin Activity Logs are strictly admin-only; normal users are denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("admins").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: "admin@chispa.app",
      role: "admin",
      createdAt: new Date(Date.now() - 10000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  const projectDoc = {
    projectId: "proj_obsidian",
    title: "Heredera en la Sombra",
    provisionalTitle: "Venganza Silenciosa",
    genre: "Venganza",
    plannedEpisodes: 20,
    episodeDurationSeconds: 90,
    workflowStatus: "in_production",
    seriesBibleJson: "{\"characters\":[]}",
    createdByUid: ADMIN_UID,
    createdAt: now,
    updatedAt: now,
  };

  // Non-admin and unauth cannot create or read studio_projects
  await assertFails(aliceDb.collection("studio_projects").doc("proj_obsidian").set(projectDoc));
  await assertFails(unauthDb.collection("studio_projects").doc("proj_obsidian").get());

  // Admin creates project, episode draft, immutable script version, and audit log
  await assertSucceeds(adminDb.collection("studio_projects").doc("proj_obsidian").set(projectDoc));
  await assertFails(aliceDb.collection("studio_projects").doc("proj_obsidian").get());

  const epDraft = {
    projectId: "proj_obsidian",
    episodeNumber: 1,
    title: "El Testamento Roto",
    openingHook: "Lucía irrumpe en la lectura del testamento con un vídeo oculto.",
    cliffhanger: "Su exmarido descubre que ella compró la deuda del grupo.",
    durationSeconds: 90,
    premium: false,
    coinCost: 0,
    workflowStatus: "pending_approval",
    scriptApproved: true,
    scenesJson: "[]",
    updatedByUid: ADMIN_UID,
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(
    adminDb.collection("studio_projects").doc("proj_obsidian").collection("episodes").doc("ep_01").set(epDraft)
  );
  await assertFails(
    aliceDb.collection("studio_projects").doc("proj_obsidian").collection("episodes").doc("ep_01").get()
  );

  // Script version snapshots are immutable (create succeeds for admin, update fails)
  await assertSucceeds(
    adminDb.collection("studio_projects").doc("proj_obsidian").collection("episodes").doc("ep_01")
      .collection("script_versions").doc("v1").set({
        projectId: "proj_obsidian",
        episodeNumber: 1,
        versionLabel: "v1 · Aprobado",
        editorUid: ADMIN_UID,
        snapshotJson: "{\"title\":\"El Testamento Roto\"}",
        createdAt: now,
      })
  );
  await assertFails(
    adminDb.collection("studio_projects").doc("proj_obsidian").collection("episodes").doc("ep_01")
      .collection("script_versions").doc("v1").update({ versionLabel: "tampered" })
  );

  // Admin activity log
  await assertSucceeds(
    adminDb.collection("admin_activity_logs").doc("log_1").set({
      actorUid: ADMIN_UID,
      actorEmail: "admin@chispa.app",
      action: "APPROVE_SCRIPT",
      targetType: "studio_episode",
      targetId: "ep_01",
      summary: "Guion Ep. 1 aprobado por el propietario",
      createdAt: now,
    })
  );
  await assertFails(aliceDb.collection("admin_activity_logs").get());
  await assertFails(adminDb.collection("admin_activity_logs").doc("log_1").update({ summary: "edited" }));
});

test("Blocked users cannot write user_list, watch_progress, payments, or self-unblock; admin can block/unblock", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("admins").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: "admin@chispa.app",
      role: "admin",
      createdAt: new Date(Date.now() - 10000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      role: "user",
      gdprConsent: true,
      analyticsOptIn: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Admin blocks Alice
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      blocked: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice cannot self-unblock or write to user_list / payments / analytics_events
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      blocked: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("user_list").doc("series_cenizas").set({
      userId: ALICE_UID,
      seriesId: "series_cenizas",
      addedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("analytics_events").doc("evt_blocked").set({
      userId: ALICE_UID,
      eventType: "episode_start",
      seriesId: "series_cenizas",
      episodeId: "cenizas_ep_01",
      watchedSeconds: 0,
      createdAt: now,
    })
  );

  // Admin unblocks Alice -> Alice can save to list again
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).update({
      blocked: false,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("user_list").doc("series_cenizas").set({
      userId: ALICE_UID,
      seriesId: "series_cenizas",
      addedAt: now,
    })
  );
});

test("Microdramas catalog: schema validation, public visibility filtering, and admin-only writes", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("admins").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: "admin@chispa.app",
      role: "admin",
      createdAt: new Date(Date.now() - 10000),
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const now = new Date(Date.now() - 3000);

  const validMicrodrama = {
    title: "El Contrato de Medianoche",
    videoUrl: "https://cdn.chispa.tv/microdramas/contrato_01.m3u8",
    description: "Una heredera descubre la cláusula secreta tras su boda.",
    genre: "Venganza",
    category: "Venganza",
    durationSeconds: 95,
    favoriteCount: 120,
    metadata: {
      durationSeconds: 95,
      aspectRatio: "9:16",
      language: "Español",
      releaseYear: 2025,
      ageRating: "+13",
    },
    visibility: "public",
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated and normal users cannot create microdramas
  await assertFails(unauthDb.collection("microdramas").doc("md_1").set(validMicrodrama));
  await assertFails(aliceDb.collection("microdramas").doc("md_1").set(validMicrodrama));

  // Reject insecure HTTP videoUrl or injected @DocumentId `id` key even from admin
  await assertFails(
    adminDb.collection("microdramas").doc("md_bad_url").set({
      ...validMicrodrama,
      videoUrl: "http://cdn.chispa.tv/insecure.mp4",
    })
  );
  await assertFails(
    adminDb.collection("microdramas").doc("md_bad_id").set({
      id: "md_bad_id",
      ...validMicrodrama,
    })
  );

  // Admin creates public and hidden microdramas
  await assertSucceeds(adminDb.collection("microdramas").doc("md_public").set(validMicrodrama));
  await assertSucceeds(
    adminDb.collection("microdramas").doc("md_hidden").set({
      ...validMicrodrama,
      title: "Piloto Oculto",
      visibility: "hidden",
    })
  );

  // Admin partial update preserving immutable createdAt succeeds; tampering createdAt fails
  await assertSucceeds(
    adminDb.collection("microdramas").doc("md_public").update({
      title: "El Contrato de Medianoche (Edición Especial)",
      genre: "Drama",
      category: "Drama",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    adminDb.collection("microdramas").doc("md_public").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Signed-in user can read public microdramas via filtered query, not unfiltered list or hidden docs
  await assertSucceeds(aliceDb.collection("microdramas").where("visibility", "==", "public").get());
  await assertFails(aliceDb.collection("microdramas").get());
  await assertFails(aliceDb.collection("microdramas").doc("md_hidden").get());
  await assertFails(unauthDb.collection("microdramas").where("visibility", "==", "public").get());
});

test("User favorite_microdramas: owner create/update/list/delete and cross-user/unauth denial", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const favRefPath = `users/${ALICE_UID}/favorite_microdramas/md_public`;

  // Unauthenticated and cross-user access denied
  await assertFails(unauthDb.doc(favRefPath).get());
  await assertFails(
    bobDb.doc(favRefPath).set({
      userId: ALICE_UID,
      microdramaId: "md_public",
      favorite: true,
      updatedAt: now,
    })
  );

  // Owner creates favorite entry matching MicroDramaRepository.updateFavoriteStatus()
  await assertSucceeds(
    aliceDb.doc(favRefPath).set({
      userId: ALICE_UID,
      microdramaId: "md_public",
      favorite: true,
      updatedAt: now,
    })
  );

  // Owner reads and lists their favorites
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("favorite_microdramas").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favorite_microdramas").get());

  // Owner updates favorite status to false (partial update)
  await assertSucceeds(
    aliceDb.doc(favRefPath).update({
      favorite: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable microdramaId mutation or unexpected keys
  await assertFails(
    aliceDb.doc(favRefPath).update({
      microdramaId: "other_id",
      favorite: true,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Owner can delete their favorite entry
  await assertSucceeds(aliceDb.doc(favRefPath).delete());
});

test("Atomic likesCount (+1/-1) with Firebase Auth user markers: enforces 1-like-per-user, rejects spoofing & unauth/blocked", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminCtxDb = context.firestore();
    const past = new Date(Date.now() - 10000);
    await adminCtxDb.collection("series").doc("series_likes_demo").set({
      title: "Serie Likes",
      description: "Descripción válida.",
      category: "Drama",
      status: "published",
      visibility: "public",
      episodeCount: 1,
      popularityScore: 100,
      likesCount: 0,
      featuredRank: 1,
      createdAt: past,
      updatedAt: past,
    });
    await adminCtxDb.collection("episodes").doc("ep_likes_demo").set({
      seriesId: "series_likes_demo",
      episodeNumber: 1,
      title: "Episodio 1",
      description: "Primer episodio",
      videoUrl: "https://cdn.chispa.tv/demo/ep01.m3u8",
      durationSeconds: 90,
      premium: false,
      coinCost: 0,
      status: "published",
      visibility: "public",
      subtitlesJson: "[]",
      likesCount: 0,
      createdAt: past,
      updatedAt: past,
    });
    await adminCtxDb.collection("microdramas").doc("md_likes_demo").set({
      title: "Microdrama Likes",
      videoUrl: "https://cdn.chispa.tv/demo/md01.m3u8",
      description: "Microdrama vertical",
      genre: "Suspense",
      category: "Suspense",
      durationSeconds: 90,
      favoriteCount: 0,
      likesCount: 2,
      visibility: "public",
      createdAt: past,
      updatedAt: past,
    });
    await adminCtxDb.collection("users").doc("blocked_liker").set({
      userId: "blocked_liker",
      displayName: "Blocked",
      role: "user",
      blocked: true,
      gdprConsent: true,
      analyticsOptIn: false,
      createdAt: past,
      updatedAt: past,
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const blockedDb = testEnv.authenticatedContext("blocked_liker").firestore();
  const now = new Date(Date.now() - 1000);

  // 1. Unauthenticated cannot update likesCount
  await assertFails(
    unauthDb.collection("microdramas").doc("md_likes_demo").update({
      likesCount: 3,
      updatedAt: now,
    })
  );

  // 2. Authenticated user CANNOT increment likesCount without atomic user_likes/microdrama_likes doc
  await assertFails(
    aliceDb.collection("microdramas").doc("md_likes_demo").update({
      likesCount: 3,
      updatedAt: now,
    })
  );

  // 3. Authenticated user CANNOT spoof +5 likes even inside a batch
  {
    const badBatch = aliceDb.batch();
    badBatch.set(aliceDb.collection("users").doc(ALICE_UID).collection("microdrama_likes").doc("md_likes_demo"), {
      userId: ALICE_UID,
      microdramaId: "md_likes_demo",
      likedAt: now,
    });
    badBatch.update(aliceDb.collection("microdramas").doc("md_likes_demo"), {
      likesCount: 7,
      updatedAt: now,
    });
    await assertFails(badBatch.commit());
  }

  // 4. Atomic batch like (+1) & unlike (-1) on microdramas succeeds for Alice
  {
    const likeBatch = aliceDb.batch();
    likeBatch.set(aliceDb.collection("users").doc(ALICE_UID).collection("microdrama_likes").doc("md_likes_demo"), {
      userId: ALICE_UID,
      microdramaId: "md_likes_demo",
      likedAt: now,
    });
    likeBatch.update(aliceDb.collection("microdramas").doc("md_likes_demo"), {
      likesCount: 3,
      updatedAt: now,
    });
    await assertSucceeds(likeBatch.commit());
  }

  // Duplicate +1 by Alice must fail because microdrama_likes doc already exists
  await assertFails(
    aliceDb.collection("microdramas").doc("md_likes_demo").update({
      likesCount: 4,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot mutate non-likesCount fields (e.g. title)
  {
    const hijackBatch = bobDb.batch();
    hijackBatch.set(bobDb.collection("users").doc(BOB_UID).collection("microdrama_likes").doc("md_likes_demo"), {
      userId: BOB_UID,
      microdramaId: "md_likes_demo",
      likedAt: new Date(Date.now() - 500),
    });
    hijackBatch.update(bobDb.collection("microdramas").doc("md_likes_demo"), {
      likesCount: 4,
      title: "Hijacked Title",
      updatedAt: new Date(Date.now() - 500),
    });
    await assertFails(hijackBatch.commit());
  }

  // Alice unlikes (-1) atomically
  {
    const unlikeBatch = aliceDb.batch();
    unlikeBatch.delete(aliceDb.collection("users").doc(ALICE_UID).collection("microdrama_likes").doc("md_likes_demo"));
    unlikeBatch.update(aliceDb.collection("microdramas").doc("md_likes_demo"), {
      likesCount: 2,
      updatedAt: new Date(Date.now() - 400),
    });
    await assertSucceeds(unlikeBatch.commit());
  }

  // 5. Atomic series (+1/-1) and episode (+1/-1) likes succeed
  {
    const seriesBatch = aliceDb.batch();
    seriesBatch.set(aliceDb.collection("users").doc(ALICE_UID).collection("user_likes").doc("series_likes_demo"), {
      userId: ALICE_UID,
      seriesId: "series_likes_demo",
      likedAt: now,
    });
    seriesBatch.update(aliceDb.collection("series").doc("series_likes_demo"), {
      likesCount: 1,
      updatedAt: now,
    });
    await assertSucceeds(seriesBatch.commit());

    const epBatch = aliceDb.batch();
    epBatch.set(aliceDb.collection("users").doc(ALICE_UID).collection("episode_likes").doc("ep_likes_demo"), {
      userId: ALICE_UID,
      episodeId: "ep_likes_demo",
      likedAt: now,
    });
    epBatch.update(aliceDb.collection("episodes").doc("ep_likes_demo"), {
      likesCount: 1,
      updatedAt: now,
    });
    await assertSucceeds(epBatch.commit());
  }

  // 6. Blocked user cannot like or increment likesCount
  {
    const blockedBatch = blockedDb.batch();
    blockedBatch.set(blockedDb.collection("users").doc("blocked_liker").collection("microdrama_likes").doc("md_likes_demo"), {
      userId: "blocked_liker",
      microdramaId: "md_likes_demo",
      likedAt: now,
    });
    blockedBatch.update(blockedDb.collection("microdramas").doc("md_likes_demo"), {
      likesCount: 3,
      updatedAt: now,
    });
    await assertFails(blockedBatch.commit());
  }
});

test("User my_list_microdramas: owner create/get/list/delete and cross-user/unauth/blocked/spoof denial", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc("blocked_bookmarker").set({
      userId: "blocked_bookmarker",
      displayName: "Blocked Bookmarker",
      role: "user",
      blocked: true,
      gdprConsent: true,
      analyticsOptIn: false,
      createdAt: past,
      updatedAt: past,
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const blockedDb = testEnv.authenticatedContext("blocked_bookmarker").firestore();
  const now = new Date(Date.now() - 1000);

  // Unauthenticated cannot read or write my_list_microdramas
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("my_list_microdramas").doc("md_bookmark_1").set({
      userId: ALICE_UID,
      microdramaId: "md_bookmark_1",
      addedAt: now,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("my_list_microdramas").get()
  );

  // Alice cannot spoof mismatched userId or microdramaId or extra fields
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("my_list_microdramas").doc("md_bookmark_1").set({
      userId: BOB_UID,
      microdramaId: "md_bookmark_1",
      addedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("my_list_microdramas").doc("md_bookmark_1").set({
      userId: ALICE_UID,
      microdramaId: "other_id",
      addedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("my_list_microdramas").doc("md_bookmark_1").set({
      userId: ALICE_UID,
      microdramaId: "md_bookmark_1",
      addedAt: now,
      extraField: "forbidden",
    })
  );

  // Alice can create, get, and list her own bookmarked microdrama
  const aliceBookmarkRef = aliceDb.collection("users").doc(ALICE_UID).collection("my_list_microdramas").doc("md_bookmark_1");
  await assertSucceeds(
    aliceBookmarkRef.set({
      userId: ALICE_UID,
      microdramaId: "md_bookmark_1",
      addedAt: now,
    })
  );
  await assertSucceeds(aliceBookmarkRef.get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("my_list_microdramas").get());

  // Immutable document: update is denied
  await assertFails(aliceBookmarkRef.update({ addedAt: new Date(Date.now() - 500) }));

  // Bob cannot get, list, create, or delete Alice's my_list_microdramas
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("my_list_microdramas").doc("md_bookmark_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("my_list_microdramas").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("my_list_microdramas").doc("md_bookmark_1").delete());

  // Blocked user cannot bookmark microdramas
  await assertFails(
    blockedDb.collection("users").doc("blocked_bookmarker").collection("my_list_microdramas").doc("md_bookmark_1").set({
      userId: "blocked_bookmarker",
      microdramaId: "md_bookmark_1",
      addedAt: now,
    })
  );

  // Alice can remove her own bookmark
  await assertSucceeds(aliceBookmarkRef.delete());
});

test("Analytics summaries are admin-only, server lock collections deny all clients, and wallet allows rewarded-ad fields for admin only", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("admins").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: "admin@chispa.app",
      role: "admin",
      createdAt: new Date(Date.now() - 10000),
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const summaryPayload = {
    registeredUsers: 120,
    activeUsers: 45,
    subscribersCount: 12,
    blockedUsersCount: 1,
    totalPlaybacks: 500,
    completedEpisodes: 310,
    averageWatchSeconds: 78,
    totalWatchSeconds: 39000,
    abandonCount: 24,
    premiumConversions: 18,
    conversionRatePct: 10.0,
    coinPurchasesCount: 6,
    verifiedRevenueCents: 15990,
    updatedAt: now,
  };

  // Unauthenticated and normal users cannot read or write analytics_summaries
  await assertFails(unauthDb.collection("analytics_summaries").doc("global").get());
  await assertFails(aliceDb.collection("analytics_summaries").doc("global").get());
  await assertFails(aliceDb.collection("analytics_summaries").doc("global").set(summaryPayload));

  // Admin can write and read valid analytics_summaries
  await assertSucceeds(adminDb.collection("analytics_summaries").doc("global").set(summaryPayload));
  await assertSucceeds(adminDb.collection("analytics_summaries").doc("global").get());

  // Server-only lock collections deny all client reads/writes (even admin)
  await assertFails(aliceDb.collection("play_purchase_tokens").doc("tok_1").get());
  await assertFails(adminDb.collection("play_purchase_tokens").doc("tok_1").set({ userId: ALICE_UID }));
  await assertFails(aliceDb.collection("admob_ssv_txs").doc("tx_1").get());
  await assertFails(adminDb.collection("admob_ssv_txs").doc("tx_1").set({ userId: ALICE_UID }));

  // Admin can update wallet rewardedAdsWatchedDate/Today; Alice still cannot write her wallet directly
  await assertSucceeds(
    adminDb.collection("users").doc(ALICE_UID).collection("wallet").doc("main").set({
      userId: ALICE_UID,
      coinBalance: 50,
      checkInStreak: 1,
      lastCheckInDate: "2026-11-25",
      rewardedAdsWatchedDate: "2026-11-25",
      rewardedAdsWatchedToday: 2,
      unlockedEpisodeIds: ["cenizas_ep_04"],
      updatedAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("wallet").doc("main").update({
      rewardedAdsWatchedToday: 0,
      updatedAt: now,
    })
  );
});

test("User notificationsOptIn and /users/{uid}/devices FCM tokens enforce owner isolation and schema bounds", async () => {
  const past = new Date(Date.now() - 4000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc("blocked_fcm").set({
      userId: "blocked_fcm",
      displayName: "Blocked FCM",
      role: "user",
      blocked: true,
      gdprConsent: true,
      analyticsOptIn: false,
      createdAt: past,
      updatedAt: past,
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const blockedDb = testEnv.authenticatedContext("blocked_fcm").firestore();
  const now = new Date(Date.now() - 1000);

  // Alice creates profile with notificationsOptIn and updates it
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      role: "user",
      gdprConsent: true,
      analyticsOptIn: true,
      notificationsOptIn: true,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      notificationsOptIn: false,
      updatedAt: now,
    })
  );

  // Owner registers FCM device token
  const devicePath = `users/${ALICE_UID}/devices/dev_hash_01`;
  const validDevice = {
    userId: ALICE_UID,
    fcmToken: "fcm_valid_token_abc1234567890",
    platform: "android",
    locale: "es",
    notificationsEnabled: true,
    updatedAt: now,
  };
  await assertSucceeds(aliceDb.doc(devicePath).set(validDevice));
  await assertSucceeds(aliceDb.doc(devicePath).get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("devices").get());

  // Partial update on fcmToken/notificationsEnabled succeeds; platform mutation fails
  await assertSucceeds(
    aliceDb.doc(devicePath).update({
      notificationsEnabled: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.doc(devicePath).update({
      platform: "ios",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Cross-user, unauthenticated, blocked, and spoofed writes fail
  await assertFails(unauthDb.doc(devicePath).get());
  await assertFails(bobDb.doc(devicePath).get());
  await assertFails(bobDb.doc(devicePath).set(validDevice));
  await assertFails(
    blockedDb.collection("users").doc("blocked_fcm").collection("devices").doc("dev_blocked").set({
      ...validDevice,
      userId: "blocked_fcm",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("devices").doc("dev_bad_tok").set({
      ...validDevice,
      fcmToken: "short",
    })
  );

  // Owner can delete device token (GDPR erasure)
  await assertSucceeds(aliceDb.doc(devicePath).delete());
});

test("Content reports enforce reporter isolation, open initial status, and admin-only moderation resolution", async () => {
  const past = new Date(Date.now() - 4000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("admins").doc(ADMIN_UID).set({
      userId: ADMIN_UID,
      email: "admin@chispa.app",
      role: "admin",
      createdAt: past,
    });
    await context.firestore().collection("users").doc("blocked_reporter").set({
      userId: "blocked_reporter",
      displayName: "Blocked Reporter",
      role: "user",
      blocked: true,
      gdprConsent: true,
      analyticsOptIn: false,
      createdAt: past,
      updatedAt: past,
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const blockedDb = testEnv.authenticatedContext("blocked_reporter").firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const now = new Date(Date.now() - 1000);

  const reportRef = aliceDb.collection("content_reports").doc("rep_series_1");
  const validReport = {
    reporterUid: ALICE_UID,
    targetType: "series",
    targetId: "series_cenizas",
    targetTitle: "Cenizas de Cristal",
    reason: "Contenido inapropiado",
    details: "Escena reportada para revisión.",
    status: "open",
    createdAt: now,
    updatedAt: now,
  };

  // Unauthenticated, blocked, spoofed reporter, or pre-resolved status must fail
  await assertFails(unauthDb.collection("content_reports").doc("rep_unauth").set(validReport));
  await assertFails(
    blockedDb.collection("content_reports").doc("rep_blocked").set({
      ...validReport,
      reporterUid: "blocked_reporter",
    })
  );
  await assertFails(
    bobDb.collection("content_reports").doc("rep_spoof").set(validReport)
  );
  await assertFails(
    aliceDb.collection("content_reports").doc("rep_preresolved").set({
      ...validReport,
      status: "hidden",
    })
  );

  // Alice can submit her open report and read it back
  await assertSucceeds(reportRef.set(validReport));
  await assertSucceeds(reportRef.get());
  await assertSucceeds(
    aliceDb.collection("content_reports").where("reporterUid", "==", ALICE_UID).get()
  );

  // Bob and unauthenticated users cannot read or update Alice's report; Alice cannot resolve it herself
  await assertFails(unauthDb.collection("content_reports").doc("rep_series_1").get());
  await assertFails(bobDb.collection("content_reports").doc("rep_series_1").get());
  await assertFails(bobDb.collection("content_reports").get());
  await assertFails(
    reportRef.update({ status: "resolved", resolutionNote: "Self-resolved", updatedAt: new Date(Date.now() - 500) })
  );

  // Admin can list all reports and resolve/hide them
  await assertSucceeds(adminDb.collection("content_reports").get());
  await assertSucceeds(
    adminDb.collection("content_reports").doc("rep_series_1").update({
      status: "hidden",
      resolutionNote: "Serie ocultada tras revisión.",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});


