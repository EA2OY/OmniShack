# 09 — Ecosistema QSL: Software de Gestión, Generadores de Tarjetas, Etiquetas, Bureaux, OQRS y QSL Managers (28 Herramientas y Servicios Verificados)

---

## 1. Software de Gestión QSL, Etiquetas y Diseño de Tarjetas (12 Referentes)

| # | Herramienta | URL / Repo | Licencia / GPLv3 | Funcionalidades clave a adoptar en **OmniShack** |
|---|---|---|---|---|
| 1 | **BV7** (DF3CB) | `df3cb.com/bv/` | Freeware cerrada (EOL) | **Modo QSL Manager multi-log/multi-indicativo**, agrupación multi-QSO por etiqueta/tarjeta y ordenación Bureau por `QSL_VIA` |
| 2 | **DXKeeper + Pathfinder** | `dxlabsuite.com/dxkeeper/` | Freeware cerrada | **Cola QSL (`Hold/Queued/Printed/Sent`)**, retener QSOs esperando más contactos, separación estricta Direct vs. Bureau, soporte térmico y ordenación por país del `QSL_VIA` |
| 3 | **Log4OM v2 QSL Designer** | `log4om.com` | Freeware cerrada | **Botón "Test PDF"** de calibración milimétrica antes de gastar etiquetas y actualización segura de `QSL_SENT`/`QSLSDATE` solo tras confirmar impresión |
| 4 | **Swisslog QSL / Labels** | `swisslogforwindows.com` | Freeware cerrada | Flujo en 2 fases (*Imprimir → Marcar enviadas*), campos condicionales automáticos **`PSE QSL` / `TNX QSL`** según `QSL_RCVD`, importador OQRS |
| 5 | **HamOffice / HAM Label** | `hamoffice.de` · `hamlabel.de` | Comercial cerrada | Editor WYSIWYG anverso/reverso por capas + exportación indistinta a PDF 300 DPI o PNG/JPG digital |
| 6 | **Logger32 + LogPrint** | `logger32.net` | Freeware cerrada | **Selector visual de "Etiqueta inicial #N"** para aprovechar hojas de etiquetas parcialmente gastadas |
| 7 | **Wavelog / Cloudlog QSL** | `github.com/wavelog/wavelog` | **MIT (✅ Compatible)** | **Galería de escaneos front/back adjuntos a cada QSO** + generación PDF nativa de etiquetas/postales sin apps externas |
| 8 | **Open73 QSL Designer** | `open73.com` | Freeware cerrada | Reutilizar el mismo editor visual para **tarjetas QSL** y **diplomas/certificados de activaciones** + log SWL dedicado |
| 9 | **gLabels (`glabels-qt`)** | `github.com/j-evins/glabels-qt` | **GPL-3.0 (✅ Compatible)** | **Reutilizar su base de datos XML estándar de formatos comerciales de etiquetas** (Avery, Herma, Apli, Dymo) + QR en etiquetas |
| 10 | **QSL Maker / printQSL / ADIF2QSL / DigiQSL** | `4sqrp.com` · `sp7dqr.pl` · `digiqsl.com` | Freeware / SaaS cerrado | Flujo **"Quick QSL"** en 3 clics (seleccionar QSOs → foto de campo/plantilla → exportar PNG/PDF o ZIP en lote) |
| 11 | **HAMQ Email QSL / DA6IT** | `hamq.net` · `da6it.de` | Comercial / Freeware | Envío **Email QSL opt-in** bajo demanda (nunca spam automático) con pre-relleno de asunto/destinatario desde el log |
| 12 | **Flujo SWL (Radioescuchas)** | Estándar ADIF `SWL=Y` | Estándar abierto | Buscador rápido de verificación de informes SWL (±10 min por banda/modo) + plantilla **`Confirming SWL Report (QSO with [WKD_CALL])`** sin contaminar DXCC |

---

## 2. Servicios de Bureaux, Impresión, OQRS y QSL Electrónica (10 Servicios)

| # | Servicio | URL | Modelo / Detalles Clave | Integración en **OmniShack** |
|---|---|---|---|---|
| 13 | **QDURE (URE España)** | `https://qsl.ure.es/` | Print-on-demand sin tiradas mínimas (socios URE 8,50 €/100 QSL; no socios 12 €), hasta **6 QSOs/tarjeta**, depósito automático clasificado en URE Bureau + QSL Box | Exportador **ADIF "QDURE-ready"** (filtra países sin Bureau IARU y ya confirmados, agrupa hasta 6 QSOs/tarjeta) + tracker de lotes |
| 14 | **EuroBureauQSL (EURAO/FEDI-EA)** | `https://eurobureauqsl.org/` | Red alternativa mundial (~10 €/año), oficina EA/Andorra `EA3RKF`, comprobador de ADIF online y etiquetas con **código de barras** | Ruta diferenciada `EuroBureauQSL`, opción de código de barras en etiquetas y exportación ADIF para comprobación previa |
| 15 | **URE Bureau / IARU Bureaux** | `ure.es` · `iaru.org` | Clasificación estricta por **entidad DXCC padre** (ej. `G/M/2E` juntos), **país del `QSL_VIA`** si hay manager, tamaño **140×90 mm**, `TO RADIO` en **esquina sup. derecha**, sin clips/sobres | **Asistente de Clasificación Bureau IARU/URE:** agrupa por entidad padre/manager, avisa de países **sin Bureau activo** e imprime separadores de fajos con conteo |
| 16 | **GlobalQSL** | *(Desaparecido)* | Dominio en venta / servicio extinto | **No integrar**; cubrir su hueco con QDURE + exportación limpia para imprentas (LZ1JZ, UX5UO, etc.) |
| 17 | **Club Log OQRS** | `https://clublog.org/` | Estándar mundial Direct (PayPal directo al manager) y Bureau + exportación ADIF de peticiones | Sync nativo + **Importador de cola OQRS ADIF** (para activadores/managers) + botón directo OQRS en cada QSO |
| 18 | **M0OXO / M0URX OQRS** | `m0oxo.com` · `m0urx.com` | QSL Managers profesionales (seguimiento In Queue / Direct Sent / Buro Sent + NIL) | **Ledger financiero Direct/OQRS** (coste, moneda, PayPal ID, SAE/IRC, alerta >90 días sin respuesta) |
| 19 | **eQSL.cc** | `https://www.eqsl.cc/` | Freemium + AG gratuito; endpoints `ImportADIF.cfm`, `DownloadInBox.cfm`, `GeteQSL.cfm` (**rate limit <6/min → ≥11 s entre descargas**, devuelve HTML con `<img src>`, no JPG directo) | Sync bidireccional + **descargador de imágenes WorkManager (≥11 s/tarjeta)** con validación *magic bytes* + caché local |
| 20 | **ARRL LoTW** | `https://lotw.arrl.org/` | Estándar criptográfico DXCC/WAS/VUCC/WAZ (`lotwreport.adi` + subida `.tq8`) | En Android: descarga `lotwreport.adi` + firma nativa `.tq8` (`BouncyCastle` MIT + **Android KeyStore**, patrón `TaffyQSL` GPLv3 + `config.xml` ARRL) + puente Wavelog |
| 21 | **QRZ.com Logbook** | `https://logbook.qrz.com/` | Confirmaciones doble ciego + importación desde LoTW (API requiere suscripción XML) | Sync API + matriz unificada de confirmaciones (**Papel \| LoTW \| eQSL \| QRZ \| ClubLog \| DCL**) |
| 22 | **DCL (DARC Community Logbook)** | `https://dcl.darc.de/` | Centraliza confirmaciones europeas/alemanas (DOK/SDOK, WAE, DLD, EU-DX) | Soporte completo de campos ADIF 3.1.x **`DCL_QSL_*`** y **`DARC_DOK`** |

---

## 3. Bases de Datos y APIs de QSL Managers (`QSL_VIA`) (6 Fuentes)

| # | Fuente | Endpoint / Acceso | Licencia / Coste | Uso en **OmniShack** (Cascada con caché 7–30 días) |
|---|---|---|---|---|
| 23 | **`qslinfo.de`** (DL1SBF/DJ5CW) | **`GET https://www.qslinfo.de/api/v1/call/{callsign}`** (REST JSON) | **Gratis / Pública** | **Fuente primaria gratuita por defecto** para resolver `QSL_VIA` |
| 24 | **HamQTH XML API** | `https://www.hamqth.com/xml.php` (`qsl_via`, `lotw`, `eqsl`, `qsl`) | **Gratis** (cuenta ham) | Fuente secundaria gratuita + dirección postal y preferencias |
| 25 | **QRZ XML API** | `https://xmldata.qrz.com/` (`qslmgr`, `mqsl`, `lotw`, `eqsl`, dirección) | Suscripción XML | Enriquecimiento completo e insignias de preferencia (*LoTW-only*, *Direct*, *Via...*) |
| 26 | **IK3QAR QSL Manager DB** | `https://www.ik3qar.it/` (sin API REST; comando DXSpider `SH/IK3QAR <call>`) | Comunitaria gratuita | Integración respetuosa vía comando DXSpider + botón web (sin scraping) |
| 27 | **Club Log / DXWatch OQRS** | `clublog.org` / `dxwatch.com` | Gratuito | Botón contextual "Comprobar OQRS" en QSO y DX Cluster |
| 28 | **Listas Offline CSV (`GoList` legacy)** | Importación local `CALL → QSL_VIA` | Local usuario | Soporte de **override/listas offline CSV** para expediciones sin cobertura |

---

## 4. Estándares Físicos, Etiquetas Europeas y Librerías Android GPLv3

### Tarjeta QSL Internacional (IARU / URE / DARC)
* **Corte neto:** **140 × 90 mm** (`396.85 × 255.12 pt` · **1654 × 1063 px @ 300 DPI**). Variante ARRL: `5.5 × 3.5 in` (`139.7 × 88.9 mm`).
* **Sangrado (*Bleed*):** +2 mm por lado (**144 × 94 mm**, `1701 × 1110 px`) o +3 mm (**146 × 96 mm**); **zona segura interior 4–5 mm**.
* **Imposición A4 casera:** **2×2 rotadas 90°** (`180 × 280 mm` + marcas de corte) con página 2 espejada en columnas para impresión dúplex.
* **Regla de oro URE/DARC:** Bloque `TO RADIO / VIA` **siempre en la esquina superior derecha del reverso** y borde inferior limpio.

### Geometría Exacta de Etiquetas Adhesivas A4 (Apli / Herma / Avery)
* **70 × 37 mm** (3×8 = **24/A4**, M.Sup `0.5 mm`, M.Izq `0`, Paso `70×37`) — *Avery 3474 / Herma 4464 / Apli 01273* (el más usado en España/Europa).
* **70 × 36 mm** (3×8 = **24/A4**, M.Sup `4.5 mm`, M.Izq `0`, Paso `70×36`) — *Avery 3475 / Herma 4360 / Apli 01274*.
* **70 × 42.4 mm** (3×7 = **21/A4**, M.Sup `0.1 mm`, M.Izq `0`, Paso `70×42.4`) — *Avery 3478 / Herma 4460 / Apli 01276*.
* **99.1 × 38.1 mm** (2×7 = **14/A4**, M.Sup `15.15 mm`, M.Izq `4.65 mm`, Paso `101.6×38.1`) — *Avery L7163 / Herma 4219 / Apli 01272* (multi-QSO 4–5 filas + QR).
* **63.5 × 38.1 mm** (3×7 = **21/A4**, M.Sup `15.15 mm`, M.Izq `7.20 mm`, Paso `66.04×38.1`) — *Avery L7160*.
* **105 × 37 mm** (2×8 = **16/A4**, M.Sup `0.5 mm`, M.Izq `0`, Paso `105×37`) — *Avery 3481 / Apli 01271*.

### Impresoras Térmicas Directas (Sin SDK Propietarios)
* **Brother QL (QL-700/800/810W/820NWB):** Rollos `DK-11201` (29×90 mm), `DK-11208` (38×90 mm), `DK-11202` (62×100 mm), `DK-22205` (62 mm continuo) → Android `PrintManager` + protocolo abierto **`brother_ql` (GPLv3)** sobre TCP:9100 / BT SPP.
* **DYMO LW450:** `99010` (28×89 mm), `99012` (36×89 mm) *(evitar LW550 por chip DRM RFID)*.
* **Portátiles Bluetooth (Phomemo M110/M220, genéricas 58/80 mm, Niimbot B1/B21/B3S):** **`DantSu/ESCPOS-ThermalPrinter-Android` (MIT)** para ESC/POS y protocolo abierto **`niimbluelib` (MIT)** para Niimbot BLE.

### Librerías Android Compatibles con GPLv3
* **`android.graphics.pdf.PdfDocument` + `PrintManager`** (SDK nativo AOSP, Apache-2.0): PDF vectorial (72 pt) con fotos incrustadas a 300 DPI reales.
* **`com.google.zxing:core`** (Apache-2.0) o **`io.nayuki:qrcodegen`** (MIT, ~20 KB): `BitMatrix` dibujada como **QR 100% vectorial** en PDF.
* **`Coil 3` + `androidx.exifinterface`** (Apache-2.0): lectura EXIF de rotación y GPS/altitud de fotos de campo.
* **`gLabels` XML** (`GPL-3.0`): catálogo abierto de medidas de etiquetas.
