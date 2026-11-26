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
exports.stripeWebhook = exports.createStripeCheckoutSession = exports.playRtdnWebhook = exports.unlockEpisodeWithCoins = exports.claimDailyCheckIn = exports.verifyGooglePlayPurchase = void 0;
const node_crypto_1 = require("node:crypto");
const admin = __importStar(require("firebase-admin"));
const firestore_1 = require("firebase-admin/firestore");
const https_1 = require("firebase-functions/v2/https");
const params_1 = require("firebase-functions/params");
const googleapis_1 = require("googleapis");
const stripe_1 = __importDefault(require("stripe"));
if (!admin.apps.length) {
    admin.initializeApp();
}
const FIRESTORE_DATABASE_ID = "ai-studio-android-chispa-9ae75653-b52d-495c-b6fe-96c43b21b6cd";
const db = (0, firestore_1.getFirestore)(admin.app(), FIRESTORE_DATABASE_ID);
const STRIPE_SECRET_KEY = (0, params_1.defineSecret)("STRIPE_SECRET_KEY");
const STRIPE_WEBHOOK_SECRET = (0, params_1.defineSecret)("STRIPE_WEBHOOK_SECRET");
function tokenDocId(purchaseToken) {
    return (0, node_crypto_1.createHash)("sha256").update(purchaseToken).digest("hex");
}
function getPlayPublisherClient() {
    const auth = new googleapis_1.google.auth.GoogleAuth({
        scopes: ["https://www.googleapis.com/auth/androidpublisher"],
    });
    return googleapis_1.google.androidpublisher({ version: "v3", auth });
}
/**
 * Verifies a Google Play Billing purchase (SUBS or INAPP) server-side via Google Play Developer API,
 * acknowledges the purchase if still pending acknowledgement, records the verified payment, and
 * activates the user's VIP subscription or episode entitlement in Firestore.
 */
exports.verifyGooglePlayPurchase = (0, https_1.onRequest)({ cors: true }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ verified: false, error: "Method not allowed" });
        return;
    }
    const authHeader = req.headers.authorization || "";
    if (!authHeader.startsWith("Bearer ")) {
        res.status(401).json({ verified: false, error: "Missing Firebase ID token" });
        return;
    }
    let uid = "";
    try {
        const decoded = await admin.auth().verifyIdToken(authHeader.slice("Bearer ".length).trim());
        uid = decoded.uid;
    }
    catch (err) {
        res.status(401).json({ verified: false, error: "Invalid Firebase ID token" });
        return;
    }
    const { packageName, productId, purchaseToken, itemType, itemId, amountCents, paymentId, } = req.body || {};
    if (!packageName || !productId || !purchaseToken) {
        res.status(400).json({ verified: false, error: "Missing required Play receipt fields" });
        return;
    }
    try {
        const publisher = getPlayPublisherClient();
        const safeAmount = Math.max(0, Math.min(1000000, Number(amountCents || 0)));
        const safePaymentId = typeof paymentId === "string" && paymentId.length > 0
            ? paymentId
            : `pay_play_${tokenDocId(purchaseToken).slice(0, 18)}`;
        if (itemType === "subscription") {
            const subResp = await publisher.purchases.subscriptionsv2.get({
                packageName,
                token: purchaseToken,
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
                    packageName,
                    subscriptionId: productId,
                    token: purchaseToken,
                    requestBody: {},
                });
            }
            const firstItem = subData.lineItems?.[0];
            const expiryIso = firstItem?.expiryTime;
            const endDate = expiryIso
                ? firestore_1.Timestamp.fromDate(new Date(expiryIso))
                : firestore_1.Timestamp.fromMillis(Date.now() + (itemId === "annual" ? 365 : 30) * 86_400_000);
            const plan = itemId === "annual" || productId.includes("annual") ? "annual" : "monthly";
            const subDocId = `sub_${plan}`;
            await db.collection("users").doc(uid).collection("payments").doc(safePaymentId).set({
                userId: uid,
                amountCents: safeAmount,
                currency: "EUR",
                status: "verified",
                providerReference: `play_billing_${purchaseToken}`.slice(0, 980),
                itemType: "subscription",
                itemId: plan,
                createdAt: firestore_1.FieldValue.serverTimestamp(),
            }, { merge: true });
            await db.collection("users").doc(uid).collection("subscriptions").doc(subDocId).set({
                userId: uid,
                plan,
                status: "active",
                startDate: firestore_1.FieldValue.serverTimestamp(),
                endDate,
            }, { merge: true });
            await db.collection("play_purchase_tokens").doc(tokenDocId(purchaseToken)).set({
                userId: uid,
                packageName,
                productId,
                plan,
                subDocId,
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            });
            res.status(200).json({ verified: true, entitlement: "subscription", plan });
            return;
        }
        // One-time INAPP purchase: either single episode or coin pack
        const prodResp = await publisher.purchases.products.get({
            packageName,
            productId,
            token: purchaseToken,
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
                packageName,
                productId,
                token: purchaseToken,
                requestBody: {},
            });
        }
        const isCoinsPack = itemType === "coins" || String(productId).startsWith("chispa_coins_");
        const resolvedItemType = isCoinsPack ? "coins" : "episode";
        const resolvedItemId = String(itemId || productId);
        await db.collection("users").doc(uid).collection("payments").doc(safePaymentId).set({
            userId: uid,
            amountCents: safeAmount,
            currency: "EUR",
            status: "verified",
            providerReference: `play_billing_${purchaseToken}`.slice(0, 980),
            itemType: resolvedItemType,
            itemId: resolvedItemId,
            createdAt: firestore_1.FieldValue.serverTimestamp(),
        }, { merge: true });
        if (isCoinsPack) {
            const coinsMap = {
                coins_100: 100,
                chispa_coins_100: 100,
                coins_500: 500,
                chispa_coins_500: 500,
                coins_1200: 1200,
                chispa_coins_1200: 1200,
            };
            const coinsToCredit = coinsMap[resolvedItemId] ?? coinsMap[String(productId)] ?? 100;
            const walletRef = db.collection("users").doc(uid).collection("wallet").doc("main");
            await db.runTransaction(async (tx) => {
                const snap = await tx.get(walletRef);
                const existing = snap.data() || {};
                tx.set(walletRef, {
                    userId: uid,
                    coinBalance: Number(existing.coinBalance || 0) + coinsToCredit,
                    checkInStreak: Number(existing.checkInStreak || 0),
                    lastCheckInDate: String(existing.lastCheckInDate || ""),
                    unlockedEpisodeIds: Array.isArray(existing.unlockedEpisodeIds) ? existing.unlockedEpisodeIds : [],
                    updatedAt: firestore_1.FieldValue.serverTimestamp(),
                }, { merge: true });
            });
        }
        // Consume INAPP token only after persisting entitlement/coins in Firestore
        try {
            await publisher.purchases.products.consume({
                packageName,
                productId,
                token: purchaseToken,
            });
        }
        catch {
            // Non-fatal: client can also consume idempotently on Verified response
        }
        res.status(200).json({ verified: true, entitlement: resolvedItemType, itemId: resolvedItemId });
    }
    catch (err) {
        const msg = err instanceof Error ? err.message : "Play Developer API verification error";
        res.status(500).json({ verified: false, error: msg });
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
    const authHeader = req.headers.authorization || "";
    if (!authHeader.startsWith("Bearer ")) {
        res.status(401).json({ error: "Missing Firebase ID token" });
        return;
    }
    let uid = "";
    try {
        const decoded = await admin.auth().verifyIdToken(authHeader.slice("Bearer ".length).trim());
        uid = decoded.uid;
    }
    catch {
        res.status(401).json({ error: "Invalid Firebase ID token" });
        return;
    }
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
        const nextBalance = prevBalance + reward;
        tx.set(walletRef, {
            userId: uid,
            coinBalance: nextBalance,
            checkInStreak: nextStreak,
            lastCheckInDate: todayDate,
            unlockedEpisodeIds: unlocked,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        }, { merge: true });
        return { grantedCoins: reward, checkInStreak: nextStreak, coinBalance: nextBalance };
    });
    res.status(200).json(result);
});
/**
 * Atomically spends Chispas coins to unlock a premium episode in users/{uid}/wallet/main.
 */
exports.unlockEpisodeWithCoins = (0, https_1.onRequest)({ cors: true }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "Method not allowed" });
        return;
    }
    const authHeader = req.headers.authorization || "";
    if (!authHeader.startsWith("Bearer ")) {
        res.status(401).json({ error: "Missing Firebase ID token" });
        return;
    }
    let uid = "";
    try {
        const decoded = await admin.auth().verifyIdToken(authHeader.slice("Bearer ".length).trim());
        uid = decoded.uid;
    }
    catch {
        res.status(401).json({ error: "Invalid Firebase ID token" });
        return;
    }
    const episodeId = String(req.body?.episodeId || "").trim();
    const coinCost = Math.max(1, Math.min(5000, Number(req.body?.coinCost || 20)));
    if (!episodeId) {
        res.status(400).json({ error: "Missing episodeId" });
        return;
    }
    const walletRef = db.collection("users").doc(uid).collection("wallet").doc("main");
    try {
        const coinBalance = await db.runTransaction(async (tx) => {
            const snap = await tx.get(walletRef);
            const data = snap.data() || {};
            const balance = Number(data.coinBalance || 0);
            const unlocked = Array.isArray(data.unlockedEpisodeIds) ? data.unlockedEpisodeIds : [];
            if (unlocked.includes(episodeId)) {
                return balance;
            }
            if (balance < coinCost) {
                throw new Error("INSUFFICIENT_COINS");
            }
            const nextBalance = balance - coinCost;
            tx.set(walletRef, {
                userId: uid,
                coinBalance: nextBalance,
                checkInStreak: Number(data.checkInStreak || 0),
                lastCheckInDate: String(data.lastCheckInDate || ""),
                unlockedEpisodeIds: [...unlocked, episodeId].slice(0, 1000),
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            }, { merge: true });
            return nextBalance;
        });
        res.status(200).json({ unlocked: true, episodeId, coinBalance });
    }
    catch (err) {
        const msg = err instanceof Error ? err.message : "Error";
        if (msg === "INSUFFICIENT_COINS") {
            res.status(400).json({ error: "Saldo de Chispas insuficiente" });
        }
        else {
            res.status(500).json({ error: msg });
        }
    }
});
/**
 * Handles Google Play Real-Time Developer Notifications (Pub/Sub push) for subscription
 * renewals, cancellations, grace periods, and revocations.
 */
exports.playRtdnWebhook = (0, https_1.onRequest)(async (req, res) => {
    try {
        const rawData = req.body?.message?.data;
        if (!rawData) {
            res.status(400).send("Missing Pub/Sub message.data");
            return;
        }
        const decoded = JSON.parse(Buffer.from(rawData, "base64").toString("utf8"));
        const packageName = decoded.packageName;
        const subNotif = decoded.subscriptionNotification;
        const voidedNotif = decoded.voidedPurchaseNotification;
        const purchaseToken = subNotif?.purchaseToken || voidedNotif?.purchaseToken;
        if (!packageName || !purchaseToken) {
            res.status(200).send("Ignored non-purchase RTDN event");
            return;
        }
        const tokenSnap = await db.collection("play_purchase_tokens").doc(tokenDocId(purchaseToken)).get();
        if (!tokenSnap.exists) {
            res.status(200).send("Unknown purchaseToken");
            return;
        }
        const { userId, subDocId } = tokenSnap.data();
        if (voidedNotif) {
            await db.collection("users").doc(userId).collection("subscriptions").doc(subDocId).set({ status: "cancelled" }, { merge: true });
            res.status(200).send("Voided purchase applied");
            return;
        }
        const publisher = getPlayPublisherClient();
        const subResp = await publisher.purchases.subscriptionsv2.get({
            packageName,
            token: purchaseToken,
        });
        const state = subResp.data.subscriptionState || "";
        const firestoreStatus = state === "SUBSCRIPTION_STATE_ACTIVE" || state === "SUBSCRIPTION_STATE_IN_GRACE_PERIOD"
            ? "active"
            : state === "SUBSCRIPTION_STATE_CANCELED"
                ? "canceled"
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
        const msg = err instanceof Error ? err.message : "RTDN error";
        res.status(500).send(msg);
    }
});
/**
 * Creates a Stripe Checkout session linked to the authenticated Firebase UID (`client_reference_id`).
 */
exports.createStripeCheckoutSession = (0, https_1.onRequest)({ cors: true, secrets: [STRIPE_SECRET_KEY] }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "Method not allowed" });
        return;
    }
    const authHeader = req.headers.authorization || "";
    if (!authHeader.startsWith("Bearer ")) {
        res.status(401).json({ error: "Unauthorized" });
        return;
    }
    let uid = "";
    let email;
    try {
        const decoded = await admin.auth().verifyIdToken(authHeader.slice("Bearer ".length).trim());
        uid = decoded.uid;
        email = decoded.email;
    }
    catch {
        res.status(401).json({ error: "Invalid Firebase ID token" });
        return;
    }
    const { priceId, itemType, itemId, successUrl, cancelUrl } = req.body || {};
    if (!priceId || !successUrl || !cancelUrl) {
        res.status(400).json({ error: "Missing priceId, successUrl, or cancelUrl" });
        return;
    }
    const stripe = new stripe_1.default(STRIPE_SECRET_KEY.value());
    const session = await stripe.checkout.sessions.create({
        mode: itemType === "episode" ? "payment" : "subscription",
        customer_email: email,
        client_reference_id: uid,
        line_items: [{ price: String(priceId), quantity: 1 }],
        metadata: {
            uid,
            itemType: String(itemType || "subscription"),
            itemId: String(itemId || "monthly"),
        },
        success_url: String(successUrl),
        cancel_url: String(cancelUrl),
    });
    res.status(200).json({ url: session.url, sessionId: session.id });
});
/**
 * Cryptographically verifies Stripe webhooks and activates VIP / single-episode entitlements in Firestore.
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
    if (event.type === "checkout.session.completed") {
        const session = event.data.object;
        const uid = session.client_reference_id || session.metadata?.uid;
        const itemType = session.metadata?.itemType || "subscription";
        const itemId = session.metadata?.itemId || "monthly";
        const amountCents = Number(session.amount_total || 0);
        if (uid) {
            const payId = `pay_stripe_${session.id.slice(-18)}`;
            await db.collection("users").doc(uid).collection("payments").doc(payId).set({
                userId: uid,
                amountCents,
                currency: (session.currency || "eur").toUpperCase(),
                status: "verified",
                providerReference: `stripe_${session.id}`,
                itemType,
                itemId,
                createdAt: firestore_1.FieldValue.serverTimestamp(),
            }, { merge: true });
            if (itemType === "subscription") {
                const plan = itemId === "annual" ? "annual" : "monthly";
                const days = plan === "annual" ? 365 : 30;
                await db.collection("users").doc(uid).collection("subscriptions").doc(`sub_${plan}`).set({
                    userId: uid,
                    plan,
                    status: "active",
                    startDate: firestore_1.FieldValue.serverTimestamp(),
                    endDate: firestore_1.Timestamp.fromMillis(Date.now() + days * 86_400_000),
                }, { merge: true });
            }
        }
    }
    res.status(200).json({ received: true });
});
//# sourceMappingURL=index.js.map