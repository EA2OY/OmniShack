# 03 — Libros de Guardia (Logbooks), Concursos (incl. EA/URE) y APIs de Sincronización QSO/QSL (26 Apps + 9 APIs)

---

## Parte 1: Tabla Comparativa de 26 Logbooks y Contest Loggers Verificados

| # | App | Categoría | Plataformas | Licencia exacta | Formatos clave | Sync QSL / APIs |
|---|---|---|---|---|---|---|
| 1 | **WinURECon** | Concurso EA/URE | Windows (portable) | Freeware (URE) | Cabrillo, EDI, ADIF | Exportación a robots URE / log general |
| 2 | **KLog** (EA4K) | Logbook general | Linux, Win, macOS | **GPL-3.0** | ADIF 3.1, CSV | LoTW (TQSL), eQSL, ClubLog, QRZ, WSJT-X UDP |
| 3 | **Swisslog** (EA3GCV) | Logbook + EA/URE | Windows | Freeware | ADIF 3.1, CSV | LoTW, eQSL, ClubLog, QRZ, HRDLog, HamQTH, GDURE (DME/VGE) |
| 4 | **Log4OM v2** | Logbook general | Windows | Freeware | ADIF 3.1, CSV, PDF | LoTW, eQSL, QRZ, ClubLog, HRDLog, HamQTH, Web-POST, WSJT-X |
| 5 | **Cloudlog** | Logbook web | Self-hosted (PHP/Docker) | **MIT** (marca restringida) | ADIF 3.1, Cabrillo | LoTW (`.p12` PHP/OpenSSL), eQSL, QRZ, ClubLog, HRDLog, REST API |
| 6 | **Wavelog** | Logbook web | Self-hosted (PHP/Docker) | **MIT** | ADIF 3.1, Cabrillo, CSV | LoTW (`.p12`), eQSL, QRZ, ClubLog, HRDLog, REST `/api/qso` |
| 7 | **CQRLOG** | Logbook general | Linux | **GPL-2.0** | ADIF, Cabrillo, CSV | LoTW, eQSL, ClubLog, HamQTH, HRDLog, WSJT-X |
| 8 | **QLog** (`foldynl`) | Logbook moderno | Linux, Win, macOS | **GPL-3.0** | ADIF 3.1.4+, CSV | LoTW, eQSL, ClubLog, QRZ, HRDLog, Wavelog/Cloudlog |
| 9 | **RUMlogNG** (+2Go) | Logbook + concurso | macOS, iOS/iPadOS | Freeware | ADIF 3.1, Cabrillo, CSV | LoTW, eQSL, ClubLog, QRZ, HRDLog, iCloud |
| 10 | **MacLoggerDX** | Logbook general | macOS | Comercial | ADIF 3.1, CSV | LoTW, eQSL, ClubLog, QRZ, HamQTH, WSJT-X |
| 11 | **N1MM Logger+** | Concurso | Windows | Freeware | Cabrillo, ADIF, EDI | UDP XML broadcast, ClubLog, Scoreboards |
| 12 | **DXLog.net** | Concurso / DXped | Windows | Freeware / Donationware | Cabrillo, EDI, ADIF | ClubLog live stream, Scoreboards, LAN |
| 13 | **Win-Test** | Concurso pro | Windows | Comercial / Shareware | Cabrillo, EDI, ADIF | LAN multi-op, Lua scripting |
| 14 | **WriteLog** | Concurso | Windows | Comercial | Cabrillo, ADIF, EDI | LAN, audio multipista vinculado a QSO |
| 15 | **Not1MM** (K6GTE) | Concurso moderno | Linux, macOS | **GPL-3.0** | Cabrillo, ADIF | Plugins concurso, UDP estilo N1MM, QRZ/HamQTH |
| 16 | **DXKeeper** (DXLab) | Logbook DXing | Windows | Freeware (no comercial) | ADIF 3.1, Cabrillo | LoTW, eQSL, ClubLog, QRZ (máximo rigor bidireccional) |
| 17 | **Logger32** | Logbook clásico | Windows | Freeware | ADIF 3.1, CSV | L32LogSync (LoTW/eQSL/ClubLog/QRZ), WSJT-X UDP |
| 18 | **ACLog** (N3FJP) | Logbook + suite | Windows | Shareware / Comercial | ADIF 3.1, CSV, Cabrillo | LoTW, eQSL, ClubLog, QRZ, TCP XML API local |
| 19 | **Fast Log Entry (FLE)** | Entrada rápida | Windows | Freeware | ADIF 3.1, Cabrillo, SOTA CSV | Offline-first (shorthand para papel/portable) |
| 20 | **HamOffice** | Logbook + QSL | Windows | Comercial (anual) | ADIF, CSV, Cabrillo | LoTW, eQSL, ClubLog, QRZ, DCL (DARC) |
| 21 | **UCXLog** | Logbook + concurso | Windows | Shareware | ADIF, Cabrillo, EDI | LoTW, eQSL, ClubLog, DCL, QRZ |
| 22 | **SkookumLogger** | Concurso macOS | macOS | Freeware cerrada | Cabrillo, ADIF | Live scoreboards, validación en vivo |
| 23 | **Open73** *(aclaración OpenLogger)* | Logbook moderno | Linux, Win, macOS | Freeware cerrada | ADIF 3.1, CSV | HamQTH lookup, SQLite/MySQL (incl. SWL Log) |
| 24 | **PyQSO** | Logbook ligero | Linux (Python/GTK) | **GPL-3.0+** | ADIF, Cabrillo | HamQTH/QRZ lookup, SQLite minimalista |
| 25 | **GridTracker 2** | Hub FT8 + Sync | Win, Linux, macOS | **BSD-3-Clause** | ADIF 3.1 | Fan-out LoTW/eQSL/QRZ/ClubLog/Wavelog/HRDLog |
| 26 | **Ham2K PoLo** | Logbook portable | Android, iOS | **MPL-2.0** | ADIF 3.1.4+ (POTA/SOTA/WWFF) | QRZ, POTA/SOTA/WWFF spots, sync nube |

*(Nota verificada: no existe un logbook consolidado de radioafición llamado "OpenLogger"; el referente moderno de esa familia es **Open73**).*

---

## Parte 2: Qué Adoptar de Cada Referente (Doble Velocidad: Sencillez + Potencia)

1. **De WinURECon (URE España):**
   - **Modo Rápido / Concurso EA:** Entrada de 1 fila ultrarrápida (`Callsign → RST → Intercambio → Enter`), reconocimiento de prefijos `EA/EB/EC/ED`, bases de datos offline de provincias/DME/indicativos históricos EA, control de duplicados y generación impecable de **Cabrillo** y **EDI (REG1TEST V-UHF)** para los robots de `concursos.ure.es`.
2. **De Swisslog (EA3GCV):**
   - **Tabla relacional `qso_awards` (N:M):** Un mismo QSO acredita simultáneamente **DME + VGE/DVGE + DCE + DEE + DEFE + POTA + SOTA + DXCC + IOTA**.
   - Parser regex de comentarios/spots que extrae automáticamente referencias (`DME-28079`, `EA2/NV-001`, `ES-0123`) y comprueba al instante si falta para diploma.
3. **De KLog (EA4K, GPL-3.0) y QLog (GPL-3.0):**
   - Modelo SQLite limpio 1:1 con **ADIF 3.1.4+**, pestañas secundarias no intrusivas (básico visible por defecto), **Perfiles separados de Estación / Rig / Antena** y panel unificado de **"Sync Queue"** por servicio.
4. **De Cloudlog / Wavelog (MIT):**
   - Entidad **`StationProfile`** seleccionable en 1 toque (inyecta `MY_GRIDSQUARE`, `MY_POTA_REF`, `MY_SOTA_REF`, `MY_CNTY`/DME automáticamente) y estado de confirmación independiente por canal.
5. **De DXKeeper:**
   - Máquina de estados QSL estricta por servicio según ADIF (`N` / `R` / `Q` / `Y` / `V` / `I`) y detección de discrepancias al descargar confirmaciones sin destruir datos del usuario.
6. **De Log4OM v2:**
   - **Motor de diplomas definido en JSON descargable** (actualizable sin recompilar la app) y **backup automático rotativo ADIF** al cerrar sesión.
7. **De Fast Log Entry (FLE) y Ham2K PoLo:**
   - **Herencia de contexto ("sticky defaults")**, agrupación por **"Operación / Sesión"** (activación portable o concurso), y campo rápido inteligente de una sola línea (`EA2OY 599 ES-0123`).
8. **De CQRLOG, Logger32 y RUMlogNG:**
   - Caché local de miembros **LoTW / eQSL** para mostrar badges en vivo, ventana instantánea de **"QSOs previos"** al teclear un indicativo, y código de colores coherente en toda la app (Nuevo DXCC / Nueva Banda / Trabajado / Confirmado).
9. **De N1MM+, DXLog, Win-Test y Not1MM (GPL-3.0):**
   - **Definiciones de concursos declarativas (UDC/JSON)**, **Super Check Partial (SCP)** offline, *Rate Meter* (QSOs/h últimos 10/60 min), SQLite en modo **WAL** a prueba de cortes de energía y emisión opcional de UDP XML estilo N1MM/WSJT-X.
10. **De ACLog y Open73:**
    - **Onboarding en <60 s**, campos personalizados mapeables a ADIF, modo **SWL Log** y paginación virtual/índices compuestos SQLite para manejar >100.000 QSOs con fluidez en Android.

---

## Parte 3: Especificación Técnica de las 9 APIs Online QSO/QSL y Diplomas

### 1. QRZ Logbook API (`logbook.qrz.com`)
- **Endpoint:** `POST https://logbook.qrz.com/api` (`application/x-www-form-urlencoded`), requiere suscripción XML+ y cabecera **`User-Agent`** descriptiva.
- **Auth:** `KEY=<Logbook API Key>`.
- **Acciones:** `ACTION=INSERT` (`ADIF=...<eor>`), `ACTION=FETCH` (`AFTERLOGID=...`), `STATUS`, `DELETE`.
- **Trampa clave:** `FETCH` devuelve el ADIF escapado en HTML (`&lt;call:5&gt;`) → ejecutar **`htmlUnescape()`** antes de parsear.
- **Callbook lookup:** `https://xmldata.qrz.com/xml/current/` (token de sesión `s=`).

### 2. eQSL.cc API
- **Subida:** `POST https://www.eqsl.cc/qslcard/importADIF.cfm` (o `realtime.cfm`) con `ADIFData` llevando `<EQSL_USER>`, `<EQSL_PSWD>` y `<APP_EQSL_QTH_NICKNAME>`.
- **Descarga InBox:** `DownloadInBox.cfm` con `UserName`, `Password`, `RcvdSince` (`YYYYMMDDHHMM`); devuelve enlace a `.adi` con `APP_EQSL_AG` (*Authenticity Guaranteed*).
- **Precauciones:** Contraseñas largas (>~25 chars) o símbolos raros fallan; *rate-limiting* estricto → backoff exponencial y no sobrescribir `RST_RCVD` si viene vacío.

### 3. Club Log API (`clublog.org`)
- **Tiempo real (1 QSO):** `POST https://clublog.org/realtime.php` (`email`, `password` App Password, `callsign`, `api` developer key, `adif`).
- **Lotes iniciales:** `putlogs.php` (multipart `.adi`) — **NUNCA** llamar a `putlogs.php` en bucle 1 a 1 (baneo de IP).
- **Descarga / DXCC:** `getadif.php` + descarga de `cty.xml` (excepciones históricas de prefijos más precisas que `cty.dat`).

### 4. HRDLog.net API
- **Subida:** `POST http://robot.hrdlog.net/NewEntry.aspx` con `Callsign`, `Code` (*Upload Code*, distinto del password web), `ADIFData` y `App`.
- **On-Air:** `OnAir.aspx` para publicar frecuencia/modo actual.

### 5. HamQTH API v2 (`hamqth.com`)
- **Subida REST moderna:** `Authorization: Bearer <TOKEN>`; lotes en `POST https://www.hamqth.com/api/v2/log/uploads` (`.adi`/`.zip`/`.gz` hasta 20 MB); CRUD en vivo en `POST/PUT/DELETE https://www.hamqth.com/api/v2/log/qso`.
- **Lookup gratuito (alternativa a QRZ):** `https://www.hamqth.com/xml.php?u=...&p=...` → `session_id` → consulta XML por indicativo.

### 6. Wavelog / Cloudlog REST API (Self-Hosted)
- **QSO:** `POST https://<servidor>/index.php/api/qso` con JSON `{key, station_profile_id, type: "adif", string: "...<eor>"}`.
- **CAT/Radio:** `POST https://<servidor>/index.php/api/radio` con frecuencia, modo y potencia.

### 7. LoTW (ARRL) en Android — Estrategia Completa
- **Descarga de confirmaciones (100% directa HTTPS):** `GET/POST https://lotw.arrl.org/lotwuser/lotwreport.adi` (`login`, `password`, `qso_query=1`, `qso_qsl=yes`, `qso_qslsince=YYYY-MM-DD`, `qso_qsldetail=yes`, `qso_mydetail=yes`).
- **Subida firmada (`.tq8`) en Android — Soportar las 3 vías:**
  1. **Nativa on-device (inspirada en `TaffyQSL`, GPL-3.0):** Importar certificado `.p12` en **Android KeyStore**, firmar `tCERT`/`tSTATION`/`tCONTACT` (`SIGN_LOTW_V2.0`) + GZIP y subir por `POST multipart` a `https://lotw.arrl.org/lotwuser/upload` (manteniendo tabla de bandas/modos actualizada).
  2. **Puente Wavelog/Cloudlog:** La app sube por `/api/qso` y el servidor doméstico firma con `.p12` automáticamente.
  3. **Exportación incremental ADIF ("pendientes de LoTW"):** Para usuarios que prefieran firmar desde TQSL en PC.

### 8. URE / GDURE / DME / VGE (España)
- **GDURE (`ure.es`)** opera mediante subida web de ADIF diferenciando **Log de Actividad (`/P`)** y **Log Personal** (más cruce con LoTW/eQSL).
- **Implementación objetivo:** Catálogo offline de los **8.131 códigos DME** + **VGE** con sugerencia automática por GPS, exportación ADIF lista por actividad para GDURE, y **Cabrillo / EDI REG1TEST** para `concursos.ure.es`.

### 9. POTA (`pota.app`) / LLOTA (`llota.app`) / SOTA / WWFF (Operación Portable `*OTA`)
- **Estándar ADIF 3.1.4+:** Escribir siempre **campos modernos** (`POTA_REF`/`MY_POTA_REF`, `SOTA_REF`/`MY_SOTA_REF`, `WWFF_REF`/`MY_WWFF_REF`) **en paralelo con los legacy** (`SIG`/`SIG_INFO`, `MY_SIG`/`MY_SIG_INFO`) para compatibilidad total.
- **POTA (`https://pota.app`):**
  - Plataforma central de Parks on the Air con vistas Tarjetas/Tabla/Lista/Mapa/Globo, integración RBN/PSKReporter, seguimiento de premios activador/cazador y soporte P2P/N-fers (mín. 10 QSOs).
  - Spots y catálogo: `https://api.pota.app/spot/activator` y `https://pota.app/all_parks_ext.csv`.
  - Convención de nombre de fichero: `INDICATIVO@PARQUE-YYYYMMDD.adi`.
- **LLOTA (`https://llota.app` — *Lakes and Lagoons On The Air*):**
  - Programa en auge para lagos, lagunas y embalses (operación ≤200 m de orilla o `/MM`, mín. 10 QSOs).
  - **API pública de spots:** `https://llota.app/api/public/spots` (polling ~60 s, ya usada por loggers como Swisslog).
  - **Etiquetas ADIF:** `<MY_SIG:5>LLOTA` + `<MY_SIG_INFO:...>` (activador) y `<SIG:5>LLOTA` + `<SIG_INFO:...>` (cazador / **L2L** *Lake-to-Lake*).
- **SOTA (`sota.org.uk` / `sotadata.org.uk`):** **SOTA CSV v2** o ADIF (spots: `https://api2.sota.org.uk/api/spots/{count}/all`, caché 90 s; mín. 4 QSOs).
- **WWFF (`wwff.co`):** `INDICATIVO@EAFF-XXXX YYYYMMDD.adi` (spots: `https://spots.wwff.co/static/spots.json`, polling ≥30 s; mín. 44 QSOs).

---

## Parte 4: Modelo de Datos SQLite (Room + WAL) Recomendado

- `station_profiles` (indicativo, grid 6/8, DXCC, CQ/ITU, DME, POTA/LLOTA/SOTA/WWFF, rig/antena).
- `operations` (sesión diaria, activación portable o concurso con sus metadatos).
- `qsos` (campos ADIF 3.1.4+ normalizados + `uuid` + `extra_adif_json` + índices compuestos `(call, band, mode, qso_date)`).
- `qso_awards` (relación N:M `(qso_id, award_code, reference, status)`).
- `qso_sync_status` (`(qso_id, service, upload_status, upload_ts, download_status, download_ts, remote_id, last_error)` con estados `N/R/Q/Y/V/I`).
- `sync_queue` (cola persistente offline-first con reintentos exponenciales para fan-out).
