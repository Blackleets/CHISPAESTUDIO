import { createHash, timingSafeEqual } from "node:crypto";
import { isIP } from "node:net";

export const VALID_ID_REGEX = /^[a-zA-Z0-9_-]{1,128}$/;

export function isValidFirestoreId(value: unknown): value is string {
  return typeof value === "string" && VALID_ID_REGEX.test(value);
}

export function tokenDocId(rawToken: string): string {
  return createHash("sha256").update(rawToken).digest("hex");
}

export function safeTimingEqual(provided: string, expected: string): boolean {
  if (!provided || !expected) return false;
  const a = createHash("sha256").update(provided).digest();
  const b = createHash("sha256").update(expected).digest();
  return timingSafeEqual(a, b);
}

export type PlayProductEntitlement =
  | {
      itemType: "subscription";
      plan: "monthly" | "annual";
      defaultAmountCents: number;
    }
  | {
      itemType: "coins";
      itemId: "coins_100" | "coins_500" | "coins_1200";
      coins: number;
      defaultAmountCents: number;
    }
  | {
      itemType: "episode";
      defaultAmountCents: number;
    };

export const PLAY_PRODUCT_CATALOG: Readonly<Record<string, PlayProductEntitlement>> = {
  chispa_vip_monthly: {
    itemType: "subscription",
    plan: "monthly",
    defaultAmountCents: 999,
  },
  chispa_vip_annual: {
    itemType: "subscription",
    plan: "annual",
    defaultAmountCents: 7999,
  },
  chispa_coins_100: {
    itemType: "coins",
    itemId: "coins_100",
    coins: 100,
    defaultAmountCents: 199,
  },
  chispa_coins_500: {
    itemType: "coins",
    itemId: "coins_500",
    coins: 500,
    defaultAmountCents: 799,
  },
  chispa_coins_1200: {
    itemType: "coins",
    itemId: "coins_1200",
    coins: 1200,
    defaultAmountCents: 1499,
  },
  chispa_episode_unlock: {
    itemType: "episode",
    defaultAmountCents: 99,
  },
};

export const COINS_BY_ITEM_ID: Readonly<Record<string, number>> = {
  coins_100: 100,
  chispa_coins_100: 100,
  coins_500: 500,
  chispa_coins_500: 500,
  coins_1200: 1200,
  chispa_coins_1200: 1200,
};

export function resolvePlayProduct(productId: string): PlayProductEntitlement | null {
  const clean = productId.trim();
  if (!Object.prototype.hasOwnProperty.call(PLAY_PRODUCT_CATALOG, clean)) {
    return null;
  }
  return PLAY_PRODUCT_CATALOG[clean];
}

export interface StripePriceMapping {
  itemType: "subscription" | "coins" | "episode";
  itemId: string;
}

export function loadStripePriceMap(env: NodeJS.ProcessEnv = process.env): Record<string, StripePriceMapping> {
  const map: Record<string, StripePriceMapping> = {};
  const jsonRaw = (env.STRIPE_PRICE_MAP_JSON || "").trim();
  if (jsonRaw) {
    try {
      const parsed = JSON.parse(jsonRaw) as Record<string, Partial<StripePriceMapping>>;
      for (const [priceId, entry] of Object.entries(parsed)) {
        if (!priceId || typeof entry !== "object" || !entry) continue;
        if (entry.itemType === "subscription" && (entry.itemId === "monthly" || entry.itemId === "annual")) {
          map[priceId] = { itemType: "subscription", itemId: entry.itemId };
        } else if (entry.itemType === "coins" && typeof entry.itemId === "string" && Object.prototype.hasOwnProperty.call(COINS_BY_ITEM_ID, entry.itemId)) {
          map[priceId] = { itemType: "coins", itemId: entry.itemId };
        } else if (entry.itemType === "episode") {
          map[priceId] = { itemType: "episode", itemId: "episode" };
        }
      }
    } catch {
      // Malformed STRIPE_PRICE_MAP_JSON fails closed by ignoring invalid JSON.
    }
  }

  const envEntries: Array<[string, StripePriceMapping]> = [
    ["STRIPE_PRICE_VIP_MONTHLY", { itemType: "subscription", itemId: "monthly" }],
    ["STRIPE_PRICE_VIP_ANNUAL", { itemType: "subscription", itemId: "annual" }],
    ["STRIPE_PRICE_COINS_100", { itemType: "coins", itemId: "coins_100" }],
    ["STRIPE_PRICE_COINS_500", { itemType: "coins", itemId: "coins_500" }],
    ["STRIPE_PRICE_COINS_1200", { itemType: "coins", itemId: "coins_1200" }],
    ["STRIPE_PRICE_EPISODE_UNLOCK", { itemType: "episode", itemId: "episode" }],
  ];
  for (const [envKey, mapping] of envEntries) {
    const priceId = (env[envKey] || "").trim();
    if (priceId) {
      map[priceId] = mapping;
    }
  }
  return map;
}

export function resolveStripePrice(
  priceId: string,
  priceMap: Record<string, StripePriceMapping>
): StripePriceMapping | null {
  const clean = priceId.trim();
  if (!clean || !Object.prototype.hasOwnProperty.call(priceMap, clean)) {
    return null;
  }
  return priceMap[clean];
}

export function parseCsvHosts(raw: string | undefined): string[] {
  return (raw || "")
    .split(",")
    .map((h) => h.trim().toLowerCase().replace(/^\.+|\.+$/g, ""))
    .filter(Boolean);
}

export function isHostInAllowlist(hostname: string, allowlist: string[]): boolean {
  const host = hostname.trim().toLowerCase().replace(/^\[|\]$/g, "").replace(/\.+$/, "");
  if (!host || allowlist.length === 0) return false;
  return allowlist.some((allowed) => host === allowed || host.endsWith(`.${allowed}`));
}

export function isAllowedRedirectUrl(
  rawUrl: unknown,
  allowedHostsCsv: string | undefined = process.env.STRIPE_ALLOWED_REDIRECT_HOSTS
): boolean {
  if (typeof rawUrl !== "string") return false;
  let parsed: URL;
  try {
    parsed = new URL(rawUrl.trim());
  } catch {
    return false;
  }
  if (parsed.protocol !== "https:") return false;
  if (parsed.username || parsed.password) return false;
  const allowlist = parseCsvHosts(allowedHostsCsv || "chispa.tv");
  return isHostInAllowlist(parsed.hostname, allowlist);
}

export function isValidPublicHttpsUrl(rawUrl: string): boolean {
  const clean = rawUrl.trim();
  if (!clean) return false;
  try {
    const parsed = new URL(clean);
    return parsed.protocol === "https:" && !isBlockedSsrfHost(parsed.hostname);
  } catch {
    return false;
  }
}

export function isBlockedIpAddress(rawIp: string): boolean {
  const ip = rawIp.trim().toLowerCase().replace(/^\[|\]$/g, "").split("%")[0];
  const family = isIP(ip);

  if (family === 4) {
    const parts = ip.split(".").map((n) => Number(n));
    if (parts.length !== 4 || parts.some((n) => !Number.isInteger(n) || n < 0 || n > 255)) {
      return true;
    }
    const [a, b, c] = parts;
    if (a === 0 || a === 10 || a === 127) return true;
    if (a === 169 && b === 254) return true;
    if (a === 172 && b >= 16 && b <= 31) return true;
    if (a === 192 && b === 168) return true;
    if (a === 192 && b === 0 && (c === 0 || c === 2)) return true;
    if (a === 100 && b >= 64 && b <= 127) return true;
    if (a === 198 && (b === 18 || b === 19)) return true;
    if (a === 198 && b === 51 && c === 100) return true;
    if (a === 203 && b === 0 && c === 113) return true;
    if (a >= 224) return true; // Multicast + reserved
    return false;
  }

  if (family === 6) {
    if (ip === "::" || ip === "::1") return true;
    // IPv4-mapped IPv6 (e.g. ::ffff:127.0.0.1 or ::ffff:7f00:1)
    if (ip.startsWith("::ffff:")) {
      const tail = ip.slice("::ffff:".length);
      if (isIP(tail) === 4) {
        return isBlockedIpAddress(tail);
      }
      const hexParts = tail.split(":");
      if (hexParts.length === 2 && hexParts.every((h) => /^[0-9a-f]{1,4}$/.test(h))) {
        const hi = parseInt(hexParts[0], 16);
        const lo = parseInt(hexParts[1], 16);
        const ipv4 = `${(hi >> 8) & 0xff}.${hi & 0xff}.${(lo >> 8) & 0xff}.${lo & 0xff}`;
        return isBlockedIpAddress(ipv4);
      }
      return true;
    }
    const firstHextet = parseInt(ip.split(":")[0] || "0", 16);
    if (Number.isNaN(firstHextet)) return true;
    // Unique local (fc00::/7), link-local (fe80::/10), multicast (ff00::/8)
    if ((firstHextet & 0xfe00) === 0xfc00) return true;
    if ((firstHextet & 0xffc0) === 0xfe80) return true;
    if ((firstHextet & 0xff00) === 0xff00) return true;
    return false;
  }

  return true;
}

export function isBlockedSsrfHost(hostname: string): boolean {
  const host = hostname.trim().toLowerCase().replace(/^\[|\]$/g, "").replace(/\.+$/, "");
  if (
    !host ||
    host === "localhost" ||
    host === "metadata.google.internal" ||
    host.endsWith(".localhost") ||
    host.endsWith(".local") ||
    host.endsWith(".internal")
  ) {
    return true;
  }

  if (isIP(host) !== 0) {
    return isBlockedIpAddress(host);
  }

  // Block obfuscated integer/hex/octal IPv4 literals (e.g. 2130706433 or 0x7f000001)
  if (/^\d+$/.test(host) || /^0x[0-9a-f]+$/.test(host)) {
    return true;
  }

  return !host.includes(".");
}

export function extractAdMobSignedPayload(rawUrl: string): {
  signedPayload: string;
  params: URLSearchParams;
} | null {
  const queryStart = rawUrl.indexOf("?");
  if (queryStart < 0) return null;
  const rawQuery = rawUrl.slice(queryStart + 1);
  const sigMarker = "&signature=";
  const sigIndex = rawQuery.indexOf(sigMarker);
  if (sigIndex <= 0) return null;
  return {
    signedPayload: rawQuery.slice(0, sigIndex),
    params: new URLSearchParams(rawQuery),
  };
}
