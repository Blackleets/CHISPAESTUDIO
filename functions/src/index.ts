import { createHash, verify as cryptoVerify } from "node:crypto";
import * as admin from "firebase-admin";
import { getFirestore, Timestamp, FieldValue } from "firebase-admin/firestore";
import { onDocumentCreated, onDocumentWritten } from "firebase-functions/v2/firestore";
import { onRequest } from "firebase-functions/v2/https";
import { defineSecret } from "firebase-functions/params";
import { google } from "googleapis";
import Stripe from "stripe";

if (!admin.apps.length) {
  admin.initializeApp();
}

const FIRESTORE_DATABASE_ID = "ai-studio-android-chispa-9ae75653-b52d-495c-b6fe-96c43b21b6cd";
const db = getFirestore(admin.app(), FIRESTORE_DATABASE_ID);

const PRIMARY_PLAY_PACKAGE = "com.aistudio.chispa.vrmkqp";
const OWNER_ADMIN_EMAIL = "leerenmos@gmail.com";

const STRIPE_SECRET_KEY = defineSecret("STRIPE_SECRET_KEY");
const STRIPE_WEBHOOK_SECRET = defineSecret("STRIPE_WEBHOOK_SECRET");

function tokenDocId(purchaseToken: string): string {
  return createHash("sha256").update(purchaseToken).digest("hex");
}

function getPlayPublisherClient() {
  const auth = new google.auth.GoogleAuth({
    scopes: ["https://www.googleapis.com/auth/androidpublisher"],
  });
  return google.androidpublisher({ version: "v3", auth });
}

function isAllowedPlayPackage(packageName: string): boolean {
  const clean = packageName.trim();
  if (!clean) return false;
  const extras = (process.env.EXTRA_PLAY_PACKAGE_NAMES || "")
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean);
  return clean === PRIMARY_PLAY_PACKAGE || extras.includes(clean);
}

interface VerifiedRequestIdentity {
  uid: string;
  email: string;
  emailVerified: boolean;
}

async function verifyAuthAndAppCheck(
  req: { headers: Record<string, string | string[] | undefined> },
  res: { status: (code: number) => { json: (body: unknown) => void } }
): Promise<VerifiedRequestIdentity | null> {
  const authHeaderRaw = req.headers.authorization;
  const authHeader = Array.isArray(authHeaderRaw) ? authHeaderRaw[0] || "" : authHeaderRaw || "";
  if (!authHeader.startsWith("Bearer ")) {
    res.status(401).json({ verified: false, error: "Missing Firebase ID token" });
    return null;
  }

  const appCheckHeaderRaw = req.headers["x-firebase-appcheck"];
  const appCheckToken = (
    Array.isArray(appCheckHeaderRaw) ? appCheckHeaderRaw[0] || "" : appCheckHeaderRaw || ""
  ).trim();
  const requireAppCheck = process.env.REQUIRE_APP_CHECK === "true";

  if (!appCheckToken && requireAppCheck) {
    res.status(401).json({ verified: false, error: "Missing Firebase App Check token" });
    return null;
  }

  if (appCheckToken) {
    try {
      await admin.appCheck().verifyToken(appCheckToken);
    } catch {
      res.status(401).json({ verified: false, error: "Invalid Firebase App Check token" });
      return null;
    }
  }

  try {
    const decoded = await admin.auth().verifyIdToken(authHeader.slice("Bearer ".length).trim());
    return {
      uid: decoded.uid,
      email: String(decoded.email || ""),
      emailVerified: Boolean(decoded.email_verified),
    };
  } catch {
    res.status(401).json({ verified: false, error: "Invalid Firebase ID token" });
    return null;
  }
}

async function isAdminIdentity(identity: VerifiedRequestIdentity): Promise<boolean> {
  if (identity.email === OWNER_ADMIN_EMAIL && identity.emailVerified) {
    return true;
  }
  const adminSnap = await db.collection("admins").doc(identity.uid).get();
  return adminSnap.exists;
}

let cachedAdMobKeys: { keys: Record<string, string>; fetchedAtMs: number } | null = null;

async function getAdMobVerifierKeys(): Promise<Record<string, string>> {
  const now = Date.now();
  if (cachedAdMobKeys && now - cachedAdMobKeys.fetchedAtMs < 6 * 3_600_000) {
    return cachedAdMobKeys.keys;
  }
  const resp = await fetch("https://www.gstatic.com/admob/reward/verifier-keys.json", {
    signal: AbortSignal.timeout(10_000),
  });
  if (!resp.ok) {
    throw new Error(`Failed to fetch AdMob verifier keys: HTTP ${resp.status}`);
  }
  const body = (await resp.json()) as {
    keys?: Array<{ keyId: number | string; pem?: string }>;
  };
  const keyMap: Record<string, string> = {};
  for (const entry of body.keys || []) {
    if (entry.keyId != null && entry.pem) {
      keyMap[String(entry.keyId)] = entry.pem;
    }
  }
  cachedAdMobKeys = { keys: keyMap, fetchedAtMs: now };
  return keyMap;
}

/**
 * Verifies a Google Play Billing purchase (SUBS or INAPP) server-side via Google Play Developer API,
 * enforces packageName allowlist + App Check + atomic anti-replay lock on play_purchase_tokens,
 * acknowledges the purchase if pending, and activates entitlement/coins idempotently in Firestore.
 */
export const verifyGooglePlayPurchase = onRequest({ cors: true }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ verified: false, error: "Method not allowed" });
    return;
  }

  const identity = await verifyAuthAndAppCheck(req, res);
  if (!identity) return;
  const uid = identity.uid;

  const {
    packageName,
    productId,
    purchaseToken,
    itemType,
    itemId,
    amountCents,
    paymentId,
  } = req.body || {};

  const cleanPackage = String(packageName || "").trim();
  const cleanProductId = String(productId || "").trim();
  const cleanToken = String(purchaseToken || "").trim();

  if (!cleanPackage || !cleanProductId || !cleanToken) {
    res.status(400).json({ verified: false, error: "Missing required Play receipt fields" });
    return;
  }

  if (!isAllowedPlayPackage(cleanPackage)) {
    res.status(403).json({ verified: false, error: "Package name no autorizado para verificación" });
    return;
  }

  try {
    const publisher = getPlayPublisherClient();
    const safeAmount = Math.max(0, Math.min(1000000, Number(amountCents || 0)));
    const tokenHash = tokenDocId(cleanToken);
    const tokenRef = db.collection("play_purchase_tokens").doc(tokenHash);
    const safePaymentId =
      typeof paymentId === "string" && paymentId.length > 0
        ? paymentId.replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 120)
        : `pay_play_${tokenHash.slice(0, 18)}`;

    // Pre-check cross-account token ownership before hitting Play API
    const preCheck = await tokenRef.get();
    if (preCheck.exists) {
      const preData = preCheck.data() || {};
      if (preData.userId && preData.userId !== uid) {
        res.status(409).json({
          verified: false,
          error: "Este recibo de Google Play ya fue reclamado por otra cuenta.",
        });
        return;
      }
      if (itemType !== "subscription" && preData.credited === true && preData.userId === uid) {
        res.status(200).json({
          verified: true,
          idempotent: true,
          entitlement: String(preData.entitlement || itemType || "episode"),
          itemId: String(preData.itemId || itemId || cleanProductId),
        });
        return;
      }
    }

    if (itemType === "subscription") {
      const subResp = await publisher.purchases.subscriptionsv2.get({
        packageName: cleanPackage,
        token: cleanToken,
      });

      const subData = subResp.data;
      const state = subData.subscriptionState || "";
      const isActive =
        state === "SUBSCRIPTION_STATE_ACTIVE" ||
        state === "SUBSCRIPTION_STATE_IN_GRACE_PERIOD";

      if (!isActive) {
        res.status(200).json({
          verified: false,
          message: `Suscripción en estado ${state || "PENDIENTE"}`,
        });
        return;
      }

      if (subData.acknowledgementState === "ACKNOWLEDGEMENT_STATE_PENDING") {
        await publisher.purchases.subscriptions.acknowledge({
          packageName: cleanPackage,
          subscriptionId: cleanProductId,
          token: cleanToken,
          requestBody: {},
        });
      }

      const firstItem = subData.lineItems?.[0];
      const expiryIso = firstItem?.expiryTime;
      const endDate = expiryIso
        ? Timestamp.fromDate(new Date(expiryIso))
        : Timestamp.fromMillis(Date.now() + (itemId === "annual" ? 365 : 30) * 86_400_000);

      const plan = itemId === "annual" || cleanProductId.includes("annual") ? "annual" : "monthly";
      const subDocId = `sub_${plan}`;
      const payRef = db.collection("users").doc(uid).collection("payments").doc(safePaymentId);
      const subRef = db.collection("users").doc(uid).collection("subscriptions").doc(subDocId);

      await db.runTransaction(async (tx) => {
        const lockSnap = await tx.get(tokenRef);
        const lockData = lockSnap.data() || {};
        if (lockSnap.exists && lockData.userId && lockData.userId !== uid) {
          throw new Error("CROSS_ACCOUNT_REPLAY");
        }
        tx.set(
          tokenRef,
          {
            userId: uid,
            packageName: cleanPackage,
            productId: cleanProductId,
            entitlement: "subscription",
            plan,
            subDocId,
            credited: true,
            status: "verified",
            updatedAt: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
        tx.set(
          payRef,
          {
            userId: uid,
            amountCents: safeAmount,
            currency: "EUR",
            status: "verified",
            providerReference: `play_billing_${cleanToken}`.slice(0, 980),
            itemType: "subscription",
            itemId: plan,
            createdAt: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
        tx.set(
          subRef,
          {
            userId: uid,
            plan,
            status: "active",
            startDate: FieldValue.serverTimestamp(),
            endDate,
          },
          { merge: true }
        );
      });

      res.status(200).json({ verified: true, entitlement: "subscription", plan });
      return;
    }

    // One-time INAPP purchase: either single episode or coin pack
    const prodResp = await publisher.purchases.products.get({
      packageName: cleanPackage,
      productId: cleanProductId,
      token: cleanToken,
    });
    const prodData = prodResp.data;
    if (prodData.purchaseState !== 0) {
      res.status(200).json({
        verified: false,
        message: "Compra pendiente de liquidación en Google Play.",
      });
      return;
    }

    if (prodData.acknowledgementState === 0) {
      await publisher.purchases.products.acknowledge({
        packageName: cleanPackage,
        productId: cleanProductId,
        token: cleanToken,
        requestBody: {},
      });
    }

    const isCoinsPack = itemType === "coins" || cleanProductId.startsWith("chispa_coins_");
    const resolvedItemType = isCoinsPack ? "coins" : "episode";
    const resolvedItemId = String(itemId || cleanProductId).trim().slice(0, 128);
    const payRef = db.collection("users").doc(uid).collection("payments").doc(safePaymentId);
    const walletRef = db.collection("users").doc(uid).collection("wallet").doc("main");

    const coinsMap: Record<string, number> = {
      coins_100: 100,
      chispa_coins_100: 100,
      coins_500: 500,
      chispa_coins_500: 500,
      coins_1200: 1200,
      chispa_coins_1200: 1200,
    };

    const outcome = await db.runTransaction(async (tx) => {
      const lockSnap = await tx.get(tokenRef);
      const lockData = lockSnap.data() || {};
      if (lockSnap.exists && lockData.userId && lockData.userId !== uid) {
        throw new Error("CROSS_ACCOUNT_REPLAY");
      }
      if (lockSnap.exists && lockData.credited === true) {
        return { alreadyCredited: true };
      }

      const walletSnap = await tx.get(walletRef);
      const existing = walletSnap.data() || {};

      tx.set(
        tokenRef,
        {
          userId: uid,
          packageName: cleanPackage,
          productId: cleanProductId,
          entitlement: resolvedItemType,
          itemId: resolvedItemId,
          credited: true,
          status: "verified",
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );

      tx.set(
        payRef,
        {
          userId: uid,
          amountCents: safeAmount,
          currency: "EUR",
          status: "verified",
          providerReference: `play_billing_${cleanToken}`.slice(0, 980),
          itemType: resolvedItemType,
          itemId: resolvedItemId,
          createdAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );

      if (isCoinsPack) {
        const coinsToCredit = coinsMap[resolvedItemId] ?? coinsMap[cleanProductId] ?? 100;
        const nextBalance = Math.min(1_000_000, Number(existing.coinBalance || 0) + coinsToCredit);
        tx.set(
          walletRef,
          {
            userId: uid,
            coinBalance: nextBalance,
            checkInStreak: Number(existing.checkInStreak || 0),
            lastCheckInDate: String(existing.lastCheckInDate || ""),
            rewardedAdsWatchedDate: String(existing.rewardedAdsWatchedDate || ""),
            rewardedAdsWatchedToday: Number(existing.rewardedAdsWatchedToday || 0),
            unlockedEpisodeIds: Array.isArray(existing.unlockedEpisodeIds)
              ? existing.unlockedEpisodeIds
              : [],
            updatedAt: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
      } else if (resolvedItemId) {
        const prevUnlocked: string[] = Array.isArray(existing.unlockedEpisodeIds)
          ? existing.unlockedEpisodeIds.map(String)
          : [];
        const nextUnlocked = prevUnlocked.includes(resolvedItemId)
          ? prevUnlocked
          : [...prevUnlocked, resolvedItemId].slice(0, 1000);
        tx.set(
          walletRef,
          {
            userId: uid,
            coinBalance: Number(existing.coinBalance || 0),
            checkInStreak: Number(existing.checkInStreak || 0),
            lastCheckInDate: String(existing.lastCheckInDate || ""),
            rewardedAdsWatchedDate: String(existing.rewardedAdsWatchedDate || ""),
            rewardedAdsWatchedToday: Number(existing.rewardedAdsWatchedToday || 0),
            unlockedEpisodeIds: nextUnlocked,
            updatedAt: FieldValue.serverTimestamp(),
          },
          { merge: true }
        );
      }

      return { alreadyCredited: false };
    });

    // Consume INAPP token only after persisting entitlement/coins in Firestore
    if (!outcome.alreadyCredited) {
      try {
        await publisher.purchases.products.consume({
          packageName: cleanPackage,
          productId: cleanProductId,
          token: cleanToken,
        });
      } catch {
        // Non-fatal: client can also consume idempotently on Verified response
      }
    }

    res.status(200).json({
      verified: true,
      idempotent: outcome.alreadyCredited,
      entitlement: resolvedItemType,
      itemId: resolvedItemId,
    });
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : "Play Developer API verification error";
    if (msg === "CROSS_ACCOUNT_REPLAY") {
      res.status(409).json({
        verified: false,
        error: "Este recibo de Google Play ya fue reclamado por otra cuenta.",
      });
      return;
    }
    res.status(500).json({ verified: false, error: msg });
  }
});

/**
 * Claims today's 7-day check-in coin bonus server-side into users/{uid}/wallet/main.
 */
export const claimDailyCheckIn = onRequest({ cors: true }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method not allowed" });
    return;
  }
  const identity = await verifyAuthAndAppCheck(req, res);
  if (!identity) return;
  const uid = identity.uid;

  const now = new Date();
  const todayDate = now.toISOString().slice(0, 10);
  const yesterdayDate = new Date(now.getTime() - 86_400_000).toISOString().slice(0, 10);
  const ladder = [10, 15, 20, 25, 30, 40, 60];
  const walletRef = db.collection("users").doc(uid).collection("wallet").doc("main");

  const result = await db.runTransaction(async (tx) => {
    const snap = await tx.get(walletRef);
    const data = snap.data() || {};
    const prevDate = String(data.lastCheckInDate || "");
    const prevStreak = Number(data.checkInStreak || 0);
    const prevBalance = Number(data.coinBalance || 0);
    const unlocked = Array.isArray(data.unlockedEpisodeIds) ? data.unlockedEpisodeIds : [];

    if (prevDate === todayDate) {
      return { grantedCoins: 0, checkInStreak: prevStreak, coinBalance: prevBalance };
    }
    const nextStreak = prevDate === yesterdayDate ? (prevStreak % 7) + 1 : 1;
    const reward = ladder[Math.min(Math.max(nextStreak - 1, 0), ladder.length - 1)];
    const nextBalance = Math.min(1_000_000, prevBalance + reward);

    tx.set(
      walletRef,
      {
        userId: uid,
        coinBalance: nextBalance,
        checkInStreak: nextStreak,
        lastCheckInDate: todayDate,
        rewardedAdsWatchedDate: String(data.rewardedAdsWatchedDate || ""),
        rewardedAdsWatchedToday: Number(data.rewardedAdsWatchedToday || 0),
        unlockedEpisodeIds: unlocked,
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    return { grantedCoins: reward, checkInStreak: nextStreak, coinBalance: nextBalance };
  });

  res.status(200).json(result);
});

/**
 * Atomically spends Chispas coins using authoritative Firestore episode/config pricing
 * (ignoring any client-supplied coinCost) to unlock a premium episode in users/{uid}/wallet/main.
 */
export const unlockEpisodeWithCoins = onRequest({ cors: true }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method not allowed" });
    return;
  }
  const identity = await verifyAuthAndAppCheck(req, res);
  if (!identity) return;
  const uid = identity.uid;

  const episodeId = String(req.body?.episodeId || "").trim();
  if (!episodeId || !/^[a-zA-Z0-9_-]{1,128}$/.test(episodeId)) {
    res.status(400).json({ error: "Identificador de episodio inválido" });
    return;
  }

  const walletRef = db.collection("users").doc(uid).collection("wallet").doc("main");
  const episodeRef = db.collection("episodes").doc(episodeId);
  const configRef = db.collection("app_config").doc("monetization");

  try {
    const outcome = await db.runTransaction(async (tx) => {
      const [walletSnap, episodeSnap, configSnap] = await Promise.all([
        tx.get(walletRef),
        tx.get(episodeRef),
        tx.get(configRef),
      ]);

      if (!episodeSnap.exists) {
        throw new Error("EPISODE_NOT_FOUND");
      }
      const epData = episodeSnap.data() || {};
      if (epData.visibility !== "public") {
        throw new Error("EPISODE_NOT_PUBLIC");
      }

      const walletData = walletSnap.data() || {};
      const balance = Number(walletData.coinBalance || 0);
      const unlocked: string[] = Array.isArray(walletData.unlockedEpisodeIds)
        ? walletData.unlockedEpisodeIds.map(String)
        : [];

      if (!epData.premium || unlocked.includes(episodeId)) {
        return { coinBalance: balance, chargedCoins: 0 };
      }

      const configData = configSnap.data() || {};
      const defaultCost = Number(configData.defaultEpisodeCoinCost || 20);
      const epCostRaw = Number(epData.coinCost || 0);
      const authoritativeCost = Math.max(
        1,
        Math.min(5000, epCostRaw > 0 ? epCostRaw : defaultCost > 0 ? defaultCost : 20)
      );

      if (balance < authoritativeCost) {
        throw new Error("INSUFFICIENT_COINS");
      }

      const nextBalance = balance - authoritativeCost;
      tx.set(
        walletRef,
        {
          userId: uid,
          coinBalance: nextBalance,
          checkInStreak: Number(walletData.checkInStreak || 0),
          lastCheckInDate: String(walletData.lastCheckInDate || ""),
          rewardedAdsWatchedDate: String(walletData.rewardedAdsWatchedDate || ""),
          rewardedAdsWatchedToday: Number(walletData.rewardedAdsWatchedToday || 0),
          unlockedEpisodeIds: [...unlocked, episodeId].slice(0, 1000),
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );

      return { coinBalance: nextBalance, chargedCoins: authoritativeCost };
    });

    res.status(200).json({
      unlocked: true,
      episodeId,
      coinBalance: outcome.coinBalance,
      chargedCoins: outcome.chargedCoins,
    });
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : "Error";
    if (msg === "INSUFFICIENT_COINS") {
      res.status(400).json({ error: "Saldo de Chispas insuficiente" });
    } else if (msg === "EPISODE_NOT_FOUND") {
      res.status(404).json({ error: "Episodio no encontrado" });
    } else if (msg === "EPISODE_NOT_PUBLIC") {
      res.status(403).json({ error: "Episodio no disponible" });
    } else {
      res.status(500).json({ error: msg });
    }
  }
});

/**
 * Atomically enforces the server-side daily rewarded-ad quota and persists
 * rewarded-ad episode unlocks into users/{uid}/wallet/main.
 */
export const syncRewardedAdUnlock = onRequest({ cors: true }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method not allowed" });
    return;
  }
  const identity = await verifyAuthAndAppCheck(req, res);
  if (!identity) return;
  const uid = identity.uid;

  const episodeId = String(req.body?.episodeId || "").trim();
  if (!episodeId || !/^[a-zA-Z0-9_-]{1,128}$/.test(episodeId)) {
    res.status(400).json({ error: "Identificador de episodio inválido" });
    return;
  }

  const todayDate = new Date().toISOString().slice(0, 10);
  const walletRef = db.collection("users").doc(uid).collection("wallet").doc("main");
  const episodeRef = db.collection("episodes").doc(episodeId);
  const configRef = db.collection("app_config").doc("monetization");

  try {
    const result = await db.runTransaction(async (tx) => {
      const [walletSnap, episodeSnap, configSnap] = await Promise.all([
        tx.get(walletRef),
        tx.get(episodeRef),
        tx.get(configRef),
      ]);

      if (!episodeSnap.exists || episodeSnap.data()?.visibility !== "public") {
        throw new Error("EPISODE_UNAVAILABLE");
      }

      const configData = configSnap.data() || {};
      if (configData.rewardedAdsEnabled === false) {
        throw new Error("REWARDED_ADS_DISABLED");
      }
      const dailyLimit = Math.max(1, Math.min(50, Number(configData.dailyRewardedAdLimit || 5)));

      const walletData = walletSnap.data() || {};
      const unlocked: string[] = Array.isArray(walletData.unlockedEpisodeIds)
        ? walletData.unlockedEpisodeIds.map(String)
        : [];
      const storedDate = String(walletData.rewardedAdsWatchedDate || "");
      const watchedToday = storedDate === todayDate ? Number(walletData.rewardedAdsWatchedToday || 0) : 0;

      if (unlocked.includes(episodeId)) {
        return { rewardedAdsWatchedToday: watchedToday, dailyLimit, alreadyUnlocked: true };
      }

      if (watchedToday >= dailyLimit) {
        throw new Error("DAILY_LIMIT_REACHED");
      }

      const nextCount = watchedToday + 1;
      tx.set(
        walletRef,
        {
          userId: uid,
          coinBalance: Number(walletData.coinBalance || 0),
          checkInStreak: Number(walletData.checkInStreak || 0),
          lastCheckInDate: String(walletData.lastCheckInDate || ""),
          rewardedAdsWatchedDate: todayDate,
          rewardedAdsWatchedToday: nextCount,
          unlockedEpisodeIds: [...unlocked, episodeId].slice(0, 1000),
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );

      return { rewardedAdsWatchedToday: nextCount, dailyLimit, alreadyUnlocked: false };
    });

    res.status(200).json({
      unlocked: true,
      episodeId,
      rewardedAdsWatchedDate: todayDate,
      rewardedAdsWatchedToday: result.rewardedAdsWatchedToday,
      dailyLimit: result.dailyLimit,
    });
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : "Error";
    if (msg === "DAILY_LIMIT_REACHED") {
      res.status(429).json({ error: "Has alcanzado el límite diario de anuncios con recompensa." });
    } else if (msg === "REWARDED_ADS_DISABLED") {
      res.status(403).json({ error: "Los anuncios con recompensa están desactivados temporalmente." });
    } else if (msg === "EPISODE_UNAVAILABLE") {
      res.status(404).json({ error: "Episodio no disponible para desbloquear." });
    } else {
      res.status(500).json({ error: msg });
    }
  }
});

/**
 * Verifies Google AdMob Server-Side Verification (SSV) GET callbacks using Google's ECDSA
 * verifier keys and atomically deduplicates transaction_id before crediting rewards.
 */
export const admobRewardedSsvWebhook = onRequest(async (req, res) => {
  if (req.method !== "GET") {
    res.status(405).send("Method not allowed");
    return;
  }

  const rawUrl = req.originalUrl || req.url || "";
  const queryStart = rawUrl.indexOf("?");
  const rawQuery = queryStart >= 0 ? rawUrl.slice(queryStart + 1) : "";
  const sigMarker = "&signature=";
  const sigIndex = rawQuery.indexOf(sigMarker);
  if (sigIndex <= 0) {
    res.status(400).send("Missing AdMob SSV signature");
    return;
  }

  const signedPayload = rawQuery.slice(0, sigIndex);
  const params = new URLSearchParams(rawQuery);
  const signatureB64Url = (params.get("signature") || "").trim();
  const keyId = (params.get("key_id") || "").trim();
  const transactionId = (params.get("transaction_id") || "").trim();
  const userId = (params.get("user_id") || "").trim();
  const customEpisodeId = (params.get("custom_data") || "").trim();
  const rewardAmount = Math.max(0, Math.min(500, Number(params.get("reward_amount") || 0)));

  if (!signatureB64Url || !keyId || !transactionId || !userId) {
    res.status(400).send("Missing required SSV parameters");
    return;
  }

  try {
    const keys = await getAdMobVerifierKeys();
    const publicKeyPem = keys[keyId];
    if (!publicKeyPem) {
      res.status(403).send("Unknown AdMob SSV key_id");
      return;
    }

    const signatureBuf = Buffer.from(signatureB64Url, "base64url");
    const verified = cryptoVerify("sha256", Buffer.from(signedPayload, "utf8"), publicKeyPem, signatureBuf);
    if (!verified) {
      res.status(403).send("Invalid AdMob SSV signature");
      return;
    }

    const txRef = db.collection("admob_ssv_txs").doc(transactionId.replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 128));
    const walletRef = db.collection("users").doc(userId).collection("wallet").doc("main");
    const todayDate = new Date().toISOString().slice(0, 10);

    await db.runTransaction(async (tx) => {
      const seen = await tx.get(txRef);
      if (seen.exists) return;

      const walletSnap = await tx.get(walletRef);
      const data = walletSnap.data() || {};
      const prevUnlocked: string[] = Array.isArray(data.unlockedEpisodeIds)
        ? data.unlockedEpisodeIds.map(String)
        : [];
      const nextUnlocked =
        customEpisodeId && /^[a-zA-Z0-9_-]{1,128}$/.test(customEpisodeId) && !prevUnlocked.includes(customEpisodeId)
          ? [...prevUnlocked, customEpisodeId].slice(0, 1000)
          : prevUnlocked;
      const storedDate = String(data.rewardedAdsWatchedDate || "");
      const prevAdsToday = storedDate === todayDate ? Number(data.rewardedAdsWatchedToday || 0) : 0;

      tx.set(txRef, {
        userId,
        episodeId: customEpisodeId || "",
        rewardAmount,
        createdAt: FieldValue.serverTimestamp(),
      });

      tx.set(
        walletRef,
        {
          userId,
          coinBalance: Math.min(1_000_000, Number(data.coinBalance || 0) + (customEpisodeId ? 0 : rewardAmount)),
          checkInStreak: Number(data.checkInStreak || 0),
          lastCheckInDate: String(data.lastCheckInDate || ""),
          rewardedAdsWatchedDate: todayDate,
          rewardedAdsWatchedToday: Math.min(50, prevAdsToday + 1),
          unlockedEpisodeIds: nextUnlocked,
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    });

    res.status(200).send("OK");
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : "SSV verification error";
    res.status(500).send(msg);
  }
});

/**
 * Incrementally maintains /analytics_summaries/global whenever a new analytics_event is written,
 * avoiding full-collection scans on the client.
 */
export const onAnalyticsEventCreated = onDocumentCreated(
  {
    document: "analytics_events/{eventId}",
    database: FIRESTORE_DATABASE_ID,
  },
  async (event) => {
    const data = event.data?.data();
    if (!data) return;

    const eventType = String(data.eventType || "");
    const seriesId = String(data.seriesId || "").trim();
    const episodeId = String(data.episodeId || "").trim();
    const watchedSeconds = Math.max(0, Math.min(3600, Number(data.watchedSeconds || 0)));

    const summaryRef = db.collection("analytics_summaries").doc("global");
    const updates: Record<string, unknown> = {
      totalWatchSeconds: FieldValue.increment(watchedSeconds),
      updatedAt: FieldValue.serverTimestamp(),
    };

    if (eventType === "episode_start") {
      updates.totalPlaybacks = FieldValue.increment(1);
    } else if (eventType === "episode_complete") {
      updates.completedEpisodes = FieldValue.increment(1);
    } else if (eventType === "episode_abandon") {
      updates.abandonCount = FieldValue.increment(1);
    }

    if (seriesId && /^[a-zA-Z0-9_-]{1,80}$/.test(seriesId)) {
      updates[`popularSeriesMap.${seriesId}`] = FieldValue.increment(1);
    }

    const epMatch = /_ep_(\d+)$/.exec(episodeId);
    if (epMatch && (eventType === "episode_start" || eventType === "episode_complete")) {
      updates[`retentionByEpisode.${epMatch[1]}`] = FieldValue.increment(1);
    }

    await summaryRef.set(updates, { merge: true });
  }
);

/**
 * Admin-only server aggregation endpoint: computes accurate KPIs with Firestore count() and
 * collectionGroup queries without scanning user subcollections from the mobile app,
 * caches the result in /analytics_summaries/global, and returns the summary payload.
 */
export const getAdminAnalyticsSummary = onRequest({ cors: true }, async (req, res) => {
  if (req.method !== "POST" && req.method !== "GET") {
    res.status(405).json({ error: "Method not allowed" });
    return;
  }
  const identity = await verifyAuthAndAppCheck(req, res);
  if (!identity) return;
  if (!(await isAdminIdentity(identity))) {
    res.status(403).json({ error: "Solo administradores pueden consultar analítica global." });
    return;
  }

  try {
    const [
      usersCountSnap,
      blockedCountSnap,
      startsCountSnap,
      completesCountSnap,
      abandonsCountSnap,
      verifiedPaymentsSnap,
      activeSubsSnap,
      recentEventsSnap,
      episodesSnap,
    ] = await Promise.all([
      db.collection("users").count().get(),
      db.collection("users").where("blocked", "==", true).count().get(),
      db.collection("analytics_events").where("eventType", "==", "episode_start").count().get(),
      db.collection("analytics_events").where("eventType", "==", "episode_complete").count().get(),
      db.collection("analytics_events").where("eventType", "==", "episode_abandon").count().get(),
      db.collectionGroup("payments").where("status", "==", "verified").limit(2000).get(),
      db.collectionGroup("subscriptions").where("status", "==", "active").limit(2000).get(),
      db.collection("analytics_events").orderBy("createdAt", "desc").limit(1000).get(),
      db.collection("episodes").limit(1000).get(),
    ]);

    const episodeById = new Map<string, { seriesId: string; episodeNumber: number }>();
    for (const doc of episodesSnap.docs) {
      const d = doc.data();
      episodeById.set(doc.id, {
        seriesId: String(d.seriesId || ""),
        episodeNumber: Number(d.episodeNumber || 0),
      });
    }

    let verifiedRevenueCents = 0;
    let coinPurchasesCount = 0;
    const convertedUsers = new Set<string>();
    const activeSubscriberUsers = new Set<string>();
    const revenueBySeriesMap: Record<string, number> = {};

    for (const payDoc of verifiedPaymentsSnap.docs) {
      const pay = payDoc.data();
      const amount = Number(pay.amountCents || 0);
      const userId = String(pay.userId || "");
      const itemType = String(pay.itemType || "");
      const itemId = String(pay.itemId || "");
      verifiedRevenueCents += amount;
      if (userId) convertedUsers.add(userId);
      if (itemType === "coins") coinPurchasesCount++;
      if (itemType === "episode") {
        const epMeta = episodeById.get(itemId);
        const sId = epMeta?.seriesId || itemId.split("_ep_")[0] || "unknown";
        revenueBySeriesMap[sId] = (revenueBySeriesMap[sId] || 0) + amount;
      }
    }

    for (const subDoc of activeSubsSnap.docs) {
      const userId = String(subDoc.data().userId || "");
      if (userId) {
        convertedUsers.add(userId);
        activeSubscriberUsers.add(userId);
      }
    }

    const activeUserIds = new Set<string>();
    let totalWatchSeconds = 0;
    let positiveWatchCount = 0;
    const retentionByEpisode: Record<string, number> = {};
    const popularSeriesMap: Record<string, number> = {};

    for (const evtDoc of recentEventsSnap.docs) {
      const evt = evtDoc.data();
      const uId = String(evt.userId || "");
      const eType = String(evt.eventType || "");
      const sId = String(evt.seriesId || "");
      const epId = String(evt.episodeId || "");
      const sec = Math.max(0, Number(evt.watchedSeconds || 0));
      if (uId) activeUserIds.add(uId);
      totalWatchSeconds += sec;
      if (sec > 0) positiveWatchCount++;

      if (sId) {
        popularSeriesMap[sId] = (popularSeriesMap[sId] || 0) + 1;
      }
      if (eType === "episode_start" || eType === "episode_complete") {
        const epMeta = episodeById.get(epId);
        const epNum =
          epMeta?.episodeNumber ||
          Number((/_ep_(\d+)$/.exec(epId) || [])[1] || 0);
        if (epNum > 0) {
          const k = String(epNum);
          retentionByEpisode[k] = (retentionByEpisode[k] || 0) + 1;
        }
      }
    }

    const registeredUsers = usersCountSnap.data().count;
    const blockedUsersCount = blockedCountSnap.data().count;
    const totalPlaybacks = startsCountSnap.data().count;
    const completedEpisodes = completesCountSnap.data().count;
    const abandonCount = abandonsCountSnap.data().count;
    const averageWatchSeconds = positiveWatchCount > 0 ? Math.round(totalWatchSeconds / positiveWatchCount) : 0;
    const subscribersCount = activeSubscriberUsers.size;
    const conversionRatePct =
      registeredUsers > 0 ? Math.min(100, (subscribersCount / registeredUsers) * 100) : 0;

    const payload = {
      registeredUsers,
      activeUsers: activeUserIds.size,
      subscribersCount,
      blockedUsersCount,
      totalPlaybacks,
      completedEpisodes,
      averageWatchSeconds,
      totalWatchSeconds,
      abandonCount,
      premiumConversions: convertedUsers.size,
      conversionRatePct,
      coinPurchasesCount,
      verifiedRevenueCents,
      retentionByEpisode,
      popularSeriesMap,
      revenueBySeriesMap,
      updatedAt: FieldValue.serverTimestamp(),
    };

    await db.collection("analytics_summaries").doc("global").set(payload, { merge: true });

    res.status(200).json({
      registeredUsers,
      activeUsers: activeUserIds.size,
      subscribersCount,
      blockedUsersCount,
      totalPlaybacks,
      completedEpisodes,
      averageWatchSeconds,
      totalWatchSeconds,
      abandonCount,
      premiumConversions: convertedUsers.size,
      conversionRatePct,
      coinPurchasesCount,
      verifiedRevenueCents,
      retentionByEpisode,
      popularSeriesMap,
      revenueBySeriesMap,
    });
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : "Error aggregating analytics";
    res.status(500).json({ error: msg });
  }
});

/**
 * Handles Google Play Real-Time Developer Notifications (Pub/Sub push) for subscription
 * renewals, cancellations, grace periods, and revocations.
 */
export const playRtdnWebhook = onRequest(async (req, res) => {
  try {
    const rawData = req.body?.message?.data;
    if (!rawData) {
      res.status(400).send("Missing Pub/Sub message.data");
      return;
    }
    const decoded = JSON.parse(Buffer.from(rawData, "base64").toString("utf8"));
    const packageName = String(decoded.packageName || "").trim();
    const subNotif = decoded.subscriptionNotification;
    const voidedNotif = decoded.voidedPurchaseNotification;

    const purchaseToken = subNotif?.purchaseToken || voidedNotif?.purchaseToken;
    if (!packageName || !purchaseToken || !isAllowedPlayPackage(packageName)) {
      res.status(200).send("Ignored non-purchase or unknown package RTDN event");
      return;
    }

    const tokenSnap = await db.collection("play_purchase_tokens").doc(tokenDocId(purchaseToken)).get();
    if (!tokenSnap.exists) {
      res.status(200).send("Unknown purchaseToken");
      return;
    }

    const { userId, subDocId } = tokenSnap.data() as { userId: string; subDocId?: string };
    if (voidedNotif && subDocId) {
      await db.collection("users").doc(userId).collection("subscriptions").doc(subDocId).set(
        { status: "cancelled" },
        { merge: true }
      );
      res.status(200).send("Voided purchase applied");
      return;
    }

    if (!subDocId) {
      res.status(200).send("OK");
      return;
    }

    const publisher = getPlayPublisherClient();
    const subResp = await publisher.purchases.subscriptionsv2.get({
      packageName,
      token: purchaseToken,
    });
    const state = subResp.data.subscriptionState || "";
    const firestoreStatus =
      state === "SUBSCRIPTION_STATE_ACTIVE" || state === "SUBSCRIPTION_STATE_IN_GRACE_PERIOD"
        ? "active"
        : state === "SUBSCRIPTION_STATE_CANCELED"
          ? "cancelled"
          : "expired";

    const expiryIso = subResp.data.lineItems?.[0]?.expiryTime;
    const updateData: Record<string, unknown> = { status: firestoreStatus };
    if (expiryIso) {
      updateData.endDate = Timestamp.fromDate(new Date(expiryIso));
    }

    await db.collection("users").doc(userId).collection("subscriptions").doc(subDocId).set(
      updateData,
      { merge: true }
    );
    res.status(200).send("OK");
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : "RTDN error";
    res.status(500).send(msg);
  }
});

/**
 * Creates a Stripe Checkout session linked to the authenticated Firebase UID (`client_reference_id`).
 */
export const createStripeCheckoutSession = onRequest(
  { cors: true, secrets: [STRIPE_SECRET_KEY] },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ error: "Method not allowed" });
      return;
    }
    const identity = await verifyAuthAndAppCheck(req, res);
    if (!identity) return;
    const uid = identity.uid;
    const email = identity.email || undefined;

    const { priceId, itemType, itemId, successUrl, cancelUrl } = req.body || {};
    if (!priceId || !successUrl || !cancelUrl) {
      res.status(400).json({ error: "Missing priceId, successUrl, or cancelUrl" });
      return;
    }

    const stripe = new Stripe(STRIPE_SECRET_KEY.value());
    const resolvedType = String(itemType || "subscription");
    const checkoutMode: Stripe.Checkout.SessionCreateParams.Mode =
      resolvedType === "subscription" ? "subscription" : "payment";
    const session = await stripe.checkout.sessions.create({
      mode: checkoutMode,
      customer_email: email,
      client_reference_id: uid,
      line_items: [{ price: String(priceId), quantity: 1 }],
      metadata: {
        uid,
        itemType: resolvedType,
        itemId: String(itemId || "monthly"),
      },
      success_url: String(successUrl),
      cancel_url: String(cancelUrl),
    });

    res.status(200).json({ url: session.url, sessionId: session.id });
  }
);

/**
 * Cryptographically verifies Stripe webhooks and idempotently activates VIP subscriptions,
 * coin pack balances, or single-episode unlocks in Firestore.
 */
export const stripeWebhook = onRequest(
  { secrets: [STRIPE_SECRET_KEY, STRIPE_WEBHOOK_SECRET] },
  async (req, res) => {
    const signature = req.headers["stripe-signature"];
    if (!signature || typeof signature !== "string") {
      res.status(400).send("Missing stripe-signature");
      return;
    }

    const stripe = new Stripe(STRIPE_SECRET_KEY.value());
    let event: Stripe.Event;
    try {
      event = stripe.webhooks.constructEvent(
        req.rawBody,
        signature,
        STRIPE_WEBHOOK_SECRET.value()
      );
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : "Invalid Stripe signature";
      res.status(400).send(`Webhook Error: ${msg}`);
      return;
    }

    if (event.type === "checkout.session.completed") {
      const session = event.data.object as Stripe.Checkout.Session;
      const uid = session.client_reference_id || session.metadata?.uid;
      const itemType = session.metadata?.itemType || "subscription";
      const itemId = session.metadata?.itemId || "monthly";
      const amountCents = Number(session.amount_total || 0);

      if (uid) {
        const payId = `pay_stripe_${session.id.slice(-18)}`;
        const payRef = db.collection("users").doc(uid).collection("payments").doc(payId);
        const walletRef = db.collection("users").doc(uid).collection("wallet").doc("main");

        const alreadyProcessed = await db.runTransaction(async (tx) => {
          const existingPay = await tx.get(payRef);
          if (existingPay.exists && existingPay.data()?.status === "verified") {
            return true;
          }

          let walletSnapData: Record<string, unknown> | undefined;
          if (itemType === "coins" || itemType === "episode") {
            const walletSnap = await tx.get(walletRef);
            walletSnapData = walletSnap.data() || {};
          }

          tx.set(
            payRef,
            {
              userId: uid,
              amountCents,
              currency: (session.currency || "eur").toUpperCase(),
              status: "verified",
              providerReference: `stripe_${session.id}`,
              itemType,
              itemId,
              createdAt: FieldValue.serverTimestamp(),
            },
            { merge: true }
          );

          if (itemType === "coins") {
            const coinsMap: Record<string, number> = {
              coins_100: 100,
              chispa_coins_100: 100,
              coins_500: 500,
              chispa_coins_500: 500,
              coins_1200: 1200,
              chispa_coins_1200: 1200,
            };
            const coinsToCredit = coinsMap[itemId] ?? 100;
            const prev = walletSnapData || {};
            tx.set(
              walletRef,
              {
                userId: uid,
                coinBalance: Math.min(1_000_000, Number(prev.coinBalance || 0) + coinsToCredit),
                checkInStreak: Number(prev.checkInStreak || 0),
                lastCheckInDate: String(prev.lastCheckInDate || ""),
                rewardedAdsWatchedDate: String(prev.rewardedAdsWatchedDate || ""),
                rewardedAdsWatchedToday: Number(prev.rewardedAdsWatchedToday || 0),
                unlockedEpisodeIds: Array.isArray(prev.unlockedEpisodeIds) ? prev.unlockedEpisodeIds : [],
                updatedAt: FieldValue.serverTimestamp(),
              },
              { merge: true }
            );
          } else if (itemType === "episode") {
            const prev = walletSnapData || {};
            const unlocked: string[] = Array.isArray(prev.unlockedEpisodeIds) ? prev.unlockedEpisodeIds : [];
            const updatedUnlocked = unlocked.includes(itemId)
              ? unlocked
              : [...unlocked, itemId].slice(0, 1000);
            tx.set(
              walletRef,
              {
                userId: uid,
                coinBalance: Number(prev.coinBalance || 0),
                checkInStreak: Number(prev.checkInStreak || 0),
                lastCheckInDate: String(prev.lastCheckInDate || ""),
                rewardedAdsWatchedDate: String(prev.rewardedAdsWatchedDate || ""),
                rewardedAdsWatchedToday: Number(prev.rewardedAdsWatchedToday || 0),
                unlockedEpisodeIds: updatedUnlocked,
                updatedAt: FieldValue.serverTimestamp(),
              },
              { merge: true }
            );
          }

          return false;
        });

        if (!alreadyProcessed && itemType === "subscription") {
          const plan = itemId === "annual" ? "annual" : "monthly";
          const days = plan === "annual" ? 365 : 30;
          await db.collection("users").doc(uid).collection("subscriptions").doc(`sub_${plan}`).set(
            {
              userId: uid,
              plan,
              status: "active",
              startDate: FieldValue.serverTimestamp(),
              endDate: Timestamp.fromMillis(Date.now() + days * 86_400_000),
            },
            { merge: true }
          );
        }
      }
    }

    res.status(200).json({ received: true });
  }
);

function isBlockedSsrfHost(hostname: string): boolean {
  const host = hostname.trim().toLowerCase().replace(/^\[|\]$/g, "");
  if (
    !host ||
    host === "localhost" ||
    host === "::1" ||
    host === "metadata.google.internal" ||
    host.endsWith(".local") ||
    host.endsWith(".internal")
  ) {
    return true;
  }
  const ipv4Match = /^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/.exec(host);
  if (ipv4Match) {
    const [a, b] = [Number(ipv4Match[1]), Number(ipv4Match[2])];
    if (a === 0 || a === 10 || a === 127) return true;
    if (a === 169 && b === 254) return true;
    if (a === 172 && b >= 16 && b <= 31) return true;
    if (a === 192 && b === 168) return true;
    if (a === 100 && b >= 64 && b <= 127) return true;
  }
  return !host.includes(".");
}

/**
 * Owner-only backend bridge for AI Series Studio: verifies Firebase Admin role,
 * validates the external HTTPS provider URL against SSRF, and forwards scene 9:16
 * production prompts with optional server-side STUDIO_MEDIA_API_KEY.
 */
export const dispatchStudioMediaJob = onRequest({ cors: true }, async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ dispatched: false, error: "Method not allowed" });
    return;
  }

  const identity = await verifyAuthAndAppCheck(req, res);
  if (!identity) return;

  if (!(await isAdminIdentity(identity))) {
    res.status(403).json({ dispatched: false, error: "Solo el propietario autorizado puede enviar trabajos a Studio." });
    return;
  }

  const {
    targetEndpoint,
    mediaKind,
    projectId,
    seriesTitle,
    episodeNumber,
    sceneNumber,
    visualPrompt,
    audioPrompt,
    shotType,
    cameraMovement,
    musicAndAmbiance,
    durationSeconds,
    dialogues,
  } = req.body || {};

  const allowedKinds = new Set(["video", "image", "voice", "music"]);
  const kind = String(mediaKind || "video");
  if (!allowedKinds.has(kind)) {
    res.status(400).json({ dispatched: false, error: "Invalid mediaKind" });
    return;
  }

  let parsedUrl: URL;
  try {
    parsedUrl = new URL(String(targetEndpoint || "").trim());
  } catch {
    res.status(400).json({ dispatched: false, error: "URL de proveedor externo inválida" });
    return;
  }

  if (parsedUrl.protocol !== "https:" || isBlockedSsrfHost(parsedUrl.hostname)) {
    res.status(400).json({ dispatched: false, error: "Solo se permiten endpoints HTTPS públicos externos." });
    return;
  }

  const outboundPayload = {
    source: "chispa_ai_series_studio",
    mediaKind: kind,
    aspectRatio: "9:16",
    projectId: String(projectId || "").slice(0, 128),
    seriesTitle: String(seriesTitle || "").slice(0, 140),
    episodeNumber: Math.max(1, Math.min(500, Number(episodeNumber || 1))),
    sceneNumber: Math.max(1, Math.min(200, Number(sceneNumber || 1))),
    durationSeconds: Math.max(2, Math.min(300, Number(durationSeconds || 15))),
    shotType: String(shotType || "").slice(0, 200),
    cameraMovement: String(cameraMovement || "").slice(0, 200),
    musicAndAmbiance: String(musicAndAmbiance || "").slice(0, 300),
    visualPrompt: String(visualPrompt || "").slice(0, 2000),
    audioPrompt: String(audioPrompt || "").slice(0, 1000),
    dialogues: Array.isArray(dialogues) ? dialogues.slice(0, 30) : [],
  };

  const headers: Record<string, string> = {
    "Content-Type": "application/json",
    "Accept": "application/json",
  };
  const serverApiKey = (process.env.STUDIO_MEDIA_API_KEY || "").trim();
  if (serverApiKey) {
    headers["Authorization"] = `Bearer ${serverApiKey}`;
  }

  try {
    const upstream = await fetch(parsedUrl.toString(), {
      method: "POST",
      headers,
      body: JSON.stringify(outboundPayload),
      signal: AbortSignal.timeout(20_000),
    });

    const rawText = await upstream.text();
    let parsedJson: Record<string, unknown> = {};
    try {
      parsedJson = rawText ? (JSON.parse(rawText) as Record<string, unknown>) : {};
    } catch {
      parsedJson = {};
    }

    if (!upstream.ok) {
      res.status(502).json({
        dispatched: false,
        error: `El proveedor externo devolvió HTTP ${upstream.status}: ${rawText.slice(0, 180)}`,
      });
      return;
    }

    const assetUrl = String(
      parsedJson.assetUrl || parsedJson.videoUrl || parsedJson.url || ""
    ).trim();
    const jobId = String(parsedJson.jobId || parsedJson.id || "").trim();
    const providerStatus = String(parsedJson.status || (assetUrl ? "completed" : "queued")).trim();
    const costTable: Record<string, number> = {
      video: 0.45,
      image: 0.04,
      voice: 0.05,
      music: 0.06,
    };
    const estimatedCostUsd =
      typeof parsedJson.estimatedCostUsd === "number" && Number.isFinite(parsedJson.estimatedCostUsd)
        ? Math.max(0, parsedJson.estimatedCostUsd)
        : (costTable[kind] ?? 0);

    await db.collection("admin_activity_logs").doc(`log_${Date.now()}_${identity.uid.slice(0, 6)}`).set({
      actorUid: identity.uid,
      actorEmail: identity.email.slice(0, 150),
      action: "dispatch_media_job",
      targetType: "studio_scene",
      targetId: `${outboundPayload.projectId}_ep${outboundPayload.episodeNumber}_sc${outboundPayload.sceneNumber}`.slice(0, 128),
      summary: `Enviado ${kind} Ep.${outboundPayload.episodeNumber} Esc.${outboundPayload.sceneNumber} (${providerStatus}, ~$${estimatedCostUsd.toFixed(2)})`,
      createdAt: FieldValue.serverTimestamp(),
    });

    res.status(200).json({
      dispatched: true,
      assetUrl,
      jobId,
      providerStatus,
      estimatedCostUsd,
      message: assetUrl
        ? "Asset audiovisual recibido desde el proveedor externo."
        : "Trabajo enviado al proveedor externo y en cola de renderizado.",
    });
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : "Error conectando con proveedor externo";
    res.status(502).json({ dispatched: false, error: msg });
  }
});

/**
 * Push notification trigger for episode premieres:
 * When an episode transitions to status == "published" and visibility == "public",
 * notify subscribed devices on the "chispa_estrenos" FCM topic with a canonical deep link.
 */
export const onEpisodePublishedSendPush = onDocumentWritten(
  {
    document: "episodes/{episodeId}",
    database: FIRESTORE_DATABASE_ID,
    region: "europe-west1",
  },
  async (event) => {
    const after = event.data?.after.data();
    const before = event.data?.before.data();
    if (!after) return;

    const isNowPublic = after.status === "published" && after.visibility === "public";
    const wasAlreadyPublic = before?.status === "published" && before?.visibility === "public";
    if (!isNowPublic || wasAlreadyPublic) return;

    const seriesId = String(after.seriesId || "").trim();
    const episodeNumber = Number(after.episodeNumber || 1);
    const episodeTitle = String(after.title || `Episodio ${episodeNumber}`).slice(0, 100);
    if (!seriesId) return;

    const seriesSnap = await db.collection("series").doc(seriesId).get();
    const seriesTitle = String(seriesSnap.data()?.title || "CHISPA").slice(0, 80);
    const deepLink = `https://chispa.tv/series/${encodeURIComponent(seriesId)}/ep/${Math.max(1, episodeNumber)}`;

    try {
      await admin.messaging().send({
        topic: "chispa_estrenos",
        notification: {
          title: `Nuevo episodio en ${seriesTitle}`,
          body: `Ep. ${episodeNumber}: ${episodeTitle}`,
        },
        data: {
          channelId: "chispa_estrenos",
          deepLink,
          seriesId,
          episodeNumber: String(Math.max(1, episodeNumber)),
        },
        android: {
          priority: "normal",
          notification: {
            channelId: "chispa_estrenos",
            icon: "ic_notification_bolt",
            color: "#E50914",
          },
        },
      });
    } catch (err) {
      console.error("Failed to dispatch FCM premiere push", err);
    }
  }
);

