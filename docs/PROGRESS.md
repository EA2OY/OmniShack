# OmniShack — Registro de Progreso en Vivo (`PROGRESS.md`)

**Objetivo activo (`/goal`):** Construir **OmniShack** (`org.ea2oy.omnishack`, `GPL-3.0-or-later`) siguiendo estrictamente `docs/`, desde los cimientos hasta `v0.1-alpha` completa con tests reales, continuando hacia `v0.1.0` y `v0.2` con commits verificados en cada hito.

---

## Estado de Hitos

| Hito / Bloque | Estado | Commit | Evidencia / Tests |
| :--- | :---: | :---: | :--- |
| **Fase 0:** Investigación (190+ refs) + 20 docs maestros | ✅ Completado | *pendiente init* | 20 documentos `.md` en `docs/` |
| **Paso 1:** Git, `LICENSE` GPLv3, `AGENTS.md`, NDK r27 + CMake | 🔄 En curso | — | Comprobando SDK/NDK/JBR |
| **Paso 2:** Esqueleto multi-módulo Gradle (`org.ea2oy.omnishack`) | ⏳ Pendiente | — | `./gradlew assembleDebug` |
| **Paso 3:** `:core-model`, `:mode-api`, `:core-clock` | ⏳ Pendiente | — | Unit tests SNTP/GNSS/LeapSeconds |
| **Paso 4:** `:core-cat` + Simuladores IC-7300 / IC-7100 / mcHF | ⏳ Pendiente | — | Unit tests CI-V, CP2105, FT-817, TOT |
| **Paso 5:** `:core-audio` + `:core-dsp` (C++20 NDK + Oboe + PFFFT + 16 KB ELF) | ⏳ Pendiente | — | CMake build + verificación ELF 16 KB |
| **Paso 6:** `:core-logbook` + `:core-awards` (Room WAL, ADIF 3.1.4+ CRLF, `cty.dat`) | ⏳ Pendiente | — | Tests round-trip ADIF + callsigns |
| **Paso 7:** `:mode-ft` (FT8/FT4 real sobre `ft8_lib` + multipasada + auto-seq) | ⏳ Pendiente | — | Tests encode/decode con WAVs reales |
| **Paso 8:** `RadioForegroundService`, UI Adaptativa (5 temas) y `:feature-help-offline` | ⏳ Pendiente | — | APK Debug compilado + UI tests |
| **Paso 9 (`v0.1.0`):** FT2 2-fases, WSPR, Wait & Pounce, Pile-up Queue, SOTAmat, BT/TCP | ⏳ Pendiente | — | — |
| **Paso 10 (`v0.2`):** Voice Keyer DVK híbrido, Logbook doble velocidad, QSL Manager/Diseñador, Sync | ⏳ Pendiente | — | — |
