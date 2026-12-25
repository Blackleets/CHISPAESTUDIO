# CHISPA — Plataforma de Microdramas Verticales 9:16

Plataforma Android comercial de **microdramas verticales 9:16** con reproductor cinematográfico (Media3/ExoPlayer + caché LRU), catálogo bilingüe (ES/EN), monetización completa (Google Play Billing, Stripe Checkout y AdMob/UMP/SSV), panel de administración y **AI Series Studio** (Firebase AI Logic + puente seguro a proveedores multimedia externos).

---

## Arquitectura del repositorio

```text
CHISPAESTUDIO/
├── app/                          # App Android (Kotlin + Jetpack Compose + Material 3)
│   ├── src/main/java/com/example/
│   │   ├── data/                 # Repositorios, billing, AdMob, caché LRU, AI generator, FCM
│   │   ├── model/                # Modelos de catálogo, monetización, wallet y Studio
│   │   ├── ui/components/        # ParaTiExoFeed, VerticalVideoPlayer, componentes compartidos
│   │   ├── ui/navigation/        # Rutas tipadas Compose Navigation
│   │   ├── ui/screens/           # Feed, SeriesDetail, Player, MySpace, Auth, Studio, Admin
│   │   └── viewmodel/            # ChispaViewModel
│   ├── src/main/res/             # Recursos y textos ES/EN
│   └── src/test/                 # Tests unitarios y Robolectric
├── functions/                    # Backend Firebase Cloud Functions (Node 20 + TypeScript)
│   ├── src/
│   │   ├── index.ts              # 12 Cloud Functions HTTP y triggers Firestore
│   │   └── security.ts           # Helpers puros: SKUs, precios Stripe, SSRF/IPv6, SSV, IDs
│   ├── test/security.test.js     # Tests unitarios (node:test)
│   ├── lib/                      # Build compilado para despliegue
│   └── .env.example              # Plantilla de variables y secretos
├── docs/
│   ├── PLAY_STORE_LAUNCH.md      # Guía de lanzamiento en Google Play Console
│   ├── SECURITY_AUDIT.md         # Auditoría de seguridad, reglas Firestore y próximos pasos
│   ├── PRIVACY_POLICY.md         # Política de privacidad
│   ├── TERMS_OF_SERVICE.md       # Términos de servicio
│   └── assetlinks.json.template  # Plantilla de Android App Links
├── firebase.json                 # Configuración de Firestore (named DB) y Functions
├── firebase-blueprint.json       # Esquema de 25 colecciones/entidades
├── firestore.rules               # Reglas de seguridad Firestore
├── firestore.indexes.json        # Índices compuestos
└── firestore.test.js             # Suite de pruebas de seguridad para el emulador Firestore
```

---

## Backend (Cloud Functions)

| Área | Funciones exportadas (`functions/src/index.ts`) |
| --- | --- |
| Google Play Billing | `verifyGooglePlayPurchase`, `playRtdnWebhook` |
| Economía / Monedas | `claimDailyCheckIn`, `unlockEpisodeWithCoins` |
| Anuncios / SSV | `syncRewardedAdUnlock`, `admobRewardedSsvWebhook` |
| Stripe Web | `createStripeCheckoutSession`, `stripeWebhook` |
| Analítica | `onAnalyticsEventCreated`, `getAdminAnalyticsSummary` |
| Studio / Push | `dispatchStudioMediaJob`, `onEpisodePublishedSendPush` |

---

## Comandos rápidos

### 1. Cloud Functions (build y tests)
```bash
cd functions
npm ci
npm test          # Compila TypeScript (tsc) y ejecuta test/*.test.js
```

### 2. Android
> Requiere `app/google-services.json` para conectar con Firebase en producción (en `.gitignore`).
```bash
gradle :app:testDebugUnitTest --console=plain
gradle :app:bundleRelease --console=plain   # Requiere KEYSTORE_PATH, STORE_PASSWORD y KEY_PASSWORD
```

### 3. Reglas de Firestore
```bash
node --check firestore.test.js
# Con el emulador de Firestore activo en 127.0.0.1:8085:
node --test firestore.test.js
```

---

## Documentación clave
- **Lanzamiento y Play Console:** [`docs/PLAY_STORE_LAUNCH.md`](docs/PLAY_STORE_LAUNCH.md)
- **Auditoría de seguridad y hoja de ruta técnica:** [`docs/SECURITY_AUDIT.md`](docs/SECURITY_AUDIT.md)
- **Variables de entorno del backend:** [`functions/.env.example`](functions/.env.example)
- **Legal:** [`docs/PRIVACY_POLICY.md`](docs/PRIVACY_POLICY.md) · [`docs/TERMS_OF_SERVICE.md`](docs/TERMS_OF_SERVICE.md)
