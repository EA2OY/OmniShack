# Reglas Obligatorias para Agentes de IA y Colaboradores — OmniShack

**Proyecto:** OmniShack (`org.ea2oy.omnishack`)  
**Licencia:** GNU General Public License v3.0 o posterior (`GPL-3.0-or-later`)

## 1. Fuente Única de Verdad (Leer ANTES de programar)
Antes de modificar o añadir cualquier módulo, revisa:
- `docs/DECISIONS-ADR.md` (ADR-001 a ADR-011)
- `docs/ARCHITECTURE.md`
- `docs/HARDWARE-AND-AUDIO-SPEC.md`
- `docs/MODES-SPEC-AND-DOD.md`
- `docs/LOGBOOK-AND-PORTABLE-SPEC.md`
- `docs/QSL-MANAGER-AND-DESIGNER-SPEC.md`
- `docs/UX-MICROFEATURES-AND-HELP-SPEC.md`
- `docs/ROADMAP-AND-QUALITY-GATES.md`
- `docs/CARBON-ARCHITECTURAL-REVIEW.md`
- `docs/PROGRESS.md`

## 2. Reglas de Hierro (Innegociables)
1. **Licencia GPLv3 estricta:** Solo incorporar dependencias con licencia compatible (`0BSD`, `MIT`, `BSD-2/3`, `ISC`, `Apache-2.0`, `LGPL-2.1+`, `LGPL-3.0`, `GPL-2.0-or-later`, `GPL-3.0`). **PROHIBIDO** copiar código de repositorios sin archivo `LICENSE` explícito (`FT8TW`, `PocketHF`, `SOTAmat/*`), de `GPL-2.0-only` (`APRSdroid`), de `AGPL-3.0` embebido, `CC-BY-SA` en código o software propietario. Actualizar siempre `THIRD_PARTY_NOTICES.md`.
2. **Prohibidos los stubs silenciosos:** Nada de botones muertos en la UI, decodificadores falsos ni `TODO()` ocultos en rutas activas. Si una función corresponde a una fase futura, no aparece como control roto.
3. **Seguridad RF y Hardware USB:**
   - Inicializar siempre `DTR = false`, `RTS = false` al abrir cualquier puerto serie USB.
   - En dispositivos USB compuestos (mcHF `0x0483:0x5732`, IC-705, QMX), reclamar **solo** interfaces `USB_CLASS_COMM (0x02)` y `USB_CLASS_CDC_DATA (0x0A)` y jamás ejecutar resets USB con audio activo.
   - Mantener **dos streams Oboe independientes** (RX y TX) a `48000 Hz`, con `InputPreset::Unprocessed` → fallback `VoiceRecognition` (jamás `Generic`), `AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE` en TX y alertas sonoras siempre fuera del bus TX.
   - Garantizar **TOT (Time-Out Timer)** por software y **botón físico Volumen Abajo = `PTT OFF`**.
4. **Rendimiento Android y NDK:**
   - Cero JNI, `new`/`malloc` ni mutex bloqueantes dentro de callbacks Oboe RT (`SCHED_FIFO`).
   - Cero recomposiciones Compose a 60 Hz (waterfall y vúmetros leen ring-buffers en `Canvas/drawWithContent`); pausar FFT del waterfall en `ON_STOP`.
   - Una librería `.so` aislada por familia de modos con `-fvisibility=hidden -Wl,--exclude-libs,ALL -Wl,-z,max-page-size=16384` (páginas de 16 KB obligatorias para Android 15/16).
5. **Verificación obligatoria:** Cada hito debe compilar (`assembleDebug`) y pasar tests reales (`testDebugUnitTest` + tests DSP/simuladores) antes de hacer `git commit` y actualizar `docs/PROGRESS.md`.
