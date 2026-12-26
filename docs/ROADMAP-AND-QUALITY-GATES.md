# Hoja de Ruta por Vertical Slices, Plan de Pruebas y Reglas de Calidad (Quality Gates)

Este documento establece **el orden exacto de construcción**, **las pruebas automatizadas obligatorias** y **las reglas que cualquier agente de IA o desarrollador debe cumplir** para evitar funciones a medias, regresiones o detalles olvidados.

---

## 1. Estrategia de Entrega: "Vertical Slices" (Profundidad antes que Anchura)

No implementaremos 10 modos a medio hacer en paralelo. Cada versión cierra un bloque completo de extremo a extremo (C++ NDK + Audio + CAT + UI Smartphone/Tablet + Logbook + Tests) antes de abrir el siguiente:

### Fase 0 — Especificación y Cimientos *(COMPLETADA)*
* [x] Investigación de 160+ apps, herramientas, programas `*OTA`, concursos EA (URE + FEDI-EA/EURAO) y librerías (`docs/research/`).
* [x] ADRs, Arquitectura, Specs de Hardware/Audio, Modos, Logbook, UX/Ayuda Offline y revisión crítica de Gemini Carbon (`docs/`).
* [x] **Nombre oficial elegido:** **`OmniShack`** (`org.ea2oy.omnishack`, licencia `GPL-3.0-or-later`).
* [ ] Instalar **Android NDK (r27 LTS) + CMake** en el SDK local e inicializar repositorio Git + plantilla multi-módulo Gradle con `LICENSE` (`GPL-3.0-or-later`).

### Hito v0.1-alpha — "Primer QSO Real al Aire" (Corte Mínimo de Máxima Calidad)
* `:core-audio` completo (dos streams Oboe 48 kHz independientes RX/TX, `Unprocessed→VoiceRecognition`, aislamiento TX `AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE`, Split RX/TX, Jack/Mic/USB/Hubs, protección USB compuestos, selector L/R/L+R, medidor ALC/clipping, tono TUNE).
* `:core-cat` USB-Serial + VOX + TOT + Save/Restore + **4 drivers nativos** (Icom CI-V **IC-7300/IC-7100 CP2105 dual**, Yaesu 5-byte **mcHF `0483:5732`**, Yaesu ASCII, Kenwood/Elecraft ASCII) + perfiles JSON declarativos + **botón físico Volumen Abajo `PTT OFF`**.
* `:core-clock` (SNTP min-RTT en `t=0` + `GnssClock` con `DEFAULT_GPS_UTC_LEAP_SECONDS = 18` + ajuste manual DT).
* `:core-dsp` + `:core-ui` + `RadioForegroundService` (Waterfall `PFFFT` NEON con cero recomposiciones 60 Hz y pausa en `ON_STOP`, 4 temas incl. Solar/Rojo Nocturno, UI Smartphone + Tablet).
* `:feature-help-offline` núcleo (**Onboarding 4 pasos + Modo Simulador/SWL + 4 Semáforos + Doctor de Estación Pre-Flight Check + Fichas offline IC-7300/IC-7100/mcHF**).
* **`:mode-ft` núcleo:** **FT8 y FT4 completos** (con sustracción 2 pasadas + OSD-1 en perfil Profundo, Tarjetas + Lista, QSO Lock, Undo Toast, filtros chips y `Hold TX`).
* `:core-logbook` base (Room WAL, ADIF 3.1.4+ `CRLF` import/export, Station Profiles, Operations, `cty.dat`, parser de indicativos, backup ADIF rotativo).
* **Validación real obligatoria:** Primeros QSOs al aire con **IC-7300**, **IC-7100** y **mcHF** (directo, Hub USB y jack/mic).

### Hito v0.1.0 — "Familia FT Completa + Conectividad Inalámbrica"
* Sobre la base probada al aire, cerrar **FT2 (3,8 s)** con decodificación en 2 fases y *Hard Deadline* (`T_tx_start - 150 ms`) calibrado en tus 3 radios.
* **WSPR RX/TX** (con piso de ruido), **Wait & Pounce**, **Cola de Pile-up**, **Fox/Hound estándar**, **SOTAmat FT8 off-grid**, **UDP 2237** y transportes **Bluetooth/BLE + TCP `rigctld`/`flrig`**. *(SuperHound 1.512 Hz entra como sub-módulo dedicado posterior sin bloquear `v0.1.0`).*

### Hito v0.2 — Logbook Completo (WinURECon + Swisslog + EA/URE + Sync) + Voice Keyer (DVK)
* **`:feature-logbook` doble velocidad:** Entrada rápida tipo WinURECon/FLE/PoLo + Callsign Stacking + atajos de teclado físico (`F1–F8`, `Esc`, `ESM`) + Editor Masivo ADIF + vista completa con historial previo, `qso_awards` N:M, matrices de diplomas y Tarjeta resumen compartible.
* **`:core-awards`:** Catálogo offline de **8.131 DME + DVGE/DCE/DMVE/DEFE/FEA/DEE/DIE** con reglas de distancia GPS, POTA (`pota.app`), **LLOTA (`llota.app`)**, SOTA, WWFF, **WWBOTA/EABOTA (`B/EA-xxxx`)**, WCA/GMA/IOTA, lista LoTW, `config.xml` ARRL, `master.scp`, motor de concursos JSON (incl. todos los concursos URE/autonómicos), Live Scoreboard y exportadores **Cabrillo 3.0, EDI REG1TEST (1 fichero/banda), SOTA CSV v2, KML y QDURE**.
* **`:core-sync`:** Fan-Out Queue offline-first hacia **QRZ, eQSL, ClubLog, Wavelog/Cloudlog, HRDLog, HamQTH, DCL, PSKReporter MQTT** y **LoTW** (descarga `lotwreport.adi` + firma `.tq8` nativa BouncyCastle+KeyStore + puente Wavelog).
* **`:feature-qsl` (QSL Manager, Diseñador y Bureaux):** Ver `docs/QSL-MANAGER-AND-DESIGNER-SPEC.md` — Diseñador en milímetros (`140×90 mm` 300 DPI, PDF vectorial + QR vectorial, A4 2×2 dúplex, "Foto de campo → Tarjeta en 10 s"), etiquetas europeas A4 (Apli/Herma/Avery + `gLabels` XML, etiqueta inicial #N, Test PDF, confirmación 2 pasos) + impresoras térmicas abiertas (PrintManager / ESC-POS / Brother QL), clasificador Bureau IARU/URE/QDURE/EuroBureauQSL, Modo QSL Manager + importador Club Log OQRS + Ledger Direct, cascada `QSL_VIA` (`qslinfo.de`→HamQTH→QRZ), galería eQSL.cc (≥11 s rate-limit) y verificador/tarjetas **SWL**.
* **`:mode-voicekeyer` completo:** DVK híbrido (CI-V `0x28 0x00` + Oboe DSP con bancos RUN/S&P, grabación *on-the-fly*, auto-trim, 300–2700 Hz, compresor, Auto-CQ, aborto <15 ms).
* **Hamlib NDK** integrado en `:core-cat` parcheando `hamlib/src/serial.c` a callbacks JNI sobre `UsbSerialPort` (>250 emisoras).

### Hito v0.3 — Portable Pro + JS8 Completo + Ayuda Offline Completa
* **`:mode-js8` completo:** `js8core` C++ JNI (Slow/Normal/Fast/Turbo) + UX de chat moderno (burbujas, Heard, Heartbeats, Buzón Inbox, Relays, `@APRSIS`, maestro-detalle en tablet).
* **`:feature-portable` & `:feature-propagation`:** Feed unificado de spots + spotting en **3 capas** (API → SMS → SOTAmat), Bandmap vertical táctil, **Buscador Unificado Offline de Referencias (`POTA`, `LLOTA`, `SOTA`, `WWFF`, `WWBOTA`, `DVGE`, `DCE`, `DME`, `DEFE`, `FEA`, `DEE`...) con filtro "Cerca de mí", detector automático de combos (*2-fer/3-fer*) y botón "Navegar" (`geo:` → Google Maps / OsmAnd / OruxMaps / Waze / GPX)**, MapLibre offline con cuadrículas + GPX + polígonos/radios + radar SOTA (GPS+barómetro), "¿Quién me escucha?" (PSKReporter MQTT), Balizas NCDXF y Dashboard Tablet.
* **`:feature-help-offline` completo:** Atlas de Modos con audio sintético, Glosario interactivo y Checklists pre-operación híbridas.

### Hito v0.4 — Modos HF Clásicos (Suite estilo DM-780 / fldigi / MMTTY)
* **`:mode-hf-classic` completo:** Módems C++ `fldigi` (PSK31/63/125, RTTY con osciloscopio XY + REV/UOS + perfiles DSP, CW decoder + keyer CI-V/DTR/WinKeyer/Oboe/USB HID paddle, Olivia, Contestia, MFSK, THOR, DominoEX, MT63, Feld-Hell) + **RSID automático** + Signal Browser multicanal + toque sobre indicativo + macros por perfil.

### Hito v0.5 — Imagen Completa (SSTV + HAMDRM) y Suite Satelital Completa
* **v0.5a — SSTV Analógica + Núcleo Satelital LEO/ISS:** `robot36` RX + `SSTVEncoder2` TX (Robot, Martin, Scottie, **PD120/180 ISS**), detección VIS, corrección táctil de *slant*, cámara→plantilla→TX en 2 toques, memorias SSTV CAT, galería vinculada al log + **`:feature-satellites` núcleo:** motor SGP4/SDP4 Kotlin (`Look4Sat`), CelesTrak GP JSON (NORAD ≥100.000), SatNOGS DB runtime, AMSAT Status API v1, Radar Polar 2D con `GeomagneticField` y feedback háptico, Doppler CAT Half-Duplex (IC-7100/FT-817/mcHF) + **ISS SSTV PD120 con Doppler CAT automático**, Quick-Log Satélite ADIF (`PROP_MODE=SAT`, `SAT_NAME`, `BAND_RX`, `FREQ_RX`, `VUCC_GRIDS`) y grabador de audio de pase.
* **v0.5b — Digital SSTV (HAMDRM) + Satélites Avanzados (Hams.at, QO-100, Full-Duplex y Rotores):** Recepción/transmisión DRM con barra de bloques y BSR (`QSSTV`/`easypal-next`) + Doppler Full-Duplex (**IC-9700 `0x25`**, IC-9100, FT-847, **Dual-Rig Hub USB-C**), transpondedores lineales Normal/Invertido + **FT4/FT2 satélite**, perfil completo **QO-100** (offsets LNB/transverter + bandplan NB + alerta LEILA + WebSDR BATC), alertas de rovers **Hams.at** (`NEW VUCC GRID` + publicación), control de rotores Az/El (**`rotctld` 4533 + GS-232A/B + EasyComm II/III + SPID + Flip Mode 180°**), AR Sky View opcional y mapa VUCC/GridMaster.

### Hito v1.0 — Expansión Avanzada (FreeDV RADE, FreeDATA, Packet/Winlink, Satélites Digitales/SDR, NanoVNA) y Publicación
* **`:mode-freedv`:** Voz digital HF Codec 2 + **RADE V1/V2 neuronal** + **`FreeDATA` (GPLv3)** (chat/archivos ARQ libre en HF alternativo a VarAC) + FreeDV Reporter.
* **`:mode-packet-winlink`:** APRS / AX.25 / FX.25 / IL2P (`direwolf`/`QtSoundModem`, incl. **ISS/SONATE-2 APRS y IO-117 GMSK 9k6**), servidor KISS TCP, **Winlink nativo sobre ARDOP (`ardopcf`)** + formularios ICS-213 + **Rattlegram** (`0BSD`, OFDM acústico 1 s).
* **Satélite Avanzado / SDR:** Integración **TinyGS (LoRa)**, enlace con **SatDump Android (`GPL-3.0`)** para **Meteor-M2-3/M2-4 LRPT** vía SDR USB-OTG y *Beacon Lock* software en QO-100.
* **Protocolo red Icom (`wfview` GPLv3)** para operar IC-705/IC-9700/IC-7610/RPi+IC-7300 por Wi-Fi sin cables + **Toolkit NanoVNA USB-OTG** (ROE/Smith/TDR).
* Auditoría final GPLv3 (`THIRD_PARTY_NOTICES.md`), verificación ELF 16 KB, firma reproducible y publicación en GitHub Releases / F-Droid (y opcionalmente Google Play).

### Visión Futura v2.0 (Módulo Independiente — NO bloquea v0.1–v1.0)
* **`:feature-rig-programmer` (Programador de Walkies / Memorias USB-K1 & BLE):** Módulo separado y opt-in para programación directa de equipos populares (p. ej. Quansheng UV-K5, Baofeng UV-5R, Tidradio BLE, OpenGD77, evaluando motores `CHIRP` / `qdmr` `GPL-3.0`), **siempre con backup automático obligatorio de EEPROM/imagen antes de escribir**. Mientras tanto, desde `v0.3` ya se ofrece programación segura por CAT (IC-7100/7300) + exportador de listas de repetidores de tu zona/ruta a **CSV compatible con CHIRP / OpenGD77 / QDMR**.

---

## 2. Estrategia de Pruebas Automatizadas (Obligatorias)

Para garantizar calidad de producto real y cero regresiones:

1. **Banco de Pruebas DSP con Audios Reales (`test-fixtures/wav-corpus/`):**
   - Grabaciones `.wav` (12 kHz / 48 kHz) de banda real + señales sintéticas con AWGN/QSB/QRM para **FT8, FT4, FT2, WSPR, JS8, BPSK31, RTTY, Olivia, MT63, CW y SSTV (PD120/Martin/Scottie/Robot)**.
   - Tests C++ (GoogleTest) ejecutables en host (Windows/Linux) antes siquiera de desplegar al teléfono, comprobando tasa mínima de decodificación, `DT` y ausencia de *memory leaks* (ASan/UBSan).
2. **Simuladores Virtuales de Emisoras (`test-fixtures/rig-simulators/`):**
   - **Simulador IC-7300 CI-V (`0x94`):** Verifica eco CI-V, cambio de frecuencia/modo/DATA, S-meter/ALC/SWR, DVK `0x28 0x00`, CW `0x17` y desconexiones simuladas.
   - **Simulador IC-7100 Dual UART (`0x88`):** Verifica selección de Port 0 vs Port 1 y multibanda HF/VHF/UHF.
   - **Simulador mcHF FT-817:** Verifica tramas 5-byte BCD big-endian, pacing/debouncing y PTT `0x08`/`0x88`.
   - **Simuladores Satélite y Rotores:** Verifica precisión SGP4/SDP4, Doppler Half-Duplex (IC-7100 congelación TX) y Full-Duplex (IC-9700 `0x25`/`0x16 0x5A`), offsets QO-100 y protocolos de rotor (`rotctld` TCP, GS-232A/B, EasyComm II/III, SPID).
   - **Test de TOT Watchdog:** Verifica que PTT se libera automáticamente ante caída de hilo o timeout.
3. **Tests Unitarios de Logbook, Diplomas y Sincronización:**
   - Round-trip ADIF 3.1.4+ (incluyendo *quirks* de QRZ/LoTW/eQSL y `htmlUnescape()`).
   - Validación de salida **Cabrillo 3.0**, **EDI REG1TEST** (cálculo de km) y **SOTA CSV v2**.
   - Batería de indicativos compuestos (`EA2OY/P`, `EA2/K1ABC/M`, `VP8/G3XXX`, etc.) y cruce `qso_awards` (DME + POTA + DXCC simultáneos).
   - Mock HTTP server (MockWebServer) para verificar colas de reintento, rate-limiting y parseo de respuestas de QRZ, eQSL, ClubLog, Wavelog, HRDLog, HamQTH y LoTW.
4. **Tests de Interfaz Adaptativa y Calidad Binaria NDK:**
   - Capturas/pruebas Compose en 3 perfiles de pantalla: Smartphone Vertical (360×800), Smartphone Horizontal (800×360) y Tablet Horizontal (1280×800), verificando ausencia de recortes y accesibilidad táctil (≥48 dp).
   - **Verificación CI de páginas de 16 KB (`readelf -l`)** sobre todas las `.so` compiladas + test de aislamiento de símbolos (sin colisiones `kissfft`) + test de dispositivo USB compuesto (mcHF `0483:5732` sin desenganchar `snd-usb-audio`).

---

## 3. Reglas de Operación para Agentes de IA (Anti-Olvidos)

Cualquier agente de IA que trabaje en este repositorio **debe seguir estrictamente** estas reglas:

1. **Leer antes de editar:** Antes de tocar un módulo, leer `docs/DECISIONS-ADR.md`, `docs/ARCHITECTURE.md` y la especificación del módulo correspondiente (`HARDWARE-AND-AUDIO-SPEC.md`, `MODES-SPEC-AND-DOD.md` o `LOGBOOK-AND-PORTABLE-SPEC.md`).
2. **Prohibidos los stubs disfrazados:** No crear botones en la UI que no hagan nada, ni métodos vacíos con `// TODO`, ni "decodificadores simulados". Si una función pertenece a una fase futura, no aparece como opción rota en la UI.
3. **Verificación de licencias antes de añadir código externo:** Consultar [docs/research/06-librerias-opensource-gplv3-ndk.md](research/06-librerias-opensource-gplv3-ndk.md) y ADR-001. Nunca copiar código de repositorios sin archivo `LICENSE` explícito ni incompatibles con `GPL-3.0-or-later`.
4. **Actualizar checklists al cerrar cada tarea:** Al completar una funcionalidad, marcar su casilla en el documento `docs/` correspondiente y adjuntar evidencia de tests pasados (unitarios, DSP WAV o simulador CAT).
5. **Cero lógica bloqueante en Audio RT ni en Main Thread:** Toda operación de red, SQLite, DSP o USB-Serial se ejecuta en sus dispatchers/hilos dedicados; el callback Oboe C++ es estrictamente lock-free y sin asignaciones.
6. **Seguridad RF primero:** Cualquier cambio en `:core-cat` o `:mode-*` debe verificar explícitamente el comportamiento de `PTT OFF` ante cancelación, error USB o expiración del TOT.
