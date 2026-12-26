# Especificación del Módulo QSL Manager, Diseñador de Tarjetas, Etiquetas y Bureaux (`:feature-qsl`)

Este documento especifica el sistema completo de gestión, diseño, impresión, etiquetado, bureautización y envío digital de tarjetas **QSL** de **OmniShack** (100% libre bajo **GPLv3**, sin SDKs propietarios).

---

## 1. Arquitectura de `:feature-qsl` (7 Bloques Integrados)

### Bloque 1 — Modelo de Datos QSL Completo (ADIF 3.1.4+ + Ledger Direct/OQRS)
Extiende `:core-logbook` (Room SQLite WAL) con dos tablas dedicadas y todos los campos estándar ADIF (`QSL_SENT`, `QSL_RCVD`, `QSL_SENT_VIA` [`B`/`D`/`E`/`M`], `QSL_RCVD_VIA`, `QSL_VIA`, `QSLMSG`, `QSLSDATE`, `QSLRDATE`, `LOTW_QSL_*`, `EQSL_QSL_*`, `CLUBLOG_QSO_UPLOAD_*`, `QRZCOM_QSO_UPLOAD_*`, `DCL_QSL_*`, `DARC_DOK`, `SWL`):

* **`qsl_queue` (Cola de Impresión/Envío Transaccional):** `id`, `qso_uuid`, `channel` (`BUREAU_IARU`, `EUROBUREAUQSL`, `QDURE`, `DIRECT`, `OQRS_DIRECT`, `OQRS_BUREAU`, `EMAIL_QSL`, `SWL_REPLY`), `status` (`HOLD`, `QUEUED`, `PRINTED_UNCONFIRMED`, `SENT`), `resolved_via_call`, `effective_dxcc`, `batch_id`, `created_at`.
* **`qsl_direct_ledger` (Libro Contable Direct/OQRS):** `id`, `qso_uuid`, `direction` (`OUTGOING`, `INCOMING_MANAGER`), `method` (`SAE`, `SASE`, `GREEN_STAMPS`, `IRC`, `PAYPAL_OQRS`, `BANK`), `amount`, `currency` (`EUR`, `USD`, `GBP`), `paypal_tx_id`, `postal_address`, `sent_date`, `received_date`, `state` (`PENDING`, `RECEIVED`, `LOST`, `CLAIMED`), `notes`.
* **`qsl_media` (Galería Visual de Tarjetas):** `id`, `qso_uuid`, `source` (`PHYSICAL_SCAN_FRONT`, `PHYSICAL_SCAN_BACK`, `EQSL_DOWNLOAD`, `GENERATED_CARD`), `local_file_path`, `downloaded_at`.
* **`qsl_templates` (Plantillas JSON Reutilizables):** Diseño declarativo en milímetros de tarjetas QSL (anverso/reverso), etiquetas y **diplomas/certificados de activaciones**.

---

### Bloque 2 — Motor Único de Renderizado en Milímetros (`QslCardRenderer` & `QslLabelSheetRenderer`)
Un único motor declarativo sobre `android.graphics.Canvas` parametrizado por `pxPerMm: Float` garantiza **100% de fidelidad WYSIWYG** entre:
1. **Preview interactivo en Compose:** Editor táctil con *pan & zoom* sobre la foto de campo (relación 140:90) y posicionado de capas (texto, tabla multi-QSO, badges `*OTA`/DME, sellos y QR).
2. **Exportación PNG/JPEG 300 DPI:** `1654 × 1063 px` (neto) o `1701 × 1110 px` (con sangrado 2 mm) para imprenta o mensajería rápida (versión optimizada ~300–600 KB para WhatsApp/Telegram/Email).
3. **Exportación PDF Vectorial (`android.graphics.pdf.PdfDocument`):**
   - Textos, líneas, tablas, marcas de corte y **códigos QR** (dibujados directamente desde la `BitMatrix` de `ZXing`/`Nayuki` como rectángulos/paths vectoriales) a nitidez infinita.
   - Fotografía de fondo embebida a **300 DPI reales** mapeada al `RectF` físico en puntos (72 pt/in), nunca reescalada a baja resolución.
   - **Modos de salida PDF:**
     - **Tarjeta individual 140 × 90 mm** (o ARRL `5.5 × 3.5 in`) con sangrado 2–3 mm y marcas de corte para imprenta profesional.
     - **Hoja A4 2×2 Dúplex** (4 tarjetas rotadas 90° con marcas de corte + página 2 espejada en columnas para imprimir anverso/reverso en cartulina doméstica).
     - **Hojas de Etiquetas A4** (geometría exacta al 0,1 mm) e **impresoras térmicas de rollo**.
4. **Reglas de oro físicas integradas por defecto:**
   - En el reverso, el bloque **`TO RADIO / VIA`** se coloca siempre en la **esquina superior derecha** (exigencia de clasificación de URE/DARC/IARU) y se respeta margen limpio en el borde inferior.
   - **Marcado automático `PSE QSL` / `TNX QSL`:** Si `QSL_RCVD == Y` marca `TNX QSL`; si no, marca `PSE QSL`.
   - **Agrupación Multi-QSO (1 a 6 QSOs por tarjeta/etiqueta):** Agrupa automáticamente contactos con el mismo corresponsal siempre que coincidan `STATION_CALLSIGN`, `MY_GRIDSQUARE` y referencia de activación.

---

### Bloque 3 — Etiquetas Adhesivas A4 + Impresoras Térmicas Directas
* **Presets europeos A4 verificados + catálogo XML compatible con `gLabels` (`GPL-3.0`):**
  - `70 × 37 mm` (3×8 = 24 · Apli 01273 / Herma 4464 / Avery 3474)
  - `70 × 36 mm` (3×8 = 24 · Apli 01274 / Herma 4360 / Avery 3475)
  - `70 × 42.4 mm` (3×7 = 21 · Apli 01276 / Herma 4460 / Avery 3478)
  - `99.1 × 38.1 mm` (2×7 = 14 · Apli 01272 / Herma 4219 / Avery L7163)
  - `63.5 × 38.1 mm` (3×7 = 21 · Avery L7160)
  - `105 × 37 mm` (2×8 = 16 · Apli 01271 / Avery 3481)
  - + Editor de dimensiones personalizadas.
* **UX imprescindible de impresión:**
  - **Mapa interactivo "Empezar en etiqueta #N"** para reutilizar hojas parcialmente gastadas.
  - **Calibración `ΔX / ΔY` (±0,1 mm)** + botón **"Test PDF (solo bordes)"** para comprobar alineación a trasluz sobre papel normal.
  - **Confirmación transaccional en 2 pasos:** Primero imprime/genera el PDF → el usuario confirma que no hubo atasco → solo entonces se marca `QSL_SENT = Y` y `QSLSDATE`.
* **Impresoras Térmicas Directas (1 etiqueta al instante, sin SDK propietarios):**
  - Impresión nativa vía **Android `PrintManager`** con tamaños exactos (`29×90`, `38×90`, `62×100`, `50×30`, `70×40 mm`).
  - Driver abierto **ESC/POS Bluetooth/USB/TCP** (`DantSu/ESCPOS-ThermalPrinter-Android`, MIT) para Phomemo y térmicas genéricas 58/80 mm.
  - Protocolo abierto **Brother QL Raster** (`brother_ql`, GPLv3) sobre TCP:9100 / BT SPP y protocolo abierto **Niimbot BLE** (`niimbluelib`, MIT) como extensiones directas sin binarios cerrados.

---

### Bloque 4 — Asistente de Bureaux (IARU / URE / QDURE / EuroBureauQSL)
1. **Clasificador automático IARU / URE:**
   - Resuelve el **país de destino efectivo** usando el DXCC del **`QSL_VIA`** cuando existe manager (p. ej. `3Y0J VIA M0URX` se clasifica en el fajo de **Inglaterra `G`**).
   - Agrupa todos los prefijos secundarios bajo su **entidad padre IARU** (`G`, `M`, `2E` juntos).
   - Detecta y advierte de **entidades sin Bureau IARU activo** (lista JSON actualizable) para evitar desperdiciar tarjetas.
   - Imprime **separadores de fajos por país** con el conteo de tarjetas de cada bloque.
2. **Exportador "QDURE-ready" (`qsl.ure.es`):** Filtra QSOs ya confirmados y entidades sin Bureau, agrupa hasta **6 QSOs por tarjeta** y genera el ADIF listo para subir a QDURE, registrando el lote enviado.
3. **Canal `EuroBureauQSL` (FEDI-EA / EURAO `EA3RKF`):** Ruta independiente en cola, opción de incluir **código de barras** en etiquetas para agilizar el procesado en punto central y exportación ADIF para comprobación previa de miembros.

---

### Bloque 5 — Modo QSL Manager + Importador Club Log OQRS + Cascada `QSL_VIA`
* **Modo QSL Manager (estilo BV7 / DXKeeper):** Permite gestionar colas QSL separadas por `STATION_CALLSIGN` / `OPERATOR` / activación (`/P`, radioclub, indicativo especial o terceros).
* **Importador de peticiones ADIF de Club Log OQRS:** Ingiere el fichero OQRS, separa automáticamente colas **Direct** vs. **Bureau**, importa direcciones postales/notas y evita duplicar envíos ya realizados.
* **Cascada de resolución automática de `QSL_VIA` (con caché local 7–30 días):**
  1. Override / lista CSV offline local del usuario.
  2. **`qslinfo.de` REST API** (`GET https://www.qslinfo.de/api/v1/call/{callsign}` — gratuita y JSON limpio).
  3. **HamQTH XML API** (`qsl_via`, `lotw`, `eqsl`, dirección — gratuita).
  4. **QRZ XML API** (`qslmgr`, `mqsl`, `lotw`, `eqsl`, dirección — si hay suscripción).
  5. Consulta opcional DXSpider `SH/IK3QAR <call>` + botón directo **"Abrir OQRS en Club Log"**.
* **Alertas de seguimiento Direct/OQRS:** Aviso cuando un envío directo/PayPal supera los 90 días sin confirmación y resumen de gasto anual en QSLs.

---

### Bloque 6 — Flujo "Foto de Campo → Tarjeta Digital en 10 s" + Email QSL Responsable + Diplomas
* **Generación rápida con foto EXIF:** Sacar foto del equipo/parque/cumbre/vértice → leer EXIF (orientación + GPS/altitud opcional) → elegir preset (*Clásica Postal*, *Activación POTA/LLOTA/SOTA/DME/DVGE*, *Conmemorativa*, *Minimalista*) → inserción automática de **código QR** (QRZ / enlace parque-cumbre / resumen verificable del QSO).
* **Modo Lote (Batch):** Generar en segundo plano un ZIP con las N tarjetas PNG/PDF personalizadas de toda una activación.
* **Compartir en 1 toque:** `Intent.ACTION_SEND` (WhatsApp, Telegram, Email) con asunto pre-rellenado.
* **Email QSL estrictamente *opt-in*:** Envío por SMTP del usuario solo a petición expresa (nunca envío masivo no solicitado para respetar la etiqueta radioaficionada).
* **Reutilización para Diplomas/Certificados:** El mismo editor genera certificados descargables/compartibles para actividades especiales o radioclubes.

---

### Bloque 7 — Galería eQSL.cc + Escaneos Físicos + Verificador y Tarjetas SWL
* **Galería visual unificada por QSO:** Escaneo con cámara (recorte automático 140:90) de anverso/reverso de tarjetas en papel + tarjetas descargadas de **eQSL.cc**.
* **Descargador seguro de eQSL.cc (`GeteQSL.cfm`):**
  - Flujo en 2 pasos (parseo de `<img src>` desde respuesta HTML + descarga GET validando `Content-Type` y *magic bytes* JPEG/PNG >4 KB).
  - **Cola `WorkManager` con rate-limit estricto (≥11 s entre tarjetas)** para respetar el límite de <6/min de eQSL.cc, con caché permanente local.
* **Soporte SWL completo:**
  - **Verificador rápido de informe SWL:** Introduce fecha/hora UTC, banda y modo → busca en ±10 min en tu log y muestra exactamente con qué estación estabas haciendo QSO (`WKD_CALL`).
  - **Plantilla SWL dedicada:** Cambia cabecera a `Confirming SWL Reception Report`, muestra `HRD` + `WKD / STATION WORKED` + `RST/SINPO/dB`, y guarda el registro con `SWL=Y` sin contaminar estadísticas DXCC.

---

## 2. Checklist Obligatorio de Definition of Done (`:feature-qsl`)
- [ ] PDF individual `140×90 mm` con sangrado 2 mm y PDF A4 `2×2` dúplex verificados con medidas exactas al milímetro, foto a 300 DPI reales y QR vectorial.
- [ ] Presets europeos A4 (`70×37`, `70×36`, `70×42.4`, `99.1×38.1`, `63.5×38.1`, `105×37`) probados con selector "Etiqueta #N", calibración `ΔX/ΔY`, Test PDF y confirmación en 2 pasos.
- [ ] Impresión térmica verificada vía `PrintManager` + protocolo abierto ESC/POS / Brother QL Raster.
- [ ] Clasificador Bureau IARU/URE verificado con casos de prueba: prefijos secundarios (`M`/`2E`→`G`), enrutado por país de `QSL_VIA` (`3Y0J via M0URX`→`G`) y alerta de países sin Bureau.
- [ ] Exportadores **QDURE-ready** y **EuroBureauQSL** + importador **Club Log OQRS ADIF** + **Ledger Direct/OQRS** probados con tests unitarios.
- [ ] Cascada `QSL_VIA` (`qslinfo.de` → HamQTH → QRZ) con caché y pruebas MockWebServer.
- [ ] Descargador `GeteQSL.cfm` con throttler ≥11 s y validación anti-HTML verificado en test.
- [ ] Generador "Foto de campo → PNG/PDF en 10 s" (individual y lote ZIP) + flujo completo de verificación y tarjeta **SWL** operativos.
