# OmniShack — Suite Digital Multimodo de Radioafición para Android (GPLv3)

> **Nombre oficial:** **`OmniShack`** (`org.ea2oy.omnishack`)  
> **Estado actual:** Fase 0 — Investigación exhaustiva completada (**160+ apps, herramientas, programas `*OTA`, concursos EA [URE + FEDI-EA/EURAO], APIs y librerías auditadas** en 2 rondas + revisión crítica de arquitectura por Gemini Carbon) y especificaciones blindadas antes de iniciar el desarrollo.  
> **Licencia:** GNU General Public License v3.0 o posterior (**`GPL-3.0-or-later`**).  
> **Autor / Estación impulsora:** **EA2OY** *(en sinergia con los proyectos `EA2OY/mchf-firmware-ea2oy` [Fénix] y `EA2OY/LINCE-7300`)*.

---

## Visión del Producto

Construir una **aplicación Android nativa, moderna y modular** —equivalente en ambición y rigor a unir **Ham Radio Deluxe (DM-780 + Rig Control)**, **WSJT-X Improved / JTDX / MSHV**, **fldigi**, **WinURECon / Swisslog / DXKeeper** y **Ham2K PoLo**— diseñada desde el primer día para:

1. **Smartphone y Tablet en cualquier orientación** (vertical y horizontal), con layouts adaptativos reales (modo ergonómico "Una Mano / Campo" en móvil y consola panorámica multipanel en tablet).
2. **Todos los modos digitales relevantes con calidad real** (sin "modos de juguete"):
   - **Señal débil síncrona:** FT8, FT4, FT2 (3,8 s), WSPR *(+ futuro MSK144, Q65, FST4)*.
   - **Chat de señal débil:** JS8 (Slow/Normal/Fast/Turbo, Heartbeats, Buzón, Relays, `@APRSIS`).
   - **Modos HF de flujo continuo:** PSK31/63/125, RTTY, CW (decoder + keyer), Olivia, Contestia, MFSK, THOR, DominoEX, MT63, Feld-Hell y **NAVTEX / SITOR-B**, con **RSID automático**.
   - **Imagen:** SSTV RX/TX completo (Robot, Martin, Scottie, PD120/180 ISS) + Digital SSTV (HAMDRM).
   - **Voz:** **Voice Keyer (DVK)** híbrido profesional (CI-V nativo + Audio DSP) y módulo futuro de **Voz Digital HF (FreeDV + RADE)**.
   - **Paquete / EmComm / Satélites:** APRS / Packet (AX.25, FX.25, IL2P), Winlink nativo (ARDOP + Packet) y seguimiento satelital SGP4 con Doppler CAT.
3. **Conectividad Hardware Universal:**
   - Emisoras USB integradas (**Icom IC-7300**, **Icom IC-7100**, **mcHF/UHSDR**, y >250 modelos vía Hamlib + perfiles declarativos).
   - **Hubs USB-C** (CAT USB-Serial + tarjeta de sonido USB genérica independientes + periféricos auxiliares como Keyer CW o GPS NMEA).
   - **Audio interno del teléfono/tablet:** jack 3,5 mm / adaptador USB-C a jack + splitter TRRS, y micrófono/altavoz internos (acoplamiento acústico).
   - **Bluetooth / BLE UART y red (`rigctld` / `flrig` / Icom LAN).**
4. **Libro de Guardia de Doble Velocidad:**
   - Tan rápido y directo como **WinURECon / FLE / PoLo** en concursos y portable.
   - Tan completo y auditable como **Swisslog / Log4OM / DXKeeper / Wavelog** (ADIF 3.1.4+, Cabrillo 3.0, EDI REG1TEST, SOTA CSV v2, diplomas EA **URE + FEDI-EA/EURAO** [DME, DVGE, DCE, DMVE, DEFE, FEA, DEE, DIE, EANET, EuroBureauQSL], POTA/LLOTA/SOTA/WWFF/WWBOTA, sincronización offline-first con QRZ, eQSL, ClubLog, Wavelog/Cloudlog, HRDLog, HamQTH y LoTW).

---

## Mapa de Documentación del Repositorio

Toda la investigación, decisiones técnicas, especificaciones y criterios de aceptación están registrados aquí para mantener una **fuente única de verdad** (Spec-Driven Development):

### Documentos Maestros de Ingeniería (`docs/`)
* **[docs/DECISIONS-ADR.md](docs/DECISIONS-ADR.md)** — Registro de Decisiones Arquitectónicas (**ADR-001 a ADR-011**): licencia GPLv3, stack Kotlin+Compose+C++20/NDK, audio Oboe aislado/dual-stream, CAT nativo+Hamlib `serial.c`, reloj <50 ms + FT2 2-fases, `.so` aisladas con páginas 16 KB, LoTW BouncyCastle+KeyStore, ayuda offline y seguridad física ante RFI.
* **[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)** — Arquitectura modular Gradle (incl. `:feature-help-offline`, `:mode-freedata`), contratos headless `ModemSessionDriver` vs. `ModeScreenRenderer`, `AudioPipelineSpec`, `QsoDraftBus`, cero recomposiciones 60 Hz y pausa FFT con pantalla apagada.
* **[docs/HARDWARE-AND-AUDIO-SPEC.md](docs/HARDWARE-AND-AUDIO-SPEC.md)** — Especificación técnica de audio Android (Oboe, Jack/Mic/USB/Hubs), matriz hardware detallada de **IC-7300, IC-7100 y mcHF**, Voice Keyer (DVK) híbrido y reloj virtual de precisión (<50 ms para FT2).
* **[docs/MODES-SPEC-AND-DOD.md](docs/MODES-SPEC-AND-DOD.md)** — Especificación funcional completa y **Checklist obligatorio de Definition of Done (DoD)** para cada bloque de modos digitales.
* **[docs/LOGBOOK-AND-PORTABLE-SPEC.md](docs/LOGBOOK-AND-PORTABLE-SPEC.md)** — Esquema SQLite (Room WAL), ADIF 3.1.4+ (`CRLF`), modos de entrada (WinURECon / PoLo / Avanzado), diplomas EA/URE + FEDI-EA/EURAO, programas `*OTA` (POTA, LLOTA, SOTA, WWFF, WWBOTA/EABOTA, WCA, GMA, IOTA, ILLW), conectores API QSO/QSL, spotting 3 capas y **Buscador Unificado Offline de Referencias con detector de combos y navegación GPS externa (`Google Maps / OsmAnd / OruxMaps / Waze / GPX`)**.
* **[docs/QSL-MANAGER-AND-DESIGNER-SPEC.md](docs/QSL-MANAGER-AND-DESIGNER-SPEC.md)** — Módulo `:feature-qsl`: diseñador WYSIWYG en milímetros (`140×90 mm` 300 DPI, PDF vectorial + QR vectorial, A4 2×2 dúplex), etiquetas europeas A4 (Apli/Herma/Avery + `gLabels` XML) e impresoras térmicas abiertas (Brother QL/ESC-POS/Niimbot), asistente de Bureau IARU/URE/QDURE/EuroBureauQSL, Modo QSL Manager + importador Club Log OQRS, Ledger Direct/OQRS, cascada `QSL_VIA` (`qslinfo.de`), galería eQSL.cc y tarjetas SWL.
* **[docs/UX-MICROFEATURES-AND-HELP-SPEC.md](docs/UX-MICROFEATURES-AND-HELP-SPEC.md)** — Onboarding <60 s (con Modo Simulador y SWL), **Sistema de Ayuda 100% Offline** (4 Semáforos, Doctor de Estación, Fichas de menús por emisora, Atlas con audio sintético, Glosario, Checklists pre-operación), Modo Básico vs. Experto, Botón físico Volumen `PTT OFF` anti-RFI y Tarjeta resumen compartible.
* **[docs/ROADMAP-AND-QUALITY-GATES.md](docs/ROADMAP-AND-QUALITY-GATES.md)** — Plan de entregas por *Vertical Slices* (`v0.1-alpha` → `v0.1.0` → `v0.2` → `v1.0`), estrategia de tests automatizados (banco de WAVs reales + simuladores CAT + páginas 16 KB) y **protocolo estricto para agentes de IA**.
* **[docs/CARBON-ARCHITECTURAL-REVIEW.md](docs/CARBON-ARCHITECTURAL-REVIEW.md)** — Auditoría crítica de segunda opinión (Gemini Carbon High) sobre riesgos NDK/Oboe/USB/Hamlib/FT2/LoTW y candidatos de nombre auditados sin colisiones (`OndaDX`, `RigDeck`, `IonDeck`, `BandCraft`, `OndaRig`).

### Investigación Previa (`docs/research/` — 160+ Apps, Herramientas, Concursos EA y Librerías)
* **[00-INDICE-Y-SINTESIS-MAESTRA.md](docs/research/00-INDICE-Y-SINTESIS-MAESTRA.md)** — Síntesis ejecutiva, mapa legal GPLv3 y top 15 ideas transversales.
* **[01-apps-moviles-modos-digitales.md](docs/research/01-apps-moviles-modos-digitales.md)** — 30 apps móviles Android/iOS (clásicas y 2023–2026).
* **[02-suites-escritorio-modos-digitales.md](docs/research/02-suites-escritorio-modos-digitales.md)** — 31 suites digitales de escritorio.
* **[03-logbooks-concursos-y-apis-qsl.md](docs/research/03-logbooks-concursos-y-apis-qsl.md)** — 26 logbooks/concursos + especificación de las 9 APIs QSO/QSL.
* **[04-portable-pota-sota-propagacion-satelites.md](docs/research/04-portable-pota-sota-propagacion-satelites.md)** — 25+ ecosistemas comunitarios modernos (POTA, LLOTA, SOTA, WWFF, alertas, mapas, satélites).
* **[05-cat-audio-hubs-voicekeyer-sincronizacion.md](docs/research/05-cat-audio-hubs-voicekeyer-sincronizacion.md)** — 21 herramientas de CAT, Audio, DVK, CW, Sync y matriz IC-7300/7100/mcHF.
* **[06-librerias-opensource-gplv3-ndk.md](docs/research/06-librerias-opensource-gplv3-ndk.md)** — 24 librerías C/C++/Kotlin y datasets offline auditados para GPLv3.
* **[07-espana-ea-ure-concursos-y-diplomas.md](docs/research/07-espana-ea-ure-concursos-y-diplomas.md)** — Ecosistema completo de España (EA / URE / autonómicos): todos los concursos (Cabrillo/EDI), diplomas (DME, DVGE, DCE, DMVE, DEFE, FEA, DEE, DIE/DIEI), `*OTA` en EA, GDURE, QDURE, DXFun y EA4URE-5.
* **[08-ronda2-apps-extra-ota-y-freedata.md](docs/research/08-ronda2-apps-extra-ota-y-freedata.md)** — Ronda 2 con 45 apps, proyectos emergentes (`FreeDATA` GPLv3, `wfview`, `SOTA Spotter`, `ADIF Master`, `BandMaster`, `DXLab`, `NanoVNA-Saver`, `Morse Runner`) y 10 programas `*OTA`.
* **[09-ecosistema-qsl-managers-y-generadores.md](docs/research/09-ecosistema-qsl-managers-y-generadores.md)** — Ronda 3 Especial QSL: 28 herramientas/servicios QSL (`BV7`, `DXKeeper`, `Log4OM`, `Swisslog`, `Wavelog`, `gLabels`, `QDURE`, `EuroBureauQSL`, `Club Log OQRS`, `eQSL`, `DCL`, `qslinfo.de`, `IK3QAR`), estándares físicos `140×90 mm`, geometría de etiquetas A4 y protocolos abiertos de impresoras térmicas.

---

## Entorno de Desarrollo Local Verificado
* **SO:** Windows
* **Herramientas detectadas:** Android Studio (`C:\Program Files\Android\Android Studio`), Android SDK (`platforms/android-34`, `android-35`, `android-37.0`), Git `2.55.0`.
* **Pendiente al iniciar Fase 1 (código):** Instalar **Android NDK (LTS r27+)** y **CMake** vía `sdkmanager`.
