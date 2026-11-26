# Política de Privacidad de CHISPA

**Última actualización:** 26 de noviembre de 2026  
**Titular / Responsable del tratamiento:** CHISPA Microdramas  
**Contacto de privacidad y derechos RGPD/LOPDGDD:** leerenmos@gmail.com  
**Identificador de aplicación Android:** `com.aistudio.chispa.vrmkqp`

---

## 1. Datos que recopilamos y finalidad

CHISPA trata únicamente los datos mínimos necesarios para operar la plataforma de microdramas verticales, sincronizar el progreso entre dispositivos, procesar desbloqueos y proteger las transacciones frente a fraude:

1. **Cuenta y autenticación (Firebase Authentication / Google Sign-In vía Credential Manager):**
   - Identificador único de usuario (`uid`), nombre visible, correo electrónico y foto de perfil (opcional).
   - Rol de cuenta (`user` / `admin`) y estado de bloqueo administrativo.
2. **Actividad de reproducción y biblioteca personal (Cloud Firestore — base de datos nominal):**
   - Series guardadas en **Mi lista** (`/users/{uid}/mylist`), favoritos/likes, progreso por episodio (`/users/{uid}/watch_progress`) e historial de visualizaciones.
3. **Economía de Chispas, compras y suscripciones VIP:**
   - Saldo de Chispas (`/users/{uid}/wallet`), racha de check-in diario, episodios desbloqueados, registros de pago verificados en servidor (`/users/{uid}/payments`) y tokens de compra de **Google Play Billing** o sesiones de **Stripe Checkout**.
   - CHISPA **no almacena** números completos de tarjeta bancaria.
4. **Notificaciones push (Firebase Cloud Messaging — FCM):**
   - Solo si concedes explícitamente el permiso `POST_NOTIFICATIONS` en Android 13+, se registra un identificador de dispositivo con un **hash SHA-256** del token FCM en `/users/{uid}/devices/{deviceId}` para enviarte avisos de estrenos y check-in diario. Puedes revocarlo en cualquier momento desde *Mi Espacio* o desde los ajustes de Android.
5. **Publicidad y consentimiento (Google AdMob & Google UMP SDK):**
   - Para usuarios gratuitos, CHISPA muestra anuncios banner, intersticiales (fuera de reproducción) y anuncios bonificados para desbloquear episodios.
   - En el Espacio Económico Europeo (EEE) y Reino Unido aplicamos el formulario de consentimiento de **Google UMP**. Solo mostramos publicidad personalizada o registramos analítica si otorgas tu consentimiento expreso desde el diálogo legal de *Mi Espacio*.
6. **Moderación y denuncias de contenido (`/content_reports`):**
   - Si envías una denuncia sobre una serie o episodio, guardamos el identificador del elemento reportado, el motivo seleccionado, tus comentarios opcionales y tu `uid` para prevenir abusos y resolver incidencias de derechos o seguridad.
7. **Estabilidad y diagnósticos (Firebase Crashlytics / App Check):**
   - Informes técnicos de fallos con saneamiento automático de correos y tokens antes de su envío, más tokens de integridad **Play Integrity / Firebase App Check**.

---

## 2. Base jurídica (RGPD Art. 6)

- **Ejecución del contrato (Art. 6.1.b):** autenticación, streaming, sincronización de progreso, cartera de Chispas y suscripción VIP.
- **Consentimiento (Art. 6.1.a):** analítica de uso, publicidad personalizada (UMP) y notificaciones push.
- **Interés legítimo y cumplimiento legal (Art. 6.1.c / 6.1.f):** prevención de fraude en pagos, moderación DMCA/contenido ilícito y facturación.

---

## 3. Terceros proveedores (Encargados del tratamiento)

- **Google Firebase** (Authentication, Cloud Firestore, Cloud Functions, Cloud Messaging, App Check, Crashlytics, AI Logic).
- **Google Play Billing** y **Google AdMob / User Messaging Platform (UMP)**.
- **Stripe** (cuando el checkout web esté habilitado por el usuario).

---

## 4. Conservación y eliminación de cuenta y datos

Puedes eliminar tu cuenta de forma directa y gratuita dentro de la app desde **Mi Espacio → Eliminar cuenta y datos**, o escribiendo a **leerenmos@gmail.com** con el asunto *Solicitud de supresión de datos CHISPA*.

La eliminación de cuenta borra tus colecciones personales de perfil, cartera, progreso, favoritos, Mi lista y tokens de dispositivo FCM asociados. Los justificantes fiscales/contables mínimos exigidos por ley o prevención de fraude se conservan bloqueados únicamente durante el plazo legal aplicable.

---

## 5. Derechos de los usuarios y menores

Puedes ejercer tus derechos de acceso, rectificación, supresión, limitación, portabilidad y oposición escribiendo a **leerenmos@gmail.com**.  
CHISPA está dirigida a usuarios mayores de **16 años** (o la edad mínima legal equivalente en tu jurisdicción) y no recopila conscientemente datos de menores de 13 años.
