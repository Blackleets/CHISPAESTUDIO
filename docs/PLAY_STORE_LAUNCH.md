# CHISPA — Guía de Lanzamiento Comercial y Google Play Console

**Application ID:** `com.aistudio.chispa.vrmkqp`  
**Firestore Named Database ID:** `ai-studio-android-chispa-9ae75653-b52d-495c-b6fe-96c43b21b6cd`  
**Firebase Project ID:** `chispa-9ae75653` (ver `app/google-services.json`)

---

## 1. Firma de Release y generación del `.aab` (App Bundle)

`app/build.gradle.kts` ya tiene configurado `isMinifyEnabled = true`, `isShrinkResources = true`, `proguard-rules.pro` y el bloque `signingConfigs.release` que lee variables de entorno o `${rootDir}/my-upload-key.jks`.

1. Generar el Upload Keystore (si aún no existe):
   ```bash
   keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```
2. Exportar variables de entorno y compilar el App Bundle firmado:
   ```bash
   export KEYSTORE_PATH="$(pwd)/my-upload-key.jks"
   export STORE_PASSWORD="<tu_store_password>"
   export KEY_PASSWORD="<tu_key_password>"
   gradle :app:bundleRelease --console=plain
   ```
3. El artefacto listo para subir a Google Play Console se genera en:
   `app/build/outputs/bundle/release/app-release.aab`

---

## 2. Backend Firebase Functions, Firestore y Secretos de Producción

Despliega índices, reglas y Cloud Functions desde un entorno autenticado con Firebase CLI:

```bash
cd functions && npm ci && npm run build && cd ..
firebase deploy --only firestore:rules,firestore:indexes,functions
```

### Secretos y variables obligatorias en Google Cloud / Firebase Functions:
Consulta también [`functions/.env.example`](../functions/.env.example):
- `REQUIRE_APP_CHECK=true` (para exigir Play Integrity / Firebase App Check en producción).
- `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON` o cuenta de servicio con permiso **Android Publisher API** vinculada en Google Play Console → *Acceso a APIs*.
- `GOOGLE_PLAY_RTDN_TOKEN` (obligatorio fuera del emulador; token secreto en query `?token=...` o header `x-rtdn-token` para proteger `playRtdnWebhook`).
- `ADMOB_SSV_ENFORCE=true` (exige verificación criptográfica ECDSA de AdMob Server-Side Verification antes de confirmar desbloqueos en `syncRewardedAdUnlock`).
- `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET`, `STRIPE_PRICE_MAP_JSON` (o `STRIPE_PRICE_*` por SKU) y `STRIPE_ALLOWED_REDIRECT_HOSTS` (si se habilita Stripe Checkout web).
- `STUDIO_MEDIA_API_KEY` y `STUDIO_MEDIA_ALLOWED_HOSTS` (opcional en backend para despachar vídeo/imagen/voz/música únicamente a dominios autorizados).

### Endpoints públicos a registrar:
- `verifyGooglePlayPurchase`: copiar su URL HTTPS en Admin → Monetización → `backendVerifyUrl` (o Firestore `/app_config/monetization.backendVerifyUrl`).
- `playRtdnWebhook?token=<GOOGLE_PLAY_RTDN_TOKEN>`: configurar en **Google Cloud Pub/Sub** como suscripción Push para el tópico de **Real-time Developer Notifications (RTDN)** en Play Console.
- `admobRewardedSsvWebhook`: registrar como URL de **SSV Callback** en las unidades Bonificadas de Google AdMob.

---

## 3. Productos en Google Play Console (Monetización)

Dar de alta exactamente estos IDs en **Play Console → Monetizar → Productos**:

| Tipo | Product ID | Uso en CHISPA |
| --- | --- | --- |
| Suscripción (`subs`) | `chispa_vip_monthly` | Pase VIP mensual ilimitado sin anuncios |
| Suscripción (`subs`) | `chispa_vip_annual` | Pase VIP anual ilimitado sin anuncios |
| Compra única (`inapp`) | `chispa_episode_unlock` | Desbloqueo individual TVOD de episodio |
| Consumible (`inapp`) | `chispa_coins_100` | Paquete de 100 Chispas |
| Consumible (`inapp`) | `chispa_coins_500` | Paquete de 500 Chispas |
| Consumible (`inapp`) | `chispa_coins_1200` | Paquete de 1200 Chispas |

---

## 4. Google AdMob, UMP y App Links (`chispa.tv`)

1. **AdMob en producción:**
   - Sustituir el `APPLICATION_ID` de `AndroidManifest.xml` (actualmente test ID `ca-app-pub-3940256099942544~3347511713`) por tu App ID real de AdMob antes del build de producción.
   - En Admin → Monetización, desactivar *Anuncios en Modo Prueba* (`adsTestMode = false`) e introducir `admobBannerUnitId`, `admobInterstitialUnitId` y `admobRewardedUnitId` reales.
   - Crear el mensaje de consentimiento **GDPR/UMP** en AdMob → Privacidad y mensajes.
2. **Android App Links (`https://chispa.tv`):**
   - Copiar el certificado **SHA-256 de App Signing** desde Play Console → *Integridad de aplicaciones*.
   - Rellenar `/docs/assetlinks.json.template` y publicarlo en `https://chispa.tv/.well-known/assetlinks.json` (`Content-Type: application/json`).
3. **Alojamiento legal público:**
   - Publicar `docs/PRIVACY_POLICY.md` y `docs/TERMS_OF_SERVICE.md` en URLs HTTPS públicas (ej. `https://chispa.tv/privacy` y `https://chispa.tv/terms`) y guardarlas en `/config/monetization` (`privacyPolicyUrl` y `termsOfServiceUrl`) y en la ficha de Play Console.

---

## 5. Declaraciones de Play Console (Seguridad de datos, Edad y Permisos)

- **Permisos declarados en `AndroidManifest.xml`:**
  - `INTERNET`, `ACCESS_NETWORK_STATE`, `com.android.vending.BILLING`, `com.google.android.gms.permission.AD_ID`.
  - `POST_NOTIFICATIONS` (solicitado contextualmente solo al activar avisos en *Mi Espacio*).
  - Sin permisos amplios de almacenamiento (`READ_EXTERNAL_STORAGE` / `READ_MEDIA_IMAGES` / `READ_MEDIA_VIDEO`).
- **Seguridad de datos (Data Safety):**
  - Declarar recogida cifrada en tránsito (HTTPS/TLS) de: Nombre, Email e ID de usuario (Auth), Historial de compras / tokens de Play Billing, Actividad en la app (progreso, Mi lista, analítica con opt-in), IDs de dispositivo (FCM hash / Ad ID) y Registros de fallos (Crashlytics).
  - Indicar soporte de **eliminación de cuenta en la app** (*Mi Espacio → Eliminar cuenta y datos*).
- **Clasificación por edad (IARC):** responder para contenido audiovisual dramático/thriller (**16+ / PEGI 16 / Teen-Mature** según catálogo publicado) con moderación activa (`/content_reports`) y sin apuestas ni contenido sexual explícito.
- **Pistas de publicación:**
  1. Subir primero a **Pruebas internas (Internal Testing)** con testers reales para validar Google Sign-In (con SHA-1/SHA-256 de App Signing añadido en Firebase Console), compras sandbox de Play Billing, RTDN y Push FCM.
  2. Tras superar pruebas de pago y Smoke Test en dispositivo físico, promover el `.aab` a **Pruebas cerradas** y **Producción**.
