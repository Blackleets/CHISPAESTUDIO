"use strict";

const test = require("node:test");
const assert = require("node:assert/strict");
const {
  extractAdMobSignedPayload,
  isAllowedRedirectUrl,
  isBlockedIpAddress,
  isBlockedSsrfHost,
  isHostInAllowlist,
  isValidFirestoreId,
  isValidPublicHttpsUrl,
  loadStripePriceMap,
  parseCsvHosts,
  resolvePlayProduct,
  resolveStripePrice,
  safeTimingEqual,
  tokenDocId,
} = require("../lib/security.js");

test("isValidFirestoreId validates safe IDs and rejects traversal or empty strings", () => {
  assert.equal(isValidFirestoreId("ep_01-abc"), true);
  assert.equal(isValidFirestoreId(""), false);
  assert.equal(isValidFirestoreId("a/b"), false);
  assert.equal(isValidFirestoreId(".."), false);
  assert.equal(isValidFirestoreId("x".repeat(129)), false);
  assert.equal(isValidFirestoreId(123), false);
});

test("resolvePlayProduct strictly maps known SKUs and rejects unknown products", () => {
  assert.deepEqual(resolvePlayProduct("chispa_vip_monthly"), {
    itemType: "subscription",
    plan: "monthly",
    defaultAmountCents: 999,
  });
  assert.deepEqual(resolvePlayProduct("chispa_vip_annual"), {
    itemType: "subscription",
    plan: "annual",
    defaultAmountCents: 7999,
  });
  assert.deepEqual(resolvePlayProduct("chispa_coins_100"), {
    itemType: "coins",
    itemId: "coins_100",
    coins: 100,
    defaultAmountCents: 199,
  });
  assert.deepEqual(resolvePlayProduct("chispa_coins_1200"), {
    itemType: "coins",
    itemId: "coins_1200",
    coins: 1200,
    defaultAmountCents: 1499,
  });
  assert.deepEqual(resolvePlayProduct("chispa_episode_unlock"), {
    itemType: "episode",
    defaultAmountCents: 99,
  });
  assert.equal(resolvePlayProduct("coins_1200"), null);
  assert.equal(resolvePlayProduct("chispa_unknown_sku"), null);
  assert.equal(resolvePlayProduct("toString"), null);
  assert.equal(resolvePlayProduct("__proto__"), null);
});

test("Stripe price mapping fails closed on unknown prices and malformed JSON", () => {
  const map = loadStripePriceMap({
    STRIPE_PRICE_MAP_JSON: JSON.stringify({
      price_vip_m: { itemType: "subscription", itemId: "monthly" },
      price_coins_bad: { itemType: "coins", itemId: "coins_99999" },
      price_invalid: { itemType: "admin", itemId: "root" },
    }),
    STRIPE_PRICE_COINS_500: "price_coins_500_env",
  });

  assert.deepEqual(resolveStripePrice("price_vip_m", map), {
    itemType: "subscription",
    itemId: "monthly",
  });
  assert.deepEqual(resolveStripePrice("price_coins_500_env", map), {
    itemType: "coins",
    itemId: "coins_500",
  });
  assert.equal(resolveStripePrice("price_coins_bad", map), null);
  assert.equal(resolveStripePrice("price_invalid", map), null);
  assert.equal(resolveStripePrice("price_attacker", map), null);
  assert.deepEqual(loadStripePriceMap({ STRIPE_PRICE_MAP_JSON: "{bad json" }), {});
});

test("isAllowedRedirectUrl enforces HTTPS and allowlisted hosts without credentials", () => {
  assert.equal(isAllowedRedirectUrl("https://chispa.tv/checkout/ok", "chispa.tv"), true);
  assert.equal(isAllowedRedirectUrl("https://app.chispa.tv/ok", "chispa.tv"), true);
  assert.equal(isAllowedRedirectUrl("http://chispa.tv/ok", "chispa.tv"), false);
  assert.equal(isAllowedRedirectUrl("https://evil.example/phish", "chispa.tv"), false);
  assert.equal(isAllowedRedirectUrl("https://chispa.tv.evil.example/phish", "chispa.tv"), false);
  assert.equal(isAllowedRedirectUrl("https://user:pass@chispa.tv/ok", "chispa.tv"), false);
});

test("SSRF protections block loopback, private, link-local, mapped IPv6, and obfuscated IPs", () => {
  for (const blocked of [
    "127.0.0.1",
    "10.0.0.1",
    "169.254.169.254",
    "172.16.0.1",
    "192.168.1.10",
    "100.64.0.1",
    "0.0.0.0",
    "224.0.0.1",
    "::1",
    "::",
    "fc00::1",
    "fd12:3456::1",
    "fe80::1",
    "::ffff:127.0.0.1",
    "::ffff:169.254.169.254",
    "::ffff:7f00:1",
  ]) {
    assert.equal(isBlockedIpAddress(blocked), true, `expected blocked IP: ${blocked}`);
  }

  for (const publicIp of ["8.8.8.8", "1.1.1.1", "2606:4700:4700::1111"]) {
    assert.equal(isBlockedIpAddress(publicIp), false, `expected public IP: ${publicIp}`);
  }

  for (const blockedHost of [
    "localhost",
    "sub.localhost",
    "metadata.google.internal",
    "service.internal",
    "printer.local",
    "2130706433",
    "0x7f000001",
    "127.0.0.1",
    "[::1]",
    "singlelabel",
  ]) {
    assert.equal(isBlockedSsrfHost(blockedHost), true, `expected blocked host: ${blockedHost}`);
  }

  assert.equal(isBlockedSsrfHost("api.runwayml.com"), false);
  assert.equal(isValidPublicHttpsUrl("https://cdn.chispa.tv/ep1.m3u8"), true);
  assert.equal(isValidPublicHttpsUrl("http://cdn.chispa.tv/ep1.m3u8"), false);
  assert.equal(isValidPublicHttpsUrl("https://169.254.169.254/latest/meta-data/"), false);
});

test("API key host allowlist prevents substring bypass", () => {
  const allowlist = parseCsvHosts("api.provider.example, render.chispa.tv.");
  assert.equal(isHostInAllowlist("api.provider.example", allowlist), true);
  assert.equal(isHostInAllowlist("eu.render.chispa.tv", allowlist), true);
  assert.equal(isHostInAllowlist("api.provider.example.evil.com", allowlist), false);
  assert.equal(isHostInAllowlist("not-api.provider.example", allowlist), false);
  assert.equal(isHostInAllowlist("evilprovider.example", allowlist), false);
  assert.equal(isHostInAllowlist("any.example", []), false);
});

test("safeTimingEqual and tokenDocId behave deterministically and safely", () => {
  assert.equal(safeTimingEqual("secret-token", "secret-token"), true);
  assert.equal(safeTimingEqual("secret-token", "secret-tokeN"), false);
  assert.equal(safeTimingEqual("", ""), false);
  assert.equal(tokenDocId("abc").length, 64);
  assert.notEqual(tokenDocId("session_1"), tokenDocId("session_2"));
});

test("extractAdMobSignedPayload parses query strictly before &signature=", () => {
  const raw =
    "/admobRewardedSsvWebhook?ad_network=1&transaction_id=tx123&user_id=u1&custom_data=ep1&signature=MEQC&key_id=42";
  const parsed = extractAdMobSignedPayload(raw);
  assert.ok(parsed);
  assert.equal(
    parsed.signedPayload,
    "ad_network=1&transaction_id=tx123&user_id=u1&custom_data=ep1"
  );
  assert.equal(parsed.params.get("key_id"), "42");
  assert.equal(parsed.params.get("signature"), "MEQC");
  assert.equal(extractAdMobSignedPayload("/admobRewardedSsvWebhook?user_id=u1"), null);
  assert.equal(extractAdMobSignedPayload("/admobRewardedSsvWebhook"), null);
});
