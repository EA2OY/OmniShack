# Especificación del Sistema de Libros de Guardia, Concursos (EA/URE), Diplomas, Sincronización QSL y Operación Portable

Este documento define las capas `:core-logbook`, `:core-awards`, `:core-sync`, `:feature-logbook` y `:feature-portable`.

---

## 1. Filosofía: Logbook de "Doble Velocidad"

El libro de guardia debe satisfacer simultáneamente dos perfiles sin abrumar al usuario:

1. **Velocidad y sencillez tipo WinURECon / Fast Log Entry / Ham2K PoLo:**
   - **Modo Rápido / Concurso / Portable:** Pantalla despejada de 1 sola línea (`Indicativo → RST → Intercambio/Ref → Guardar`) o **entrada inteligente unificada** (`EA2OY 599 ES-0123` parseado automáticamente).
   - **Callsign Stacking** (apilado de indicativos en pile-ups, estilo PoLo).
   - **Herencia de contexto (*sticky defaults*):** Banda, modo, potencia, perfil de estación y referencia activa se mantienen hasta que cambian (o los actualiza CAT).
   - **Teclas rápidas configurables de prefijos** (ej. `EA`, `EB`, `EC`, `F`, `G`, `DL`, `K`) y autocompletado predictivo desde el propio historial SQLite + **Super Check Partial (`master.scp`)** offline.
   - **Modo "Una Mano / Campo" (estilo goatHAM):** Controles primarios en el tercio inferior, alto contraste solar y botones ≥48–56 dp.

2. **Profundidad y rigor tipo Swisslog / Log4OM v2 / DXKeeper / Wavelog:**
   - **Historial instantáneo ("Previous QSOs"):** Al escribir/seleccionar un indicativo, muestra al momento contactos previos, entidad DXCC, distancia, azimut (short/long path), badges `LoTW ✓` / `eQSL ✓` y código de color unificado (`Nuevo DXCC`, `Nueva Banda/Modo`, `Trabajado sin confirmar`, `Confirmado`).
   - **Pestañas secundarias no intrusivas** (estilo KLog) para editar campos avanzados (QSL, Satélite, Propagación, Comentarios, Notas privadas, Campos custom).
   - **Matrices visuales de diplomas** (`Trabajado / Confirmado / Falta` por Banda × Modo), **Rate Meter** (QSOs/h últimos 10 y 60 min), mapa interactivo de cuadrículas/contactos y modo **SWL Log** opcional.

---

## 2. Modelo de Datos SQLite (Room + WAL)

Base de datos local con modo `WAL` (Write-Ahead Logging) e índices compuestos `(call, band, mode, qso_date)` + FTS5 para búsqueda instantánea incluso con >100.000 QSOs:

* **`station_profiles`:** `id`, `name`, `station_callsign`, `operator_callsign`, `my_gridsquare` (6/8 chars), `my_dxcc`, `my_cq_zone`, `my_itu_zone`, `my_dme`, `my_vge`, `my_pota_ref`, `my_sota_ref`, `my_wwff_ref`, `my_llota_ref`, `my_rig`, `my_antenna`, `tx_pwr`, `lotw_cert_alias`, `qrz_api_key_ref`, `wavelog_profile_id`.
* **`operations` (Sesiones / Activaciones / Concursos):** `id`, `title`, `type` (`GENERAL`, `POTA`, `SOTA`, `WWFF`, `LLOTA`, `WWBOTA`, `DME`, `VGE`, `CONTEST`, `FIELD_DAY`), `contest_id`, `station_profile_id`, `started_at_utc`, `ended_at_utc`, `notes`.
* **`qsos` (1:1 con ADIF 3.1.4+):** `uuid` (PK), `operation_id`, `station_profile_id`, `call`, `qso_date` (`YYYYMMDD`), `time_on` (`HHMMSS`), `time_off`, `freq_hz`, `band`, `mode`, `submode`, `rst_sent`, `rst_rcvd`, `tx_pwr`, `gridsquare`, `my_gridsquare`, `dxcc`, `country`, `cqz`, `ituz`, `continent`, `state`, `cnty`, `iota`, `pota_ref`, `my_pota_ref`, `sota_ref`, `my_sota_ref`, `wwff_ref`, `my_wwff_ref`, `sig`, `sig_info`, `my_sig`, `my_sig_info`, `srx`, `stx`, `srx_string`, `stx_string`, `sat_name`, `prop_mode`, `name`, `qth`, `comment`, `notes`, `is_swl`, `extra_adif_json`, `created_at`, `updated_at`.
* **`qso_awards` (Relación N:M estilo Swisslog/Log4OM):** `id`, `qso_uuid`, `award_code` (`DXCC`, `DME`, `DVGE`, `DCE`, `DMVE`, `DEFE`, `FEA`, `DEE`, `DIE`, `DIEI`, `EANET`, `EUROBUREAUQSL`, `POTA`, `LLOTA`, `SOTA`, `WWFF`, `WWBOTA`, `WCA`, `GMA`, `IOTA`, `ILLW`, `ARLHS`, `WLOTA`, `MOTA`, `HOTA`, `HEMA`, `WAS`, `WAZ`, `VUCC`), `reference`, `direction` (`WORKED`, `ACTIVATED`), `status` (`W`, `C`, `V`).
* **`qso_sync_status` (Máquina de estados ADIF estricta por canal):** `qso_uuid`, `service` (`LOTW`, `EQSL`, `QRZ`, `CLUBLOG`, `WAVELOG`, `HRDLOG`, `HAMQTH`), `upload_status` (`N/R/Q/Y/I`), `upload_ts`, `download_status` (`N/Y/V`), `download_ts`, `remote_id`, `last_error`.
* **`sync_queue` (Outbox offline-first):** `id`, `qso_uuid`, `service`, `action` (`INSERT`, `UPDATE`, `DELETE`), `attempts`, `next_retry_ts`, `last_error`.

---

## 3. Formatos de Importación y Exportación Obligatorios

* **ADIF 3.1.4+ (`.adi` y `.adx`):**
  - Parser tolerante (*quirks mode* basado en `MarSik/adif`, Apache-2.0) + validador/reparador estilo `adif-multitool` (Apache-2.0) preservando campos desconocidos en `extra_adif_json`.
  - **Reglas estrictas de compatibilidad:** Usar siempre **`MODE` oficial ADIF** (`FT8`, `MFSK`+`SUBMODE=FT4`, nunca `DIG` genérico que POTA rechaza) y **saltos de línea `CRLF`** para compatibilidad con loggers Windows clásicos.
  - **Editor Masivo ADIF** integrado (estilo *ADIF Master*) para corregir/rellenar campos en lote (`MY_SIG_INFO`, `MY_GRIDSQUARE`, `OPERATOR`) sobre N QSOs seleccionados.
  - Escritura dual de referencias portables (`POTA_REF`/`SOTA_REF`/`WWFF_REF` **+** `SIG`/`SIG_INFO` y `MY_SIG`/`MY_SIG_INFO`).
  - Exportación completa, por operación, por filtro, **incremental** ("solo no enviados a LoTW / GDURE"), exportación directa para **QDURE (`qsl.ure.es`)** y gestión de canal QSL físico para **URE Bureau** y **EuroBureauQSL (`eurobureauqsl.org` / FEDI-EA `EA3RKF`)**.
  - **Backup automático rotativo ADIF** al cerrar operación o diario (estilo Log4OM v2) hacia carpeta elegida por el usuario (SAF / Drive / Syncthing).
* **Cabrillo 3.0 (`.cbr` / `.log`):** Con cabeceras exactas para concursos internacionales (CQ WW, WPX, ARRL, IARU) y el robot de **`concursos.ure.es/logs/`** (S.M. El Rey CW/SSB con `EF0F=SMR`, CNCW, **EA RTTY `EARTTY`**, **EA PSK63 `EAPSK63`**, **CME** con DME 5 dígitos, EA QRP CW, Comarques Catalanes, Trofeo Naranja, EA7RCS).
* **EDI / REG1TEST (`.edi`):** Obligatorio para concursos **V-UHF URE e IARU Región 1** (generando automáticamente **1 fichero independiente por cada banda**, tal como exige el robot de URE), con cálculo exacto de kilómetros entre locators Maidenhead de 6/8 caracteres.
* **KML / GeoJSON (estilo `ADIF2KML`):** Exportación en 1 toque para visualizar arcos geodésicos y activaciones en Google Earth / OsmAnd.
* **SOTA CSV v2 (`.csv`):** Listo para subida directa a `sotadata.org.uk` (generando automáticamente registros duales S2S + Chaser cuando corresponda).
* **Nomenclatura y etiquetas ADIF automáticas para programas `*OTA`:**
  - **POTA (`pota.app`):** Fichero `INDICATIVO@PARQUE-YYYYMMDD.adi`, campos `POTA_REF`/`MY_POTA_REF` + `SIG=POTA`/`MY_SIG=POTA`, soporte **P2P** (*Park-to-Park*) y **N-fers** (2-fer/3-fer), contador visual hacia los 10 QSOs mínimos de activación.
  - **LLOTA (`llota.app` — *Lakes and Lagoons On The Air*):** Campos ADIF `<MY_SIG:5>LLOTA` + `<MY_SIG_INFO:...>` (activador dentro de 200 m de la orilla o `/MM`, mín. 10 QSOs) y `<SIG:5>LLOTA` + `<SIG_INFO:...>` para **L2L** (*Lake-to-Lake*) y cazadores.
  - **SOTA:** **SOTA CSV v2** o ADIF (`SOTA_REF`/`MY_SOTA_REF`), generación dual S2S + Chaser (mín. 4 QSOs).
  - **WWFF:** Fichero `INDICATIVO@EAFF-XXXX YYYYMMDD.adi`, `WWFF_REF`/`MY_WWFF_REF` + `SIG=WWFF`/`MY_SIG=WWFF` (mín. 44 QSOs).
  - **WWBOTA / EABOTA (`wwbota.net` / `eabota.es`):** `<MY_SIG:6>WWBOTA`, `<MY_SIG_INFO>B/EA-xxxx` (radio ≤500 m, mín. 25 QSOs, **recordatorio de subida <24 h**, soporte B2B).
  - **Extensible por JSON (`*OTA`):** WCA (`EA-xxxxx`, ≤1 km, saludo `"11"`), GMA, IOTA (`CC-NNN` validado), ILLW/ARLHS (`SPA-xxx`), WLOTA, MOTA, HOTA, HEMA + creador de plantillas personalizadas en 10 segundos.
* **JSON / CSV genérico** para análisis externos o migración.

---

## 4. Soporte de Primera Clase para España (EA / URE) y Concursos Declarativos

* **Catálogos offline descargables/actualizables in-app:**
  - **`cty.dat` / ClubLog `cty.xml`** (entidades DXCC y excepciones de prefijos) + parser de indicativos compuestos portado de `ham2k/lib-callsigns` (MIT).
  - **8.131 Municipios de España (DME)** con código INE, provincia y coordenadas aproximadas → **sugerencia automática de DME según GPS del móvil** en salidas `/P`.
  - **Diplomas españoles con reglas exactas de distancia/plazo verificadas:** **DVGE/VGE** (`VGMA-001`, Radio Club Henares, ≤200 m, plazo 10 días), **DCE** (`CM-001`, ACRACB, ≤250 m), **DMVE** (`MVA-001`, ACRACB, ≤250 m), **DEFE** (**Estaciones de Ferrocarril**, ACRACB), **FEA** (**Faros de España**, EA5OL), **DEE** (Ermitas), **TPEA**, **Diploma España** y **DIE/DIEI** (Islas marítimas e interiores).
  - **Parques POTA (`pota.app/all_parks_ext.csv`)**, **Lagos/Lagunas LLOTA (`llota.app`)**, **Cumbres SOTA (`summitslist.csv`)**, **Usuarios activos LoTW (`lotw-user-activity.csv`)**, **`config.xml` de ARRL (LoTW)** y **Super Check Partial (`master.scp`)**.
* **Parser automático de comentarios/spots:** Detecta expresiones tipo `DME-28079`, `VGMA-001`, `CM-001`, `ES-0123`, `LLES-0001`, `B/EA-0001`, `EA2/NV-001`, `EAFF-0123`, `EU-005` y las cruza contra `qso_awards`.
* **Motor de Concursos Declarativos (JSON / UDC) + Live Scoreboard:** Reglas de concurso definidas en JSON (incluyendo todos los concursos **URE**, **FEDI-EA / EURAO** [EANET Sprint Contest, Concurso Nacional de Fonía EA7RCS] y autonómicos detallados en `docs/research/07-espana-ea-ure-concursos-y-diplomas.md`), flujo **ESM** (*Enter Sends Message*) y **publicador opcional a `contestonlinescore.com`** (POST XML cada 5 min).
* **Flujo GDURE, QDURE y FEDI-EA/EURAO:** Generación en 1 toque del paquete ADIF limpio (≤10 MB) por actividad `/P` o log personal para `diplomas.ure.es`, exportador ADIF para **`qsl.ure.es` (QDURE)**, y soporte nativo de **EuroBureauQSL**, **Diploma EANET** y eventos **EUDOTA** (`fediea.org`).

---

## 5. Conectores Online de Sincronización QSO/QSL (`:core-sync`)

Todos los conectores funcionan mediante **`sync_queue` offline-first** (encolan sin cobertura y sincronizan con backoff exponencial al recuperar red):

| Servicio | Subida | Descarga Confirmaciones / Lookup | Detalles Técnicos Críticos |
| :--- | :--- | :--- | :--- |
| **LoTW (ARRL)** | (1) **Firma `.tq8` nativa Kotlin** (abrir `.p12` legado con `BouncyCastle` MIT → migrar clave RSA a **Android KeyStore**, patrón `TaffyQSL` GPLv3 + `config.xml` ARRL actualizable) · (2) Puente Wavelog · (3) Export incremental ADIF | `https://lotw.arrl.org/lotwuser/lotwreport.adi` (`qso_qslsince`) | Proteger clave privada en hardware KeyStore; mapear submodos nuevos (ej. `FT2→DATA`) según `config.xml` vigente; enriquecer sin sobrescribir datos locales |
| **QRZ.com** | `POST https://logbook.qrz.com/api` (`ACTION=INSERT`, `KEY`) | `ACTION=FETCH` (`AFTERLOGID`) + XML Callbook `xmldata.qrz.com` | **Obligatorio `User-Agent` propio** y ejecutar **`htmlUnescape()`** antes de parsear el ADIF devuelto por `FETCH` |
| **eQSL.cc** | `POST .../importADIF.cfm` (`EQSL_USER`, `EQSL_PSWD`, `QTH_NICKNAME`) | `DownloadInBox.cfm` (`RcvdSince`, flag `APP_EQSL_AG`) | Rate-limit estricto; no sobrescribir `RST_RCVD` si llega vacío; advertir sobre contraseñas >25 chars |
| **Club Log** | En vivo: `realtime.php` · Lotes iniciales: `putlogs.php` | `getadif.php` + descarga `cty.xml` | **PROHIBIDO** llamar a `putlogs.php` en bucle 1 a 1 (baneo de IP) |
| **Wavelog / Cloudlog** | `POST /index.php/api/qso` (JSON + API Key + `station_profile_id`) | Consulta `/api/logbook_check_callsign` + envío CAT `/api/radio` | API REST más limpia del ecosistema; también actúa como pasarela LoTW opcional |
| **DCL (DARC)** | Exportación/sync ADIF (`DCL_QSL_SENT`, `DARC_DOK`) | `DCL_QSL_RCVD` (WAE, DLD, EU-DX) | Soporte completo ADIF 3.1.4+ para diplomas europeos |
| **qslinfo.de (`QSL_VIA`)** | Solo lectura | `GET https://www.qslinfo.de/api/v1/call/{callsign}` | Fuente primaria gratuita JSON de QSL Managers (ver `docs/QSL-MANAGER-AND-DESIGNER-SPEC.md`) |
| **HRDLog.net** | `POST http://robot.hrdlog.net/NewEntry.aspx` (`Callsign`, `Code`, `ADIFData`) | Estado `OnAir.aspx` | Usar *Upload Code* (distinto de contraseña web) |
| **HamQTH** | API v2 REST Bearer (`POST /api/v2/log/qso` y `/uploads`) | Lookup XML gratuito `xml.php` (alternativa gratis a QRZ) | Gran alternativa gratuita para callbook lookup |
| **PSKReporter** | Reporte automático de decodificaciones RX | **Suscripción MQTT filtrada por indicativo propio** | Evita el límite HTTP de 1 req/5 min; consumo mínimo de datos en portable |
| **UDP Local Relay** | Broadcast UDP estilo WSJT-X (2237) y N1MM (12060) | Escucha opcional | Interoperabilidad con PCs/dashboards del shack |

---

## 6. Módulo Portable, Spots, Mapas y Propagación (`:feature-portable` & `:feature-propagation`)

- [ ] **Feed Unificado de Spots + Spotting Híbrido 3 Capas:** Agrega **POTA (`pota.app` / `api.pota.app`)**, **LLOTA (`https://llota.app/api/public/spots`, polling ~60 s)**, **SOTA (`api2.sota.org.uk`, caché 90 s/300 s)**, **WWFF (`spots.wwff.co`, polling ≥30 s)**, **WWBOTA**, **DX Cluster Telnet (`dxfun.com:8000`, `EA4URE-5`, configurador visual de filtros tipo VE7CC)** y **HamAlert** con vistas Tarjetas/Tabla/Mapa y **Bandmap táctil vertical** (estilo BandMaster). Auto-spotting en **3 capas**: 1º API Internet → 2º Pasarela SMS en 1 toque → 3º Self-Spot HF vía FT8 (SOTAmat).
- [ ] **Enriquecimiento en vivo + Click-to-Tune CAT:** Cruza cada spot contra SQLite local mostrando badges `ATNO / NEW PARK / NEW LAKE (LLOTA) / NEW BUNKER / NEW DME / NEW BAND / P2P / L2L / S2S / B2B`; pulsar un spot sintoniza la radio vía CAT y precarga el indicativo y referencia en el logger.
- [ ] **Mapas Vectoriales Offline (MapLibre) + GPX:** Cuadrículas Maidenhead pintadas por estado (Escuchada / Trabajada / Confirmada), arcos de QSOs, **importación de rutas GPX**, **polígonos de límites de parques (`pota.app`/ScoutCAT)**, **radios de activación GPS** (200 m LLOTA/DVGE, 250 m DCE/DMVE, 500 m WWBOTA, 1 km WCA) y **radar de Zona de Activación SOTA** (GPS + barómetro para desnivel de 25 m).
- [ ] **Cabecera permanente de Grid GPS:** Calcula Maidenhead de 6/8 caracteres y avisa automáticamente si el operador cruza de cuadrícula (actualizando `MY_GRIDSQUARE` en el log y en FT8).
- [ ] **Pestaña "¿Quién me escucha?" + Dashboard Tablet:** Mapa en vivo de SNR vía **PSKReporter MQTT**, **Matriz de Calor de Bandas (160m–6m × Continentes)**, Greyline, índices solares SFI/K/A y Toolkit rápido (rumbo/distancia, longitud de onda, alfabeto fonético, reloj UTC grande).

---

## 7. Buscador Unificado de Referencias `*OTA` + EA y Navegación GPS Externa (`Maps / OsmAnd / OruxMaps`)

Una de las funciones más prácticas para planificar salidas portables, viajes o activaciones de fin de semana: un **buscador 100% offline** que reúne todas las actividades en un único lugar y permite navegar directamente hasta el punto exacto.

### 7.1 Catálogo Espacial Offline (`award_references` en Room + FTS5)
* **Tabla unificada indexada por `(program, code)`, FTS5 (`name, region, province`) y caja espacial `(lat, lon)`:**
  - `id`, `program` (`POTA`, `LLOTA`, `SOTA`, `WWFF`, `WWBOTA`, `WCA`, `DCE`, `DVGE`, `DME`, `DMVE`, `DEFE`, `FEA`, `DEE`, `DIE`, `GMA`, `IOTA`, `ARLHS`), `code`, `name`, `country_dxcc`, `region_province`, `lat`, `lon`, `altitude_m`, `gridsquare`, `points`, `activation_radius_m`, `boundary_geojson_ref`, `last_activated_utc`, `activations_count`, `updated_at`.
* **Actualización selectiva por país/región:** Para no ocupar espacio innecesario, el usuario puede descargar catálogos globales o solo sus países favoritos (p. ej. **Pack España EA completo** + Francia + Portugal).

### 7.2 Búsqueda Inteligente y Detector de "Combos Multi-Referencia"
- [ ] **Búsqueda multipropósito instantánea (<50 ms offline):** Por código (`ES-0123`, `LLES-`, `VGNA-`, `B/EA-`, `28079`), por nombre/municipio/provincia, por cuadrícula Maidenhead o por botón **"Cerca de mí"** (radio seleccionable: `5 / 15 / 30 / 50 / 100 km` desde GPS o desde cualquier punto tocado en el mapa para planificar un viaje).
- [ ] **Filtros rápidos por chips:**
  - Programa (`POTA`, `LLOTA`, `SOTA`, `DVGE`, `DCE`, `WWBOTA`, `WWFF`, `DME`, `DEFE`, `FEA`, `DEE`...).
  - Estado personal: **`No activada por mí`**, **`Nunca activada (ATNO activador)`**, **`No trabajada aún`**.
  - Rango de altitud / puntos SOTA / distancia máxima.
- [ ] **Detector Automático de Combos (*2-fer / 3-fer / N-fer*):** Al abrir la ficha de cualquier referencia, busca automáticamente otras referencias dentro de su radio legal (p. ej. *POTA `ES-0123` + LLOTA `LLES-0045` + WWFF `EAFF-0098` + DME `31201` + DVGE a 180 m*) para maximizar cada salida portable.
- [ ] **Vista Dual Lista + Mapa Vectorial con *Clustering*:** Pines diferenciados por icono/color de programa (árbol=POTA/WWFF, ola=LLOTA, montaña=SOTA, triángulo=DVGE, castillo=DCE/WCA, búnker=WWBOTA, tren=DEFE, faro=FEA, municipio=DME) soportando >400.000 puntos sin lag.

### 7.3 Acciones Directas desde la Ficha de Referencia (Navegación y Arranque)
- [ ] **"Navegar hacia aquí" (Intent estándar Android — compatible con TODAS las apps de mapas):**
  - Lanza `Intent(ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon($code - $name)"))` para abrir **Google Maps**, **OsmAnd**, **OruxMaps** (muy usada en España en montaña/SOTA), **Organic Maps**, **Waze**, **Wikiloc** o **HERE WeGo** según la preferencia del usuario.
  - Acceso rápido opcional a navegación directa coche/a pie (`google.navigation:q=$lat,$lon&mode=d|w`) y botón **"Elegir app de navegación favorita"** en ajustes.
- [ ] **Exportar / Compartir punto GPX o coordenadas:** Exportar `.gpx` (para relojes Garmin / GPS dedicados / OruxMaps) o copiar coordenadas en 1 toque (Decimal, GMS/DMS y Maidenhead 8 caracteres).
- [ ] **"Planificar / Iniciar Activación aquí" (1 toque):** Crea una nueva `Operation` en `:core-logbook` precargando automáticamente la referencia elegida **y todas las referencias del combo detectado** (más la checklist pre-operación correspondiente).
- [ ] **Ver ficha oficial online (cuando haya cobertura):** Enlace directo a la página oficial de la referencia (`pota.app`, `llota.app`, `sotl.as`, `acracb.org`, `radioclubhenares.org`, `wwbota.net`) para consultar reseñas de acceso/aparcamiento de otros activadores.

### 7.4 Pensamiento Lateral: Mapa Explorador Portable "Inteligente" (Expansión v0.3+)
Ideas de alto valor diferencial sobre el mismo mapa interactivo filtrable de iconos:
- [ ] **Anillos y polígonos de validación GPS en vivo:** Al tocar cualquier icono, dibuja en el mapa su **zona legal exacta** (polígono POTA/WWFF, círculo 200 m LLOTA/DVGE, 250 m DCE/DMVE, 500 m WWBOTA, 1 km WCA, cota -25 m SOTA) junto a tu punto GPS para colocarte exactamente en el **punto dulce de solapamiento** de un *2-fer / 3-fer / 4-fer*.
- [ ] **Cuaderno de Campo Privado por Sitio (100% offline):** Al pinchar un icono puedes guardar tus propias notas y fotos de esa ubicación (*"buen aparcamiento, árbol alto para EFHW, S0 de ruido en 40m, poca cobertura 4G"*) + historial automático de tus activaciones anteriores en ese punto.
- [ ] **Brújula DX de Orientación de Antena sobre el Mapa:** Superpone las líneas de azimut hacia los grandes bloques DX (EU, NA, SA, JA, OC) desde el punto elegido para saber al instante **hacia dónde orientar tu dipolo/EFHW/Yagi** respecto al terreno/ladera.
- [ ] **Capa de "Spots en Vivo" y "Repetidores VHF/UHF" en el mismo mapa:**
  - Iconos pulsantes para referencias **en el aire ahora mismo** (pinchar → *Click-to-Tune CAT* para cazar o hacer P2P/S2S/L2L).
  - Chip opcional de **Repetidores cercanos (FM analógico, DMR [Color Code / Talkgroups], D-STAR y C4FM/YSF)** con programación **Click-to-Tune CAT** en 1 toque (frecuencia, shift, CTCSS, modo D-STAR/FM — ideal para el **IC-7100**), gestión segura de memorias CAT y **exportación en 1 toque a CSV compatible con CHIRP / OpenGD77 / Anytone / QDMR** para la zona o ruta del viaje.
- [ ] **"Activaciones en Ruta" (Viajes / Autocaravana):** Dada una ruta o corredor (ej. 5–10 km a los lados del trayecto), lista las referencias que te pillan de paso; más modo opcional **"Radar Copiloto"** (aviso suave al entrar en un DME nuevo o pasar cerca de una referencia no activada).
- [ ] **"¿Dónde activo hoy?" (Selector de destino de fin de semana):** Filtra por radio máximo, *"no activado nunca por mí"* y *"preferir combos ≥2 referencias"*, proponiendo 3 planes listos con hora de **amanecer/ocaso (greyline local)**, previsión meteo (si hay red), acceso en **Street View / Wikipedia** y botón **Navegar**.
- [ ] **Recordatorios de normativa del programa en la ficha:** Aviso discreto según tipo de icono (ej. SOTA: acceso no motorizado; WWBOTA: aviso previo + subir <24 h; DVGE: plazo 10 días).
