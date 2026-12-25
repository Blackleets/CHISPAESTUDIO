# CHISPA — Auditoría de Seguridad y Checklist Pre-Producción

Fecha: 2026-12-25  
Alcance: `functions/src/index.ts`, `functions/src/security.ts`, `firestore.rules`, `docs/PLAY_STORE_LAUNCH.md` y flujos clave del cliente Android.

---

## 1. Correcciones aplicadas en Cloud Functions (`functions/`)

| Severidad | Función | Hallazgo | Corrección aplicada |
| --- | --- | --- | --- |
| Crítica | `verifyGooglePlayPurchase` | Se confiaba en `itemId`/`itemType`/`amountCents` enviados por el cliente (riesgo de obtener 1.200 monedas pagando el pack de 100 o plan anual pagando mensual, y falsear KPIs de ingresos). | Resolución estricta del entitlement desde el SKU verificado (`resolvePlayProduct`), precios autoritativos desde `/app_config/monetization` / catálogo, validación de episodio público y protección de conflicto sobre `paymentId`. |
| Crítica | `playRtdnWebhook` | Sin validación de `GOOGLE_PLAY_RTDN_TOKEN` y cancelación ciega ante `voidedPurchaseNotification` sin revalidar con Google Play API. | Validación de token con comparación en tiempo constante (`safeTimingEqual`), fallo cerrado (`503`) fuera del emulador si falta el token, y revalidación obligatoria vía `subscriptionsv2.get`. |
| Alta | `syncRewardedAdUnlock` | Cualquier usuario autenticado podía desbloquear episodios premium sin probar AdMob SSV hasta agotar el límite diario. | Verificación de usuario bloqueado, guardia de episodio premium y modo estricto `ADMOB_SSV_ENFORCE=true` que exige desbloqueo previo verificado por `admobRewardedSsvWebhook`. |
| Alta | `createStripeCheckoutSession` | Aceptaba `priceId`, `itemType`, `itemId`, `successUrl` y `cancelUrl` arbitrarios del cliente. | Mapa de precios autoritativo en servidor (`STRIPE_PRICE_MAP_JSON` / `STRIPE_PRICE_*`), validación de episodios públicos y lista blanca HTTPS de redirecciones (`STRIPE_ALLOWED_REDIRECT_HOSTS`). |
| Alta | `stripeWebhook` | Activación de suscripción fuera de la transacción de pago (riesgo de cobro sin VIP si fallaba el segundo write), `payId` truncado y fallback silencioso a 100 monedas. | Activación atómica dentro de `db.runTransaction`, verificación de `payment_status`, IDs de pago por SHA-256 (`tokenDocId`), validación estricta de `uid`/`itemId` y rechazo de packs desconocidos. |
| Alta | `dispatchStudioMediaJob` | Protección SSRF incompleta (sin IPv6/DNS rebinding/redirects) y reenvío de `STUDIO_MEDIA_API_KEY` a cualquier host HTTPS. | Bloqueo IPv4/IPv6/mapped-IPv4/literales ofuscados, resolución DNS previa verificando IPs públicas, `redirect: "error"`, validación HTTPS de `assetUrl` y allowlist `STUDIO_MEDIA_ALLOWED_HOSTS` para enviar el Bearer token. |
| Moderada | `admobRewardedSsvWebhook` | Falta de validación de IDs, usuario bloqueado y estado `rewardedAdsEnabled`. | Validación estricta de `userId`/`custom_data`, hash SHA-256 de `transaction_id`, guardia de usuario bloqueado, flag `rewardedAdsEnabled` y episodio público. |
| Moderada | `getAdminAnalyticsSummary` | Sobrescribía contadores históricos (`totalWatchSeconds`, `retentionByEpisode`, `popularSeriesMap`) con una muestra truncada de 1.000 eventos. | Preserva contadores incrementales cuando `recentEventsSnap.size >= 1000` y evita devolver errores internos en crudo. |
| Moderada | `onEpisodePublishedSendPush` | Faltaba validar `seriesId` y `episodeNumber` finito antes de leer Firestore y armar el deep link. | Validación con `isValidFirestoreId` y normalización de `episodeNumber`. |

Las funciones puras de seguridad y validación se extrajeron a `functions/src/security.ts` y cuentan con tests unitarios en `functions/test/security.test.js` (`npm test` en `functions/`).

---

## 2. Evaluación de `firestore.rules` (checklist `firebase-security-rules-auditor`)

```json
{
  "score": 4,
  "summary": "Reglas muy sólidas con default-deny, verificación email_verified para admin, límites de tamaño/tipo, protección de wallet/pagos/suscripciones y likesCount atómico. Quedan dos brechas de borrado cliente asociadas al flujo actual de eliminación GDPR en app.",
  "findings": [
    {
      "check": "The Update Bypass / Delete-Recreate Bypass",
      "severity": "moderate",
      "issue": "En /users/{userId}, un usuario bloqueado puede ejecutar delete sobre su propio perfil y volver a crearlo con blocked=false, evadiendo isNotBlocked().",
      "recommendation": "Migrar deleteAccountAndUserData() a una Cloud Function autenticada (deleteMyAccount) y restringir allow delete en /users/{userId} a isAdmin() o verificar la eliminación desde servidor."
    },
    {
      "check": "Business Logic vs. Rules (Wallet Rate-Limit Reset)",
      "severity": "moderate",
      "issue": "En /users/{userId}/wallet/{walletId}, el propietario tiene allow delete. Un usuario puede borrar wallet/main tras agotar check-in diario o límite de anuncios bonificados y reiniciar esos contadores.",
      "recommendation": "Una vez migrado el borrado de cuenta a una Cloud Function, cambiar allow delete en wallet/{walletId} a isAdmin() únicamente."
    },
    {
      "check": "Storage Abuse (Map Bounds)",
      "severity": "minor",
      "issue": "metadata en /microdramas y los mapas en /analytics_summaries no validan un máximo de claves (solo escritura admin).",
      "recommendation": "Mantener límites de claves desde Cloud Functions/Studio y añadir size() si se abren escrituras delegadas."
    }
  ]
}
```

> **Nota:** No se restringió `allow delete` en `firestore.rules` en este cambio para no romper el flujo actual de eliminación de cuenta en la app (`ChispaRepository.deleteAccountAndUserData`, requerido por Google Play).

---

## 3. Pendientes técnicos recomendados (siguientes PRs)

1. **Pipeline real de vídeo HLS + CDN:** poblar episodios reales en Firestore (`ChispaCatalogSeed.kt` tiene `videoUrl = ""`) y conectar Cloudflare Stream / Mux / Bunny Stream.
2. **Observabilidad real:** añadir Firebase Crashlytics y Firebase Analytics SDK (actualmente `ChispaTelemetry.kt` persiste errores en `SharedPreferences` local).
3. **Cloud Function `deleteMyAccount`:** mover el borrado GDPR al backend y cerrar los dos `allow delete` de `firestore.rules`.
4. **Verificar ID del modelo IA:** confirmar que `MODEL_NAME = "gemini-3.8-flash"` en `ChispaAiGenerator.kt` esté habilitado en el proyecto Firebase AI Logic.
5. **Pool reutilizable de `ExoPlayer`:** evolucionar `ParaTiExoFeed.kt` para mantener transiciones instantáneas en gama media.
6. **Unificar `series` y `microdramas`** + modularizar `ChispaViewModel.kt` (2.884 líneas).
7. **Consistencia de región en triggers:** `onEpisodePublishedSendPush` está en `europe-west1`, mientras que `onAnalyticsEventCreated` usa la región por defecto (`us-central1`).
8. **Privacidad de repositorios:** valorar si `CHISPAESTUDIO` debe pasar a privado antes de lanzar comercialmente.
