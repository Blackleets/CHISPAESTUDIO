"use strict";
var __createBinding = (this && this.__createBinding) || (Object.create ? (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    var desc = Object.getOwnPropertyDescriptor(m, k);
    if (!desc || ("get" in desc ? !m.__esModule : desc.writable || desc.configurable)) {
      desc = { enumerable: true, get: function() { return m[k]; } };
    }
    Object.defineProperty(o, k2, desc);
}) : (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    o[k2] = m[k];
}));
var __setModuleDefault = (this && this.__setModuleDefault) || (Object.create ? (function(o, v) {
    Object.defineProperty(o, "default", { enumerable: true, value: v });
}) : function(o, v) {
    o["default"] = v;
});
var __importStar = (this && this.__importStar) || (function () {
    var ownKeys = function(o) {
        ownKeys = Object.getOwnPropertyNames || function (o) {
            var ar = [];
            for (var k in o) if (Object.prototype.hasOwnProperty.call(o, k)) ar[ar.length] = k;
            return ar;
        };
        return ownKeys(o);
    };
    return function (mod) {
        if (mod && mod.__esModule) return mod;
        var result = {};
        if (mod != null) for (var k = ownKeys(mod), i = 0; i < k.length; i++) if (k[i] !== "default") __createBinding(result, mod, k[i]);
        __setModuleDefault(result, mod);
        return result;
    };
})();
var __importDefault = (this && this.__importDefault) || function (mod) {
    return (mod && mod.__esModule) ? mod : { "default": mod };
};
Object.defineProperty(exports, "__esModule", { value: true });
exports.onEpisodePublishedSendPush = exports.dispatchStudioMediaJob = exports.stripeWebhook = exports.createStripeCheckoutSession = exports.playRtdnWebhook = exports.getAdminAnalyticsSummary = exports.onAnalyticsEventCreated = exports.admobRewardedSsvWebhook = exports.syncRewardedAdUnlock = exports.unlockEpisodeWithCoins = exports.claimDailyCheckIn = exports.verifyGooglePlayPurchase = void 0;
const node_crypto_1 = require("node:crypto");
const promises_1 = require("node:dns/promises");
const admin = __importStar(require("firebase-admin"));
const firestore_1 = require("firebase-admin/firestore");
const firestore_2 = require("firebase-functions/v2/firestore");
const https_1 = require("firebase-functions/v2/https");
const params_1 = require("firebase-functions/params");
const googleapis_1 = require("googleapis");
const stripe_1 = __importDefault(require("stripe"));
const security_1 = require("./security");
if (!admin.apps.length) {
    admin.initializeApp();
}
const FIRESTORE_DATABASE_ID = "ai-studio-android-chispa-9ae75653-b52d-495c-b6fe-96c43b21b6cd";
const db = (0, firestore_1.getFirestore)(admin.app(), FIRESTORE_DATABASE_ID);
const PRIMARY_PLAY_PACKAGE = "com.aistudio.chispa.vrmkqp";
const OWNER_ADMIN_EMAIL = "leerenmos@gmail.com";
const STRIPE_SECRET_KEY = (0, params_1.defineSecret)("STRIPE_SECRET_KEY");
const STRIPE_WEBHOOK_SECRET = (0, params_1.defineSecret)("STRIPE_WEBHOOK_SECRET");
function getPlayPublisherClient() {
    const auth = new googleapis_1.google.auth.GoogleAuth({
        scopes: ["https://www.googleapis.com/auth/androidpublisher"],
    });
    return googleapis_1.google.androidpublisher({ version: "v3", auth });
}
function isAllowedPlayPackage(packageName) {
    const clean = packageName.trim();
    if (!clean)
        return false;
    const extras = (process.env.EXTRA_PLAY_PACKAGE_NAMES || "")
        .split(",")
        .map((s) => s.trim())
        .filter(Boolean);
    return clean === PRIMARY_PLAY_PACKAGE || extras.includes(clean);
}
async function verifyAuthAndAppCheck(req, res) {
    const authHeaderRaw = req.headers.authorization;
    const authHeader = Array.isArray(authHeaderRaw) ? authHeaderRaw[0] || "" : authHeaderRaw || "";
    if (!authHeader.startsWith("Bearer ")) {
        res.status(401).json({ verified: false, error: "Missing Firebase ID token" });
        return null;
    }
    const appCheckHeaderRaw = req.headers["x-firebase-appcheck"];
    const appCheckToken = (Array.isArray(appCheckHeaderRaw) ? appCheckHeaderRaw[0] || "" : appCheckHeaderRaw || "").trim();
    const requireAppCheck = process.env.REQUIRE_APP_CHECK === "true";
    if (!appCheckToken && requireAppCheck) {
        res.status(401).json({ verified: false, error: "Missing Firebase App Check token" });
        return null;
    }
    if (appCheckToken) {
        try {
            await admin.appCheck().verifyToken(appCheckToken);
        }
        catch {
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
    }
    catch {
        res.status(401).json({ verified: false, error: "Invalid Firebase ID token" });
        return null;
    }
}
async function isAdminIdentity(identity) {
    if (identity.email === OWNER_ADMIN_EMAIL && identity.emailVerified) {
        return true;
    }
    const adminSnap = await db.collection("admins").doc(identity.uid).get();
    return adminSnap.exists;
}
let cachedAdMobKeys = null;
async function getAdMobVerifierKeys() {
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
    const body = (await resp.json());
    const keyMap = {};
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
exports.verifyGooglePlayPurchase = (0, https_1.onRequest)({ cors: true }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ verified: false, error: "Method not allowed" });
        return;
    }
    const identity = await verifyAuthAndAppCheck(req, res);
    if (!identity)
        return;
    const uid = identity.uid;
    const { packageName, productId, purchaseToken, itemType, itemId, paymentId, } = req.body || {};
    const cleanPackage = String(packageName || "").trim();
    const cleanProductId = String(productId || "").trim();
    const cleanToken = String(purchaseToken || "").trim();
    const clientItemType = String(itemType || "").trim();
    const clientItemId = String(itemId || "").trim();
    if (!cleanPackage || !cleanProductId || !cleanToken) {
        res.status(400).json({ verified: false, error: "Missing required Play receipt fields" });
        return;
    }
    if (!isAllowedPlayPackage(cleanPackage)) {
        res.status(403).json({ verified: false, error: "Package name no autorizado para verificación" });
        return;
    }
    const productEntitlement = (0, security_1.resolvePlayProduct)(cleanProductId);
    if (!productEntitlement) {
        res.status(400).json({ verified: false, error: "Producto de Google Play no reconocido" });
        return;
    }
    if (clientItemType && clientItemType !== productEntitlement.itemType) {
        res.status(400).json({ verified: false, error: "Tipo de producto no coincide con el SKU de Google Play" });
        return;
    }
    if (productEntitlement.itemType === "episode" && !(0, security_1.isValidFirestoreId)(clientItemId)) {
        res.status(400).json({ verified: false, error: "Identificador de episodio inválido" });
        return;
    }
    try {
        const publisher = getPlayPublisherClient();
        const tokenHash = (0, security_1.tokenDocId)(cleanToken);
        const tokenRef = db.collection("play_purchase_tokens").doc(tokenHash);
        const safePaymentId = typeof paymentId === "string" && (0, security_1.isValidFirestoreId)(paymentId)
            ? paymentId
            : `pay_play_${tokenHash.slice(0, 18)}`;
        const configSnap = await db.collection("app_config").doc("monetization").get();
        const configData = configSnap.data() || {};
        const expectedProviderRef = `play_billing_${cleanToken}`.slice(0, 980);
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
            if (productEntitlement.itemType !== "subscription" &&
                preData.credited === true &&
                preData.userId === uid) {
                res.status(200).json({
                    verified: true,
                    idempotent: true,
                    entitlement: String(preData.entitlement || productEntitlement.itemType),
                    itemId: String(preData.itemId ||
                        (productEntitlement.itemType === "coins" ? productEntitlement.itemId : clientItemId)),
                });
                return;
            }
        }
        if (productEntitlement.itemType === "subscription") {
            const subResp = await publisher.purchases.subscriptionsv2.get({
                packageName: cleanPackage,
                token: cleanToken,
            });
            const subData = subResp.data;
            const state = subData.subscriptionState || "";
            const isActive = state === "SUBSCRIPTION_STATE_ACTIVE" ||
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
            const plan = productEntitlement.plan;
            const firstItem = subData.lineItems?.[0];
            const expiryIso = firstItem?.expiryTime;
            const endDate = expiryIso
                ? firestore_1.Timestamp.fromDate(new Date(expiryIso))
                : firestore_1.Timestamp.fromMillis(Date.now() + (plan === "annual" ? 365 : 30) * 86_400_000);
            const configuredPrice = Number(plan === "annual" ? configData.annualPriceCents : configData.monthlyPriceCents);
            const authoritativeAmountCents = Number.isFinite(configuredPrice) && configuredPrice >= 0 && configuredPrice <= 1_000_000
                ? Math.round(configuredPrice)
                : productEntitlement.defaultAmountCents;
            const subDocId = `sub_${plan}`;
            const payRef = db.collection("users").doc(uid).collection("payments").doc(safePaymentId);
            const subRef = db.collection("users").doc(uid).collection("subscriptions").doc(subDocId);
            await db.runTransaction(async (tx) => {
                const [lockSnap, existingPaySnap] = await Promise.all([
                    tx.get(tokenRef),
                    tx.get(payRef),
                ]);
                const lockData = lockSnap.data() || {};
                if (lockSnap.exists && lockData.userId && lockData.userId !== uid) {
                    throw new Error("CROSS_ACCOUNT_REPLAY");
                }
                const existingPayData = existingPaySnap.data() || {};
                if (existingPaySnap.exists &&
                    existingPayData.providerReference &&
                    existingPayData.providerReference !== expectedProviderRef &&
                    existingPayData.status === "verified") {
                    throw new Error("PAYMENT_ID_CONFLICT");
                }
                tx.set(tokenRef, {
                    userId: uid,
                    packageName: cleanPackage,
                    productId: cleanProductId,
                    entitlement: "subscription",
                    plan,
                    subDocId,
                    credited: true,
                    status: "verified",
                    updatedAt: firestore_1.FieldValue.serverTimestamp(),
                }, { merge: true });
                tx.set(payRef, {
                    userId: uid,
                    amountCents: authoritativeAmountCents,
                    currency: "EUR",
                    status: "verified",
                    providerReference: expectedProviderRef,
                    itemType: "subscription",
                    itemId: plan,
                    createdAt: firestore_1.FieldValue.serverTimestamp(),
                }, { merge: true });
                tx.set(subRef, {
                    userId: uid,
                    plan,
                    status: "active",
                    startDate: firestore_1.FieldValue.serverTimestamp(),
                    endDate,
                }, { merge: true });
            });
            res.status(200).json({ verified: true, entitlement: "subscription", plan });
            return;
        }
        // One-time INAPP purchase: strictly derived from verified Google Play productId
        if (productEntitlement.itemType === "episode") {
            const episodeSnap = await db.collection("episodes").doc(clientItemId).get();
            if (!episodeSnap.exists || episodeSnap.data()?.visibility !== "public") {
                res.status(404).json({ verified: false, error: "Episodio no disponible para desbloqueo" });
                return;
            }
        }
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
        const isCoinsPack = productEntitlement.itemType === "coins";
        const resolvedItemType = productEntitlement.itemType;
        const resolvedItemId = isCoinsPack ? productEntitlement.itemId : clientItemId;
        const configuredEpisodePrice = Number(configData.singleEpisodePriceCents);
        const authoritativeAmountCents = isCoinsPack
            ? productEntitlement.defaultAmountCents
            : Number.isFinite(configuredEpisodePrice) &&
                configuredEpisodePrice >= 0 &&
                configuredEpisodePrice <= 1_000_000
                ? Math.round(configuredEpisodePrice)
                : productEntitlement.defaultAmountCents;
        const payRef = db.collection("users").doc(uid).collection("payments").doc(safePaymentId);
        const walletRef = db.collection("users").doc(uid).collection("wallet").doc("main");
        const outcome = await db.runTransaction(async (tx) => {
            const [lockSnap, existingPaySnap] = await Promise.all([
                tx.get(tokenRef),
                tx.get(payRef),
            ]);
            const lockData = lockSnap.data() || {};
            if (lockSnap.exists && lockData.userId && lockData.userId !== uid) {
                throw new Error("CROSS_ACCOUNT_REPLAY");
            }
            if (lockSnap.exists && lockData.credited === true) {
                return { alreadyCredited: true };
            }
            const existingPayData = existingPaySnap.data() || {};
            if (existingPaySnap.exists &&
                existingPayData.providerReference &&
                existingPayData.providerReference !== expectedProviderRef &&
                existingPayData.status === "verified") {
                throw new Error("PAYMENT_ID_CONFLICT");
            }
            const walletSnap = await tx.get(walletRef);
            const existing = walletSnap.data() || {};
            tx.set(tokenRef, {
                userId: uid,
                packageName: cleanPackage,
                productId: cleanProductId,
                entitlement: resolvedItemType,
                itemId: resolvedItemId,
                credited: true,
                status: "verified",
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            }, { merge: true });
            tx.set(payRef, {
                userId: uid,
                amountCents: authoritativeAmountCents,
                currency: "EUR",
                status: "verified",
                providerReference: expectedProviderRef,
                itemType: resolvedItemType,
                itemId: resolvedItemId,
                createdAt: firestore_1.FieldValue.serverTimestamp(),
            }, { merge: true });
            if (productEntitlement.itemType === "coins") {
                const nextBalance = Math.min(1_000_000, Number(existing.coinBalance || 0) + productEntitlement.coins);
                tx.set(walletRef, {
                    userId: uid,
                    coinBalance: nextBalance,
                    checkInStreak: Number(existing.checkInStreak || 0),
                    lastCheckInDate: String(existing.lastCheckInDate || ""),
                    rewardedAdsWatchedDate: String(existing.rewardedAdsWatchedDate || ""),
                    rewardedAdsWatchedToday: Number(existing.rewardedAdsWatchedToday || 0),
                    unlockedEpisodeIds: Array.isArray(existing.unlockedEpisodeIds)
                        ? existing.unlockedEpisodeIds
                        : [],
                    updatedAt: firestore_1.FieldValue.serverTimestamp(),
                }, { merge: true });
            }
            else {
                const prevUnlocked = Array.isArray(existing.unlockedEpisodeIds)
                    ? existing.unlockedEpisodeIds.map(String)
                    : [];
                const nextUnlocked = prevUnlocked.includes(resolvedItemId)
                    ? prevUnlocked
                    : [...prevUnlocked, resolvedItemId].slice(0, 1000);
                tx.set(walletRef, {
                    userId: uid,
                    coinBalance: Number(existing.coinBalance || 0),
                    checkInStreak: Number(existing.checkInStreak || 0),
                    lastCheckInDate: String(existing.lastCheckInDate || ""),
                    rewardedAdsWatchedDate: String(existing.rewardedAdsWatchedDate || ""),
                    rewardedAdsWatchedToday: Number(existing.rewardedAdsWatchedToday || 0),
                    unlockedEpisodeIds: nextUnlocked,
                    updatedAt: firestore_1.FieldValue.serverTimestamp(),
                }, { merge: true });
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
            }
            catch {
                // Non-fatal: client can also consume idempotently on Verified response
            }
        }
        res.status(200).json({
            verified: true,
            idempotent: outcome.alreadyCredited,
            entitlement: resolvedItemType,
            itemId: resolvedItemId,
        });
    }
    catch (err) {
        const msg = err instanceof Error ? err.message : "Play Developer API verification error";
        if (msg === "CROSS_ACCOUNT_REPLAY") {
            res.status(409).json({
                verified: false,
                error: "Este recibo de Google Play ya fue reclamado por otra cuenta.",
            });
            return;
        }
        if (msg === "PAYMENT_ID_CONFLICT") {
            res.status(409).json({
                verified: false,
                error: "El identificador de pago ya está asociado a otro recibo verificado.",
            });
            return;
        }
        console.error("verifyGooglePlayPurchase failed", err);
        res.status(500).json({ verified: false, error: "Error verificando compra con Google Play" });
    }
});
/**
 * Claims today's 7-day check-in coin bonus server-side into users/{uid}/wallet/main.
 */
exports.claimDailyCheckIn = (0, https_1.onRequest)({ cors: true }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "Method not allowed" });
        return;
    }
    const identity = await verifyAuthAndAppCheck(req, res);
    if (!identity)
        return;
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
        tx.set(walletRef, {
            userId: uid,
            coinBalance: nextBalance,
            checkInStreak: nextStreak,
            lastCheckInDate: todayDate,
            rewardedAdsWatchedDate: String(data.rewardedAdsWatchedDate || ""),
            rewardedAdsWatchedToday: Number(data.rewardedAdsWatchedToday || 0),
            unlockedEpisodeIds: unlocked,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        }, { merge: true });
        return { grantedCoins: reward, checkInStreak: nextStreak, coinBalance: nextBalance };
    });
    res.status(200).json(result);
});
/**
 * Atomically spends Chispas coins using authoritative Firestore episode/config pricing
 * (ignoring any client-supplied coinCost) to unlock a premium episode in users/{uid}/wallet/main.
 */
exports.unlockEpisodeWithCoins = (0, https_1.onRequest)({ cors: true }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "Method not allowed" });
        return;
    }
    const identity = await verifyAuthAndAppCheck(req, res);
    if (!identity)
        return;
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
            const unlocked = Array.isArray(walletData.unlockedEpisodeIds)
                ? walletData.unlockedEpisodeIds.map(String)
                : [];
            if (!epData.premium || unlocked.includes(episodeId)) {
                return { coinBalance: balance, chargedCoins: 0 };
            }
            const configData = configSnap.data() || {};
            const defaultCost = Number(configData.defaultEpisodeCoinCost || 20);
            const epCostRaw = Number(epData.coinCost || 0);
            const authoritativeCost = Math.max(1, Math.min(5000, epCostRaw > 0 ? epCostRaw : defaultCost > 0 ? defaultCost : 20));
            if (balance < authoritativeCost) {
                throw new Error("INSUFFICIENT_COINS");
            }
            const nextBalance = balance - authoritativeCost;
            tx.set(walletRef, {
                userId: uid,
                coinBalance: nextBalance,
                checkInStreak: Number(walletData.checkInStreak || 0),
                lastCheckInDate: String(walletData.lastCheckInDate || ""),
                rewardedAdsWatchedDate: String(walletData.rewardedAdsWatchedDate || ""),
                rewardedAdsWatchedToday: Number(walletData.rewardedAdsWatchedToday || 0),
                unlockedEpisodeIds: [...unlocked, episodeId].slice(0, 1000),
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            }, { merge: true });
            return { coinBalance: nextBalance, chargedCoins: authoritativeCost };
        });
        res.status(200).json({
            unlocked: true,
            episodeId,
            coinBalance: outcome.coinBalance,
            chargedCoins: outcome.chargedCoins,
        });
    }
    catch (err) {
        const msg = err instanceof Error ? err.message : "Error";
        if (msg === "INSUFFICIENT_COINS") {
            res.status(400).json({ error: "Saldo de Chispas insuficiente" });
        }
        else if (msg === "EPISODE_NOT_FOUND") {
            res.status(404).json({ error: "Episodio no encontrado" });
        }
        else if (msg === "EPISODE_NOT_PUBLIC") {
            res.status(403).json({ error: "Episodio no disponible" });
        }
        else {
            res.status(500).json({ error: msg });
        }
    }
});
/**
 * Atomically enforces the server-side daily rewarded-ad quota and persists
 * rewarded-ad episode unlocks into users/{uid}/wallet/main.
 * When ADMOB_SSV_ENFORCE=true, unlocks must already be verified via admobRewardedSsvWebhook.
 */
exports.syncRewardedAdUnlock = (0, https_1.onRequest)({ cors: true }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "Method not allowed" });
        return;
    }
    const identity = await verifyAuthAndAppCheck(req, res);
    if (!identity)
        return;
    const uid = identity.uid;
    const episodeId = String(req.body?.episodeId || "").trim();
    if (!(0, security_1.isValidFirestoreId)(episodeId)) {
        res.status(400).json({ error: "Identificador de episodio inválido" });
        return;
    }
    const enforceSsv = process.env.ADMOB_SSV_ENFORCE === "true";
    const todayDate = new Date().toISOString().slice(0, 10);
    const userRef = db.collection("users").doc(uid);
    const walletRef = userRef.collection("wallet").doc("main");
    const episodeRef = db.collection("episodes").doc(episodeId);
    const configRef = db.collection("app_config").doc("monetization");
    try {
        const result = await db.runTransaction(async (tx) => {
            const [userSnap, walletSnap, episodeSnap, configSnap] = await Promise.all([
                tx.get(userRef),
                tx.get(walletRef),
                tx.get(episodeRef),
                tx.get(configRef),
            ]);
            if (userSnap.exists && userSnap.data()?.blocked === true) {
                throw new Error("USER_BLOCKED");
            }
            if (!episodeSnap.exists || episodeSnap.data()?.visibility !== "public") {
                throw new Error("EPISODE_UNAVAILABLE");
            }
            const configData = configSnap.data() || {};
            if (configData.rewardedAdsEnabled === false) {
                throw new Error("REWARDED_ADS_DISABLED");
            }
            if (!enforceSsv && configData.adsTestMode === false) {
                console.warn("syncRewardedAdUnlock called with adsTestMode=false while ADMOB_SSV_ENFORCE!=true");
            }
            const dailyLimit = Math.max(1, Math.min(50, Number(configData.dailyRewardedAdLimit || 5)));
            const walletData = walletSnap.data() || {};
            const unlocked = Array.isArray(walletData.unlockedEpisodeIds)
                ? walletData.unlockedEpisodeIds.map(String)
                : [];
            const storedDate = String(walletData.rewardedAdsWatchedDate || "");
            const watchedToday = storedDate === todayDate ? Number(walletData.rewardedAdsWatchedToday || 0) : 0;
            if (!episodeSnap.data()?.premium || unlocked.includes(episodeId)) {
                return { rewardedAdsWatchedToday: watchedToday, dailyLimit, alreadyUnlocked: true };
            }
            if (enforceSsv) {
                throw new Error("SSV_REQUIRED");
            }
            if (watchedToday >= dailyLimit) {
                throw new Error("DAILY_LIMIT_REACHED");
            }
            const nextCount = watchedToday + 1;
            tx.set(walletRef, {
                userId: uid,
                coinBalance: Number(walletData.coinBalance || 0),
                checkInStreak: Number(walletData.checkInStreak || 0),
                lastCheckInDate: String(walletData.lastCheckInDate || ""),
                rewardedAdsWatchedDate: todayDate,
                rewardedAdsWatchedToday: nextCount,
                unlockedEpisodeIds: [...unlocked, episodeId].slice(0, 1000),
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            }, { merge: true });
            return { rewardedAdsWatchedToday: nextCount, dailyLimit, alreadyUnlocked: false };
        });
        res.status(200).json({
            unlocked: true,
            episodeId,
            rewardedAdsWatchedDate: todayDate,
            rewardedAdsWatchedToday: result.rewardedAdsWatchedToday,
            dailyLimit: result.dailyLimit,
        });
    }
    catch (err) {
        const msg = err instanceof Error ? err.message : "Error";
        if (msg === "USER_BLOCKED") {
            res.status(403).json({ error: "Tu cuenta no tiene permisos para desbloquear episodios." });
        }
        else if (msg === "SSV_REQUIRED") {
            res.status(403).json({ error: "Esperando verificación del anuncio por parte de AdMob (SSV)." });
        }
        else if (msg === "DAILY_LIMIT_REACHED") {
            res.status(429).json({ error: "Has alcanzado el límite diario de anuncios con recompensa." });
        }
        else if (msg === "REWARDED_ADS_DISABLED") {
            res.status(403).json({ error: "Los anuncios con recompensa están desactivados temporalmente." });
        }
        else if (msg === "EPISODE_UNAVAILABLE") {
            res.status(404).json({ error: "Episodio no disponible para desbloquear." });
        }
        else {
            console.error("syncRewardedAdUnlock failed", err);
            res.status(500).json({ error: "Error sincronizando recompensa de anuncio" });
        }
    }
});
/**
 * Verifies Google AdMob Server-Side Verification (SSV) GET callbacks using Google's ECDSA
 * verifier keys and atomically deduplicates transaction_id before crediting rewards.
 */
exports.admobRewardedSsvWebhook = (0, https_1.onRequest)(async (req, res) => {
    if (req.method !== "GET") {
        res.status(405).send("Method not allowed");
        return;
    }
    const parsedPayload = (0, security_1.extractAdMobSignedPayload)(req.originalUrl || req.url || "");
    if (!parsedPayload) {
        res.status(400).send("Missing AdMob SSV signature");
        return;
    }
    const { signedPayload, params } = parsedPayload;
    const signatureB64Url = (params.get("signature") || "").trim();
    const keyId = (params.get("key_id") || "").trim();
    const transactionId = (params.get("transaction_id") || "").trim();
    const userId = (params.get("user_id") || "").trim();
    const customEpisodeId = (params.get("custom_data") || "").trim();
    const rewardAmountRaw = Number(params.get("reward_amount") || 0);
    const rewardAmount = Number.isFinite(rewardAmountRaw)
        ? Math.max(0, Math.min(500, Math.round(rewardAmountRaw)))
        : 0;
    if (!signatureB64Url || !keyId || !transactionId || !(0, security_1.isValidFirestoreId)(userId)) {
        res.status(400).send("Missing or invalid SSV parameters");
        return;
    }
    if (customEpisodeId && !(0, security_1.isValidFirestoreId)(customEpisodeId)) {
        res.status(400).send("Invalid SSV custom_data episodeId");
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
        const verified = (0, node_crypto_1.verify)("sha256", Buffer.from(signedPayload, "utf8"), publicKeyPem, signatureBuf);
        if (!verified) {
            res.status(403).send("Invalid AdMob SSV signature");
            return;
        }
        const txRef = db.collection("admob_ssv_txs").doc((0, security_1.tokenDocId)(transactionId));
        const userRef = db.collection("users").doc(userId);
        const walletRef = userRef.collection("wallet").doc("main");
        const configRef = db.collection("app_config").doc("monetization");
        const episodeRef = customEpisodeId ? db.collection("episodes").doc(customEpisodeId) : null;
        const todayDate = new Date().toISOString().slice(0, 10);
        await db.runTransaction(async (tx) => {
            const [seen, userSnap, configSnap, walletSnap, episodeSnap] = await Promise.all([
                tx.get(txRef),
                tx.get(userRef),
                tx.get(configRef),
                tx.get(walletRef),
                episodeRef ? tx.get(episodeRef) : Promise.resolve(null),
            ]);
            if (seen.exists)
                return;
            if (userSnap.exists && userSnap.data()?.blocked === true)
                return;
            const configData = configSnap.data() || {};
            if (configData.rewardedAdsEnabled === false)
                return;
            if (customEpisodeId && (!episodeSnap?.exists || episodeSnap.data()?.visibility !== "public")) {
                return;
            }
            const data = walletSnap.data() || {};
            const prevUnlocked = Array.isArray(data.unlockedEpisodeIds)
                ? data.unlockedEpisodeIds.map(String)
                : [];
            const nextUnlocked = customEpisodeId && !prevUnlocked.includes(customEpisodeId)
                ? [...prevUnlocked, customEpisodeId].slice(0, 1000)
                : prevUnlocked;
            const storedDate = String(data.rewardedAdsWatchedDate || "");
            const prevAdsToday = storedDate === todayDate ? Number(data.rewardedAdsWatchedToday || 0) : 0;
            tx.set(txRef, {
                userId,
                episodeId: customEpisodeId || "",
                rewardAmount,
                createdAt: firestore_1.FieldValue.serverTimestamp(),
            });
            tx.set(walletRef, {
                userId,
                coinBalance: Math.min(1_000_000, Number(data.coinBalance || 0) + (customEpisodeId ? 0 : rewardAmount)),
                checkInStreak: Number(data.checkInStreak || 0),
                lastCheckInDate: String(data.lastCheckInDate || ""),
                rewardedAdsWatchedDate: todayDate,
                rewardedAdsWatchedToday: Math.min(50, prevAdsToday + 1),
                unlockedEpisodeIds: nextUnlocked,
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            }, { merge: true });
        });
        res.status(200).send("OK");
    }
    catch (err) {
        console.error("admobRewardedSsvWebhook failed", err);
        res.status(500).send("SSV verification error");
    }
});
/**
 * Incrementally maintains /analytics_summaries/global whenever a new analytics_event is written,
 * avoiding full-collection scans on the client.
 */
exports.onAnalyticsEventCreated = (0, firestore_2.onDocumentCreated)({
    document: "analytics_events/{eventId}",
    database: FIRESTORE_DATABASE_ID,
}, async (event) => {
    const data = event.data?.data();
    if (!data)
        return;
    const eventType = String(data.eventType || "");
    const seriesId = String(data.seriesId || "").trim();
    const episodeId = String(data.episodeId || "").trim();
    const watchedSeconds = Math.max(0, Math.min(3600, Number(data.watchedSeconds || 0)));
    const summaryRef = db.collection("analytics_summaries").doc("global");
    const updates = {
        totalWatchSeconds: firestore_1.FieldValue.increment(watchedSeconds),
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    };
    if (eventType === "episode_start") {
        updates.totalPlaybacks = firestore_1.FieldValue.increment(1);
    }
    else if (eventType === "episode_complete") {
        updates.completedEpisodes = firestore_1.FieldValue.increment(1);
    }
    else if (eventType === "episode_abandon") {
        updates.abandonCount = firestore_1.FieldValue.increment(1);
    }
    if (seriesId && /^[a-zA-Z0-9_-]{1,80}$/.test(seriesId)) {
        updates[`popularSeriesMap.${seriesId}`] = firestore_1.FieldValue.increment(1);
    }
    const epMatch = /_ep_(\d+)$/.exec(episodeId);
    if (epMatch && (eventType === "episode_start" || eventType === "episode_complete")) {
        updates[`retentionByEpisode.${epMatch[1]}`] = firestore_1.FieldValue.increment(1);
    }
    await summaryRef.set(updates, { merge: true });
});
/**
 * Admin-only server aggregation endpoint: computes accurate KPIs with Firestore count() and
 * collectionGroup queries without scanning user subcollections from the mobile app,
 * caches the result in /analytics_summaries/global, and returns the summary payload.
 */
exports.getAdminAnalyticsSummary = (0, https_1.onRequest)({ cors: true }, async (req, res) => {
    if (req.method !== "POST" && req.method !== "GET") {
        res.status(405).json({ error: "Method not allowed" });
        return;
    }
    const identity = await verifyAuthAndAppCheck(req, res);
    if (!identity)
        return;
    if (!(await isAdminIdentity(identity))) {
        res.status(403).json({ error: "Solo administradores pueden consultar analítica global." });
        return;
    }
    try {
        const [usersCountSnap, blockedCountSnap, startsCountSnap, completesCountSnap, abandonsCountSnap, verifiedPaymentsSnap, activeSubsSnap, recentEventsSnap, episodesSnap,] = await Promise.all([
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
        const episodeById = new Map();
        for (const doc of episodesSnap.docs) {
            const d = doc.data();
            episodeById.set(doc.id, {
                seriesId: String(d.seriesId || ""),
                episodeNumber: Number(d.episodeNumber || 0),
            });
        }
        let verifiedRevenueCents = 0;
        let coinPurchasesCount = 0;
        const convertedUsers = new Set();
        const activeSubscriberUsers = new Set();
        const revenueBySeriesMap = {};
        for (const payDoc of verifiedPaymentsSnap.docs) {
            const pay = payDoc.data();
            const amount = Number(pay.amountCents || 0);
            const userId = String(pay.userId || "");
            const itemType = String(pay.itemType || "");
            const itemId = String(pay.itemId || "");
            verifiedRevenueCents += amount;
            if (userId)
                convertedUsers.add(userId);
            if (itemType === "coins")
                coinPurchasesCount++;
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
        const activeUserIds = new Set();
        let totalWatchSeconds = 0;
        let positiveWatchCount = 0;
        const retentionByEpisode = {};
        const popularSeriesMap = {};
        for (const evtDoc of recentEventsSnap.docs) {
            const evt = evtDoc.data();
            const uId = String(evt.userId || "");
            const eType = String(evt.eventType || "");
            const sId = String(evt.seriesId || "");
            const epId = String(evt.episodeId || "");
            const sec = Math.max(0, Number(evt.watchedSeconds || 0));
            if (uId)
                activeUserIds.add(uId);
            totalWatchSeconds += sec;
            if (sec > 0)
                positiveWatchCount++;
            if (sId) {
                popularSeriesMap[sId] = (popularSeriesMap[sId] || 0) + 1;
            }
            if (eType === "episode_start" || eType === "episode_complete") {
                const epMeta = episodeById.get(epId);
                const epNum = epMeta?.episodeNumber ||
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
        const conversionRatePct = registeredUsers > 0 ? Math.min(100, (subscribersCount / registeredUsers) * 100) : 0;
        const summaryRef = db.collection("analytics_summaries").doc("global");
        const sampledTruncated = recentEventsSnap.size >= 1000;
        const existingSummary = sampledTruncated ? (await summaryRef.get()).data() || {} : {};
        const effectiveTotalWatchSeconds = sampledTruncated && typeof existingSummary.totalWatchSeconds === "number"
            ? Math.max(totalWatchSeconds, existingSummary.totalWatchSeconds)
            : totalWatchSeconds;
        const effectiveRetentionByEpisode = sampledTruncated &&
            existingSummary.retentionByEpisode &&
            typeof existingSummary.retentionByEpisode === "object"
            ? existingSummary.retentionByEpisode
            : retentionByEpisode;
        const effectivePopularSeriesMap = sampledTruncated &&
            existingSummary.popularSeriesMap &&
            typeof existingSummary.popularSeriesMap === "object"
            ? existingSummary.popularSeriesMap
            : popularSeriesMap;
        const payload = {
            registeredUsers,
            activeUsers: activeUserIds.size,
            subscribersCount,
            blockedUsersCount,
            totalPlaybacks,
            completedEpisodes,
            averageWatchSeconds,
            totalWatchSeconds: effectiveTotalWatchSeconds,
            abandonCount,
            premiumConversions: convertedUsers.size,
            conversionRatePct,
            coinPurchasesCount,
            verifiedRevenueCents,
            retentionByEpisode: effectiveRetentionByEpisode,
            popularSeriesMap: effectivePopularSeriesMap,
            revenueBySeriesMap,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        };
        await summaryRef.set(payload, { merge: true });
        res.status(200).json({
            registeredUsers,
            activeUsers: activeUserIds.size,
            subscribersCount,
            blockedUsersCount,
            totalPlaybacks,
            completedEpisodes,
            averageWatchSeconds,
            totalWatchSeconds: effectiveTotalWatchSeconds,
            abandonCount,
            premiumConversions: convertedUsers.size,
            conversionRatePct,
            coinPurchasesCount,
            verifiedRevenueCents,
            retentionByEpisode: effectiveRetentionByEpisode,
            popularSeriesMap: effectivePopularSeriesMap,
            revenueBySeriesMap,
        });
    }
    catch (err) {
        console.error("getAdminAnalyticsSummary failed", err);
        res.status(500).json({ error: "Error aggregating analytics" });
    }
});
/**
 * Handles Google Play Real-Time Developer Notifications (Pub/Sub push) for subscription
 * renewals, cancellations, grace periods, and revocations.
 * Validates GOOGLE_PLAY_RTDN_TOKEN (via ?token=... or x-rtdn-token header) when configured,
 * and fails closed outside the local emulator when unset.
 */
exports.playRtdnWebhook = (0, https_1.onRequest)(async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).send("Method not allowed");
        return;
    }
    const expectedToken = (process.env.GOOGLE_PLAY_RTDN_TOKEN || "").trim();
    if (!expectedToken) {
        if (process.env.FUNCTIONS_EMULATOR !== "true") {
            console.error("playRtdnWebhook rejected: GOOGLE_PLAY_RTDN_TOKEN is not configured");
            res.status(503).send("RTDN webhook token not configured");
            return;
        }
    }
    else {
        const queryToken = typeof req.query?.token === "string" ? req.query.token.trim() : "";
        const headerRaw = req.headers["x-rtdn-token"];
        const headerToken = (Array.isArray(headerRaw) ? headerRaw[0] || "" : headerRaw || "").trim();
        const providedToken = queryToken || headerToken;
        if (!(0, security_1.safeTimingEqual)(providedToken, expectedToken)) {
            res.status(403).send("Invalid RTDN token");
            return;
        }
    }
    try {
        const rawData = req.body?.message?.data;
        if (!rawData || typeof rawData !== "string") {
            res.status(400).send("Missing Pub/Sub message.data");
            return;
        }
        const decoded = JSON.parse(Buffer.from(rawData, "base64").toString("utf8"));
        const packageName = String(decoded.packageName || "").trim();
        const subNotif = decoded.subscriptionNotification;
        const voidedNotif = decoded.voidedPurchaseNotification;
        const purchaseToken = String(subNotif?.purchaseToken || voidedNotif?.purchaseToken || "").trim();
        if (!packageName || !purchaseToken || !isAllowedPlayPackage(packageName)) {
            res.status(200).send("Ignored non-purchase or unknown package RTDN event");
            return;
        }
        const tokenSnap = await db.collection("play_purchase_tokens").doc((0, security_1.tokenDocId)(purchaseToken)).get();
        if (!tokenSnap.exists) {
            res.status(200).send("Unknown purchaseToken");
            return;
        }
        const { userId, subDocId } = tokenSnap.data();
        if (!subDocId || !(0, security_1.isValidFirestoreId)(userId) || !(0, security_1.isValidFirestoreId)(subDocId)) {
            res.status(200).send("OK");
            return;
        }
        // Always re-verify authoritative subscription status with Google Play Developer API
        // (including for voidedPurchaseNotification) before updating Firestore.
        const publisher = getPlayPublisherClient();
        const subResp = await publisher.purchases.subscriptionsv2.get({
            packageName,
            token: purchaseToken,
        });
        const state = subResp.data.subscriptionState || "";
        const firestoreStatus = state === "SUBSCRIPTION_STATE_ACTIVE" || state === "SUBSCRIPTION_STATE_IN_GRACE_PERIOD"
            ? "active"
            : state === "SUBSCRIPTION_STATE_CANCELED"
                ? "cancelled"
                : "expired";
        const expiryIso = subResp.data.lineItems?.[0]?.expiryTime;
        const updateData = { status: firestoreStatus };
        if (expiryIso) {
            updateData.endDate = firestore_1.Timestamp.fromDate(new Date(expiryIso));
        }
        await db.collection("users").doc(userId).collection("subscriptions").doc(subDocId).set(updateData, { merge: true });
        res.status(200).send("OK");
    }
    catch (err) {
        console.error("playRtdnWebhook failed", err);
        res.status(500).send("RTDN error");
    }
});
/**
 * Creates a Stripe Checkout session linked to the authenticated Firebase UID (`client_reference_id`).
 * Resolves entitlements strictly from the server-side price map (STRIPE_PRICE_MAP_JSON or
 * STRIPE_PRICE_* env vars) and restricts redirect URLs to STRIPE_ALLOWED_REDIRECT_HOSTS.
 */
exports.createStripeCheckoutSession = (0, https_1.onRequest)({ cors: true, secrets: [STRIPE_SECRET_KEY] }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "Method not allowed" });
        return;
    }
    const identity = await verifyAuthAndAppCheck(req, res);
    if (!identity)
        return;
    const uid = identity.uid;
    const email = identity.email || undefined;
    const { priceId, episodeId, successUrl, cancelUrl } = req.body || {};
    const cleanPriceId = String(priceId || "").trim();
    if (!cleanPriceId || !successUrl || !cancelUrl) {
        res.status(400).json({ error: "Missing priceId, successUrl, or cancelUrl" });
        return;
    }
    if (!(0, security_1.isAllowedRedirectUrl)(successUrl) || !(0, security_1.isAllowedRedirectUrl)(cancelUrl)) {
        res.status(400).json({ error: "URLs de redirección no autorizadas (se requiere HTTPS en dominio permitido)." });
        return;
    }
    const priceMap = (0, security_1.loadStripePriceMap)();
    if (Object.keys(priceMap).length === 0) {
        res.status(503).json({ error: "Mapa de precios de Stripe no configurado en el servidor." });
        return;
    }
    const mapping = (0, security_1.resolveStripePrice)(cleanPriceId, priceMap);
    if (!mapping) {
        res.status(400).json({ error: "priceId de Stripe no autorizado." });
        return;
    }
    let resolvedItemId = mapping.itemId;
    if (mapping.itemType === "episode") {
        const cleanEpisodeId = String(episodeId || "").trim();
        if (!(0, security_1.isValidFirestoreId)(cleanEpisodeId)) {
            res.status(400).json({ error: "Identificador de episodio inválido." });
            return;
        }
        const episodeSnap = await db.collection("episodes").doc(cleanEpisodeId).get();
        if (!episodeSnap.exists || episodeSnap.data()?.visibility !== "public") {
            res.status(404).json({ error: "Episodio no disponible para compra." });
            return;
        }
        resolvedItemId = cleanEpisodeId;
    }
    try {
        const stripe = new stripe_1.default(STRIPE_SECRET_KEY.value());
        const checkoutMode = mapping.itemType === "subscription" ? "subscription" : "payment";
        const session = await stripe.checkout.sessions.create({
            mode: checkoutMode,
            customer_email: email,
            client_reference_id: uid,
            line_items: [{ price: cleanPriceId, quantity: 1 }],
            metadata: {
                uid,
                itemType: mapping.itemType,
                itemId: resolvedItemId,
            },
            success_url: String(successUrl).trim(),
            cancel_url: String(cancelUrl).trim(),
        });
        res.status(200).json({ url: session.url, sessionId: session.id });
    }
    catch (err) {
        console.error("createStripeCheckoutSession failed", err);
        res.status(502).json({ error: "Error creando sesión de Stripe Checkout" });
    }
});
/**
 * Cryptographically verifies Stripe webhooks and atomically/idempotently activates VIP
 * subscriptions, coin pack balances, or single-episode unlocks in Firestore.
 */
exports.stripeWebhook = (0, https_1.onRequest)({ secrets: [STRIPE_SECRET_KEY, STRIPE_WEBHOOK_SECRET] }, async (req, res) => {
    const signature = req.headers["stripe-signature"];
    if (!signature || typeof signature !== "string") {
        res.status(400).send("Missing stripe-signature");
        return;
    }
    const stripe = new stripe_1.default(STRIPE_SECRET_KEY.value());
    let event;
    try {
        event = stripe.webhooks.constructEvent(req.rawBody, signature, STRIPE_WEBHOOK_SECRET.value());
    }
    catch (err) {
        const msg = err instanceof Error ? err.message : "Invalid Stripe signature";
        res.status(400).send(`Webhook Error: ${msg}`);
        return;
    }
    try {
        if (event.type === "checkout.session.completed") {
            const session = event.data.object;
            const paymentPaid = session.payment_status === "paid" || session.payment_status === "no_payment_required";
            if (!paymentPaid) {
                res.status(200).json({ received: true, ignored: "unpaid_session" });
                return;
            }
            const uid = String(session.client_reference_id || session.metadata?.uid || "").trim();
            const itemType = String(session.metadata?.itemType || "").trim();
            const itemId = String(session.metadata?.itemId || "").trim();
            const amountCents = Math.max(0, Math.min(1_000_000, Number(session.amount_total || 0)));
            if (!(0, security_1.isValidFirestoreId)(uid)) {
                res.status(200).json({ received: true, ignored: "invalid_uid" });
                return;
            }
            if (itemType !== "subscription" && itemType !== "coins" && itemType !== "episode") {
                res.status(400).json({ received: false, error: "Invalid metadata.itemType" });
                return;
            }
            if (itemType === "coins" && !Object.prototype.hasOwnProperty.call(security_1.COINS_BY_ITEM_ID, itemId)) {
                res.status(400).json({ received: false, error: "Unknown coin pack itemId" });
                return;
            }
            if (itemType === "episode" && !(0, security_1.isValidFirestoreId)(itemId)) {
                res.status(400).json({ received: false, error: "Invalid episode itemId" });
                return;
            }
            const payId = `pay_stripe_${(0, security_1.tokenDocId)(session.id).slice(0, 24)}`;
            const payRef = db.collection("users").doc(uid).collection("payments").doc(payId);
            const walletRef = db.collection("users").doc(uid).collection("wallet").doc("main");
            const plan = itemId === "annual" ? "annual" : "monthly";
            const subRef = db.collection("users").doc(uid).collection("subscriptions").doc(`sub_${plan}`);
            await db.runTransaction(async (tx) => {
                const existingPay = await tx.get(payRef);
                if (existingPay.exists && existingPay.data()?.status === "verified") {
                    return;
                }
                let walletSnapData;
                if (itemType === "coins" || itemType === "episode") {
                    const walletSnap = await tx.get(walletRef);
                    walletSnapData = walletSnap.data() || {};
                }
                tx.set(payRef, {
                    userId: uid,
                    amountCents,
                    currency: (session.currency || "eur").toUpperCase().slice(0, 3),
                    status: "verified",
                    providerReference: `stripe_${session.id}`.slice(0, 980),
                    itemType,
                    itemId: itemType === "subscription" ? plan : itemId,
                    createdAt: firestore_1.FieldValue.serverTimestamp(),
                }, { merge: true });
                if (itemType === "coins") {
                    const coinsToCredit = security_1.COINS_BY_ITEM_ID[itemId];
                    const prev = walletSnapData || {};
                    tx.set(walletRef, {
                        userId: uid,
                        coinBalance: Math.min(1_000_000, Number(prev.coinBalance || 0) + coinsToCredit),
                        checkInStreak: Number(prev.checkInStreak || 0),
                        lastCheckInDate: String(prev.lastCheckInDate || ""),
                        rewardedAdsWatchedDate: String(prev.rewardedAdsWatchedDate || ""),
                        rewardedAdsWatchedToday: Number(prev.rewardedAdsWatchedToday || 0),
                        unlockedEpisodeIds: Array.isArray(prev.unlockedEpisodeIds) ? prev.unlockedEpisodeIds : [],
                        updatedAt: firestore_1.FieldValue.serverTimestamp(),
                    }, { merge: true });
                }
                else if (itemType === "episode") {
                    const prev = walletSnapData || {};
                    const unlocked = Array.isArray(prev.unlockedEpisodeIds)
                        ? prev.unlockedEpisodeIds.map(String)
                        : [];
                    const updatedUnlocked = unlocked.includes(itemId)
                        ? unlocked
                        : [...unlocked, itemId].slice(0, 1000);
                    tx.set(walletRef, {
                        userId: uid,
                        coinBalance: Number(prev.coinBalance || 0),
                        checkInStreak: Number(prev.checkInStreak || 0),
                        lastCheckInDate: String(prev.lastCheckInDate || ""),
                        rewardedAdsWatchedDate: String(prev.rewardedAdsWatchedDate || ""),
                        rewardedAdsWatchedToday: Number(prev.rewardedAdsWatchedToday || 0),
                        unlockedEpisodeIds: updatedUnlocked,
                        updatedAt: firestore_1.FieldValue.serverTimestamp(),
                    }, { merge: true });
                }
                else if (itemType === "subscription") {
                    const days = plan === "annual" ? 365 : 30;
                    tx.set(subRef, {
                        userId: uid,
                        plan,
                        status: "active",
                        startDate: firestore_1.FieldValue.serverTimestamp(),
                        endDate: firestore_1.Timestamp.fromMillis(Date.now() + days * 86_400_000),
                    }, { merge: true });
                }
            });
        }
        res.status(200).json({ received: true });
    }
    catch (err) {
        console.error("stripeWebhook fulfillment failed", err);
        res.status(500).json({ received: false, error: "Webhook processing error" });
    }
});
async function resolvesOnlyToPublicIps(hostname) {
    try {
        const records = await (0, promises_1.lookup)(hostname, { all: true, verbatim: true });
        if (records.length === 0)
            return false;
        return records.every((record) => !(0, security_1.isBlockedIpAddress)(record.address));
    }
    catch {
        return false;
    }
}
/**
 * Owner-only backend bridge for AI Series Studio: verifies Firebase Admin role,
 * validates the external HTTPS provider URL against SSRF (literal + DNS + no redirects),
 * and only forwards STUDIO_MEDIA_API_KEY to hosts explicitly listed in STUDIO_MEDIA_ALLOWED_HOSTS.
 */
exports.dispatchStudioMediaJob = (0, https_1.onRequest)({ cors: true }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ dispatched: false, error: "Method not allowed" });
        return;
    }
    const identity = await verifyAuthAndAppCheck(req, res);
    if (!identity)
        return;
    if (!(await isAdminIdentity(identity))) {
        res.status(403).json({ dispatched: false, error: "Solo el propietario autorizado puede enviar trabajos a Studio." });
        return;
    }
    const { targetEndpoint, mediaKind, projectId, seriesTitle, episodeNumber, sceneNumber, visualPrompt, audioPrompt, shotType, cameraMovement, musicAndAmbiance, durationSeconds, dialogues, } = req.body || {};
    const allowedKinds = new Set(["video", "image", "voice", "music"]);
    const kind = String(mediaKind || "video");
    if (!allowedKinds.has(kind)) {
        res.status(400).json({ dispatched: false, error: "Invalid mediaKind" });
        return;
    }
    let parsedUrl;
    try {
        parsedUrl = new URL(String(targetEndpoint || "").trim());
    }
    catch {
        res.status(400).json({ dispatched: false, error: "URL de proveedor externo inválida" });
        return;
    }
    if (parsedUrl.protocol !== "https:" ||
        parsedUrl.username ||
        parsedUrl.password ||
        (0, security_1.isBlockedSsrfHost)(parsedUrl.hostname)) {
        res.status(400).json({ dispatched: false, error: "Solo se permiten endpoints HTTPS públicos externos." });
        return;
    }
    const dnsSafe = await resolvesOnlyToPublicIps(parsedUrl.hostname);
    if (!dnsSafe) {
        res.status(400).json({ dispatched: false, error: "El dominio del proveedor no resuelve exclusivamente a IPs públicas." });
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
    const headers = {
        "Content-Type": "application/json",
        "Accept": "application/json",
    };
    const serverApiKey = (process.env.STUDIO_MEDIA_API_KEY || "").trim();
    const allowedApiKeyHosts = (0, security_1.parseCsvHosts)(process.env.STUDIO_MEDIA_ALLOWED_HOSTS);
    if (serverApiKey && (0, security_1.isHostInAllowlist)(parsedUrl.hostname, allowedApiKeyHosts)) {
        headers["Authorization"] = `Bearer ${serverApiKey}`;
    }
    else if (serverApiKey && allowedApiKeyHosts.length === 0) {
        console.warn("STUDIO_MEDIA_API_KEY is set but STUDIO_MEDIA_ALLOWED_HOSTS is empty; withholding Bearer token");
    }
    try {
        const upstream = await fetch(parsedUrl.toString(), {
            method: "POST",
            headers,
            body: JSON.stringify(outboundPayload),
            redirect: "error",
            signal: AbortSignal.timeout(20_000),
        });
        const rawText = await upstream.text();
        let parsedJson = {};
        try {
            parsedJson = rawText ? JSON.parse(rawText) : {};
        }
        catch {
            parsedJson = {};
        }
        if (!upstream.ok) {
            res.status(502).json({
                dispatched: false,
                error: `El proveedor externo devolvió HTTP ${upstream.status}: ${rawText.slice(0, 180)}`,
            });
            return;
        }
        const rawAssetUrl = String(parsedJson.assetUrl || parsedJson.videoUrl || parsedJson.url || "").trim();
        const assetUrl = rawAssetUrl && (0, security_1.isValidPublicHttpsUrl)(rawAssetUrl) ? rawAssetUrl : "";
        const jobId = String(parsedJson.jobId || parsedJson.id || "").trim();
        const providerStatus = String(parsedJson.status || (assetUrl ? "completed" : "queued")).trim();
        const costTable = {
            video: 0.45,
            image: 0.04,
            voice: 0.05,
            music: 0.06,
        };
        const estimatedCostUsd = typeof parsedJson.estimatedCostUsd === "number" && Number.isFinite(parsedJson.estimatedCostUsd)
            ? Math.max(0, parsedJson.estimatedCostUsd)
            : (costTable[kind] ?? 0);
        await db.collection("admin_activity_logs").doc(`log_${Date.now()}_${identity.uid.slice(0, 6)}`).set({
            actorUid: identity.uid,
            actorEmail: identity.email.slice(0, 150),
            action: "dispatch_media_job",
            targetType: "studio_scene",
            targetId: `${outboundPayload.projectId}_ep${outboundPayload.episodeNumber}_sc${outboundPayload.sceneNumber}`.slice(0, 128),
            summary: `Enviado ${kind} Ep.${outboundPayload.episodeNumber} Esc.${outboundPayload.sceneNumber} (${providerStatus}, ~$${estimatedCostUsd.toFixed(2)})`,
            createdAt: firestore_1.FieldValue.serverTimestamp(),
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
    }
    catch (err) {
        console.error("dispatchStudioMediaJob failed", err);
        res.status(502).json({ dispatched: false, error: "Error conectando con proveedor externo" });
    }
});
/**
 * Push notification trigger for episode premieres:
 * When an episode transitions to status == "published" and visibility == "public",
 * notify subscribed devices on the "chispa_estrenos" FCM topic with a canonical deep link.
 */
exports.onEpisodePublishedSendPush = (0, firestore_2.onDocumentWritten)({
    document: "episodes/{episodeId}",
    database: FIRESTORE_DATABASE_ID,
    region: "europe-west1",
}, async (event) => {
    const after = event.data?.after.data();
    const before = event.data?.before.data();
    if (!after)
        return;
    const isNowPublic = after.status === "published" && after.visibility === "public";
    const wasAlreadyPublic = before?.status === "published" && before?.visibility === "public";
    if (!isNowPublic || wasAlreadyPublic)
        return;
    const seriesId = String(after.seriesId || "").trim();
    const rawEpisodeNumber = Number(after.episodeNumber || 1);
    const episodeNumber = Number.isFinite(rawEpisodeNumber) ? Math.max(1, Math.round(rawEpisodeNumber)) : 1;
    const episodeTitle = String(after.title || `Episodio ${episodeNumber}`).slice(0, 100);
    if (!(0, security_1.isValidFirestoreId)(seriesId))
        return;
    const seriesSnap = await db.collection("series").doc(seriesId).get();
    const seriesTitle = String(seriesSnap.data()?.title || "CHISPA").slice(0, 80);
    const deepLink = `https://chispa.tv/series/${encodeURIComponent(seriesId)}/ep/${episodeNumber}`;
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
                episodeNumber: String(episodeNumber),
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
    }
    catch (err) {
        console.error("Failed to dispatch FCM premiere push", err);
    }
});
//# sourceMappingURL=index.js.map