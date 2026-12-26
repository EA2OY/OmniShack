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
| **Paso 9 (`v0.1.0`):** FT2 2-fases Hard-Deadline, WSPR RX/TX, SOTAmat FT8, UDP 2237, BT SPP/BLE y TCP `rigctld` | 🔄 Siguiente | — | — |
| **Paso 10 (`v0.2`):** Voice Keyer DVK híbrido, Logbook doble velocidad + EA/URE + Cabrillo/EDI/SOTA/KML/QDURE, `:feature-qsl`, `:core-sync` | ⏳ Pendiente | — | — |
| **Paso 11 (`v0.5` / extra):** `:feature-satellites` (SGP4 offline, Doppler CAT, QO-100, Hams.at, rotores `rotctld`/GS-232/EasyComm) | ⏳ Planificado | — | Especificado en `docs/research/10-satelites-radioaficionados.md` |
