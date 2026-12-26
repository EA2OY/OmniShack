# OmniShack — Registro de Progreso en Vivo (`PROGRESS.md`)

**Objetivo activo (`/goal`):** Construir **OmniShack** (`org.ea2oy.omnishack`, `GPL-3.0-or-later`) siguiendo estrictamente `docs/`, desde los cimientos hasta `v0.1-alpha` completa con tests reales, continuando hacia `v0.1.0` y `v0.2` con commits verificados en cada hito.

---

## Estado de Hitos

| Hito / Bloque | Estado | Commit | Evidencia / Tests |
| :--- | :---: | :---: | :--- |
| **Fase 0:** Investigación (220+ refs incl. satélites) + 21 docs maestros | ✅ Completado | `48c0901` + `v0.1-alpha` | 21 documentos `.md` en `docs/` (incl. `10-satelites-radioaficionados.md`) |
| **Paso 1:** Git, `LICENSE` GPLv3, `AGENTS.md`, NDK `27.3.13750724` + CMake `3.31.6`, Gradle `8.11.1` | ✅ Completado | *este commit* | SDK + NDK r27 LTS + CMake + Wrapper verificados |
| **Paso 2:** Esqueleto multi-módulo Gradle (12 módulos `org.ea2oy.omnishack`) | ✅ Completado | *este commit* | `.\gradlew.bat :core:core-awards:test testDebugUnitTest assembleDebug` → `BUILD SUCCESSFUL` (`app-debug.apk`, 24.5 MB) |
| **Paso 3:** `:core-model`, `:mode-api`, `:core-clock` (SNTP min-RTT + GNSS leap=18 + DT) | ✅ Completado | *este commit* | `:core:core-clock:testDebugUnitTest` PASSED |
| **Paso 4:** `:core-cat` (CI-V IC-7300/IC-7100 CP2105, FT-817 mcHF `0483:5732`, ASCII, JSON Declarativo, USB OTG permisos, Save/Restore, TOT) | ✅ Completado | *este commit* | `:core:core-cat:testDebugUnitTest` PASSED (Simuladores IC-7300, IC-7100, mcHF, QMX JSON, TOT y guardarraíl LSB) |
| **Paso 5:** `:core-audio` + `:core-dsp` (C++20 NDK + Oboe RX/TX independientes + PFFFT NEON + 16 KB ELF) | ✅ Completado | *este commit* | `llvm-readelf -l`: todos los segmentos `LOAD` en `0x4000` (16 KB) para `arm64-v8a` y `armeabi-v7a` |
| **Paso 6:** `:core-logbook` + `:core-awards` (Room WAL, ADIF 3.1.4+ CRLF, `cty.dat`, parser indicativos, backup rotativo) | ✅ Completado | *este commit* | `:core:core-logbook:testDebugUnitTest` y `:core:core-awards:test` PASSED |
| **Paso 7:** `:mode-ft` (FT8/FT4 real sobre `ft8_lib` + multipasada + auto-seq QSO Lock/Pile-up/W&P + Simulador) | ✅ Completado | *este commit* | `:modes:mode-ft:testDebugUnitTest` PASSED + `ft_dsp_roundtrip_test` ARM64 compilado (`EXIT=0`) |
| **Paso 8:** `RadioForegroundService`, UI Adaptativa (5 temas, Vol-Down PTT OFF, Pocket Lock, Undo Toast), Onboarding 4 pasos y `:feature-help-offline` | ✅ Completado | *este commit* | `:app:assembleDebug` PASSED (`app-debug.apk` generado) |
| **Paso 9 (`v0.1.0`):** FT2 2-fases Hard-Deadline (`T_tx - 150ms`), WSPR 162-símbolos 4-FSK + Band Hopper, SOTAmat FT8, WSJT-X UDP 2237, BT SPP y TCP `rigctld` (:4532) | ✅ Completado | `f37eba6` | `Ft2WsprSotamatUdpTest` (loopback UDP 2237, WSPR sync/PCM, FT2 deadline) + `TcpRigctldLoopbackTest` (servidor TCP real) + `assembleDebug` PASSED |
| **Paso 10a (`v0.2a+b`):** Voice Keyer DVK híbrido (`:mode-voicekeyer` CI-V `0x28` + Oboe WAV 48kHz, Auto-Trim, 300–2700 Hz, `-1 dBFS`, Auto-CQ, aborto `<15 ms`) + Logbook Doble Velocidad (WinURECon/FLE + Callsign Stacking + EA/URE DME/DEFE/FEA/POTA/LLOTA/SOTA/WWBOTA + Concursos URE/FEDI-EA + Cabrillo/EDI/SOTA/QDURE/KML/Bulk ADIF) | ✅ Completado | `b52dd86` | `VoiceKeyerTest` + `LogExportersAndContestTest` + `assembleDebug` PASSED (412 tasks) |
| **Paso 10b (`v0.2c`):** `:feature-qsl` (Diseñador 140×90 mm PDF/QR vectorial ZXing, A4 2×2 con marcas de corte, Etiquetas A4 Apli/Herma/Avery/`gLabels` XML `#N` + ESC/POS, Bureau IARU/URE/QDURE, OQRS CSV, SWL) + `:core-sync` (Fan-Out Queue QRZ/eQSL ≥11,5s/ClubLog/Wavelog/HRDLog + LoTW `.tq8` BouncyCastle) | ✅ Completado | `5d698f9` | `QslSuiteTest` + `SyncEngineTest` (`MockWebServer` HTTP real) + `assembleDebug` PASSED (484 tasks) |
| **Paso 11 (`v0.2d` — Satélites):** `:feature-satellites` (Motor orbital TLE/OMM NORAD ≥100k + Doppler CAT Half/Full-Duplex IC-7100/IC-9700 + QO-100 LNB/Transverter + ADIF LoTW Sat + Rotores `rotctld`/GS-232/EasyComm/SPID + Flip 180° + Radar Polar Compose) | ✅ Completado | `6037a51` | `SatelliteSuiteTest` (QO-100 España, ISS pases, RS-44, loopback TCP `rotctld`) + `assembleDebug` PASSED (520 tasks) |
| **Paso 12 (`v0.3` — JS8 + Portable Pro + Propagación):** `:modes:mode-js8` (4 velocidades Slow/Normal/Fast/Turbo, gramática dirigida, Relay, `@APRSIS`, Buzón Inbox, 79-símbolos 8-FSK, UI adaptativa) + `:features:feature-portable` (Buscador Offline referencias + combos 2/3-fer + `geo:` Maps/OsmAnd + GPX + CHIRP CSV + Spotting 3 capas + 18 Balizas NCDXF/IARU) | ✅ Completado | *este commit* | `Js8SuiteTest` + `PortableAndPropTest` (`MockWebServer` 3-layer) + `assembleDebug` PASSED (592 tasks) |
| **Paso 13 (`v0.4` — Modos HF Clásicos):** `:modes:mode-hf-classic` (BPSK31/63/125 + Signal Browser, RTTY ITA2 + REV/UOS + XY Scope, CW Decoder/Keyer CI-V/WinKeyer/Oboe, RSID 15-tonos, Macros + IMD) | 🔄 En curso | — | — |
