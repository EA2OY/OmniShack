# Registro de Decisiones Arquitectónicas (ADR)

Este documento registra todas las decisiones estructurales acordadas para el proyecto, su contexto técnico/legal y las consecuencias que todo desarrollador o agente de IA **debe respetar obligatoriamente**.

---

## ADR-001: Licencia GNU GPLv3 (`GPL-3.0-or-later`) y Política de Auditoría de Dependencias

* **Estado:** Aprobada (2026-12-26)
* **Contexto:** Queremos incluir el mayor abanico posible de modos digitales con calidad de referencia (FT8/FT4/FT2, JS8, PSK/RTTY/Olivia/CW/fldigi, SSTV/HAMDRM, FreeDV/RADE, APRS/Packet/ARDOP), soporte masivo de radios (Hamlib) y firma LoTW nativa en Android sin reinventar algoritmos matemáticos probados durante décadas.
* **Decisión:** El proyecto se licencia bajo **`GPL-3.0-or-later`**.
* **Política estricta de reutilización de código:**
  - **✅ Permitido incorporar/enlazar:** `0BSD`, `MIT`, `BSD-2/3-Clause`, `ISC`, `Apache-2.0`, `LGPL-2.1-or-later`, `LGPL-3.0`, `GPL-2.0-or-later` (p. ej. `wb2osz/direwolf`, verificado en cabeceras), `GPL-3.0`.
  - **❌ Prohibido incorporar código (solo inspiración UX o protocolos públicos):**
    - Repositorios sin archivo `LICENSE` explícito en GitHub (`FT8TW`, `PocketHF`, `SOTAmat/*`, `arodland/prop`, `SarahRoseLives/PocketDigi`).
    - Software `GPL-2.0-only` (p. ej. `ge0rg/aprsdroid`), `AGPL-3.0` embebido (`OpenWebRX+` — sí consumible por red/WebSocket), `CC-BY-SA` en código (`Web-888` — sí por WebSocket) y licencias éticas incompatibles (`Reticulum`/`Sideband`).
    - Licencias con restricciones adicionales de marca potencialmente conflictivas con la Sección 7 de GPLv3 (p. ej. `tqsllib` / TrustedQSL License).
    - Todo software propietario / freeware cerrado / shareware (`qFT8`, `HAMQ`, `HRD/DM-780`, `MultiPSK`, `VarAC`/`VARA`, `Swisslog`, `WinURECon`, `N1MM+`, `HAMRS`, `SDR-Control`, `RadioMail`, etc.).
* **Consecuencia:** Cada dependencia nueva añadida a Gradle o `CMakeLists.txt` debe registrarse con su SPDX exacto y aviso de copyright en el archivo de atribuciones de la app (`THIRD_PARTY_NOTICES.md`).

---

## ADR-002: Aplicación Nueva Modular (Kotlin + Compose + C++20/NDK) frente a Fork Directo de FT8CN

* **Estado:** Aprobada (2026-12-26)
* **Contexto:** `N0BOY/FT8CN` (MIT) fue pionero pero su base Java + XML está acoplada a ciclos fijos de 15 s, UI pensada para vertical y gestión de audio/CAT monolítica. Meter encima JS8, modos fldigi, SSTV, Voice Keyer, Logbook tipo Swisslog/WinURECon y layout tablet sobre esa base produciría deuda técnica inmanejable.
* **Decisión:** Construir una **aplicación nueva con arquitectura modular limpia**:
  - **UI y capa de aplicación:** Kotlin + Jetpack Compose + Material 3 Adaptive (`WindowSizeClass`) + Coroutines/Flow + Room (SQLite WAL).
  - **Capa DSP, Audio y CAT pesado:** C++20 vía Android NDK (CMake) + JNI limpio y mínimo (buffers circulares / estructuras planas, sin asignaciones en callbacks RT).
  - Se reaprovecharán selectively ideas, tablas y código MIT/GPLv3 auditado (`ft8_lib`, `FT8AF`, `JS8Android`, `AndFlmsg`/`fldigi`, `robot36`, `SSTVEncoder2`, `Hamlib`, `TaffyQSL`, etc.).
* **Consecuencia:** Mayor inversión inicial en cimientos (Fase 1), pero cada modo futuro entra como un módulo enchufable (`:mode-*`) sin romper ni ensuciar el núcleo.

---

## ADR-003: Motor de Audio Universal sobre Google Oboe / AAudio (Jack, Mic, USB Genéricas y Hubs)

* **Estado:** Aprobada (2026-12-26)
* **Contexto:** El mayor origen de fallos en apps digitales de Android (incluido FT8CN) es el enrutado de audio USB-OTG, el AGC/cancelación de ruido de Android y no permitir elegir entrada y salida por separado. Además el usuario exige soporte para: (1) audio integrado de emisora, (2) Hubs USB con tarjeta USB genérica separada del CAT, (3) jack 3,5 mm / splitter TRRS y (4) micrófono/altavoz internos.
* **Decisión:** Implementar `:core-audio` en C++ sobre **`google/oboe`** (Apache-2.0):
  - Frecuencia de captura/reproducción fija a **48.000 Hz** (nativa en PCM2901 de IC-7300/7100 y obligatoria en mcHF UAC1) con resampleo antialiasing C++ interno (12 kHz / 8 kHz según módem).
  - **Dos streams Oboe 100% independientes (RX y TX)** con ring-buffers SPSC asíncronos (inmune a *clock drift* de ±50–150 ppm cuando `inputDeviceId != outputDeviceId` en Split Routing o Hubs).
  - `InputPreset::Unprocessed` verificado tras abrir (`stream->getInputPreset()`) con **fallback explícito a `VoiceRecognition`** (jamás `Generic`) + etapa de ganancia digital pre-FFT (`0` a `+24 dB`) para kernels OEM que atenúan USB.
  - **Aislamiento estricto anti-fugas en TX:** Solicitar `AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE` en TX, comprobar `getActivePlaybackConfigurations()`, desactivar efectos táctiles en TX y enviar siempre las alertas sonoras/TTS de la app al altavoz/BT del teléfono (nunca al TX USB).
  - Selección independiente de `inputDeviceId` y `outputDeviceId` (*Split Routing*) vía `AudioManager.getDevices()` + selector de canal (`L`, `R`, `L+R`) + fallback `SharingMode::Exclusive → Shared` + `AudioDeviceCallback`.
  - **Protección de dispositivos USB compuestos (mcHF `0483:5732`, IC-705, QMX):** Reclamar estrictamente solo interfaces `USB_CLASS_COMM (0x02)` y `USB_CLASS_CDC_DATA (0x0A)` y prohibir resets USB con audio activo (evita desenganchar `snd-usb-audio` del kernel Linux).

---

## ADR-004: Arquitectura CAT en 3 Capas con Prioridad a IC-7300, IC-7100, mcHF y Extensibilidad Total

* **Estado:** Aprobada (2026-12-26)
* **Contexto:** Mantener cientos de radios escritas "a mano" en Java (como FT8CN) es insostenible; al mismo tiempo, las 3 emisoras reales del banco de pruebas (IC-7300, IC-7100 con CP2105 dual, mcHF compuesto STM32 FT-817) exigen fiabilidad absoluta.
* **Decisión:** Implementar `:core-cat` en 3 capas desacopladas:
  1. **Capa de Transporte:**
     - USB-Serial multi-dispositivo y multi-puerto vía **`mik3y/usb-serial-for-android`** (MIT), con `ProbeTable` custom (incl. `0x0483:0x5732` mcHF), soporte explícito de índices de puerto (CP2105 Port 0/1 del IC-7100) e inicialización inmediata `DTR=false, RTS=false` al abrir.
     - Bluetooth Classic SPP + Bluetooth LE UART (estilo `js8-firefly`).
     - Red TCP/UDP (`rigctld` puerto 4532, `flrig` XML-RPC 12345, y en fase futura Icom CI-V/IP estilo `wfview`).
     - Modo **Sin CAT / VOX** (para cables splitter jack sin interfaz CAT).
  2. **Capa de Protocolo (enfoque pragmático en 2 etapas tras revisión de Carbon):**
     - **Desde `v0.1`:** 4 drivers nativos limpios y 100% depurables — **(1) Icom CI-V** (IC-7300/7100/705/Xiegu), **(2) Yaesu 5-byte BCD** (`FT-817`/mcHF), **(3) Yaesu ASCII moderno** (`FT-991A/FT-710/FTDX10`) y **(4) Kenwood/Elecraft ASCII** (`TS-480/590/K3/QMX`)— más **motor declarativo JSON** estilo OmniRig (cubre >90% de equipos reales sin tocar Autotools).
     - **Desde `v0.2+`:** Integrar **`libhamlib`** en NDK (>250 radios) **parcheando directamente `hamlib/src/serial.c`** (~120 líneas) hacia callbacks JNI sobre `UsbSerialPort` (evitando el fallo `ENOTTY` de `termios`/`ioctl` sobre `socketpair()`).
  3. **Gestor de Bus y Seguridad:**
     - Cola priorizada (PTT siempre máxima prioridad sobre polling de S-meter/espectro).
     - Caché TTL de frecuencia/modo y *debouncing* de dial (protege el buffer STM32 del mcHF).
     - **Save/Restore automático** del estado del equipo al conectar/desconectar (patrón `flrig`).
     - **TOT (Time-Out Timer) por software** + watchdog de reconexión USB ante retornos de RF.

---

## ADR-005: Reloj Virtual Interno de Precisión (<50 ms sin Root para FT2)

* **Estado:** Aprobada (2026-12-26)
* **Contexto:** FT2 reduce los slots a **3,8 s** (tolerancia práctica ±50 ms). Android no permite modificar el reloj del sistema sin root, y en montaña/portable no hay internet.
* **Decisión:** Crear `:core-clock` manteniendo un **offset UTC virtual** anclado a `SystemClock.elapsedRealtimeNanos()` + marcas de muestra `oboe::AudioStream::getTimestamp(CLOCK_MONOTONIC)`:
  1. **Prioridad 1 (Offline <5 ms):** `GnssClock` / receptor GNSS interno **con constante fallback `DEFAULT_GPS_UTC_LEAP_SECONDS = 18`** (actualizable por JSON) cuando `hasLeapSecond() == false` (fallo real en >60% de chips Qualcomm/MediaTek en arranque en frío) + validación de sanidad (`|T_gnss - T_sys| < 3 s` o `DT` de banda).
  2. **Prioridad 2 (Online 5–25 ms — arranca en paralelo en `t=0` sin esperar GPS en interiores):** SNTP multi-muestra con filtro min-RTT (5–8 ráfagas + ajuste suave por *slew*).
  3. **Prioridad 3 (Fallback sin red ni GPS):** Mediana estadística de `DT` decodificados (N≥3) + ajuste manual fino en UI.
  4. **Calibración por perfil hardware y presupuesto FT2 (3,8 s):** Parámetros `rxDelayMs` y `txLeadMs` (pre-disparo PTT 15–30 ms) + **Decodificación FT2 en 2 Fases con *Hard Deadline* (`T_tx_start - 150 ms`)** (Fase 1 canal estrecho ±50 Hz del corresponsal activo en <35 ms → dispara PTT; Fase 2 resto de los 3 kHz en hilo secundario).

---

## ADR-006: Estrategia DSP C++/NDK sin Dependencia de Fortran

* **Estado:** Aprobada (2026-12-26)
* **Contexto:** Android NDK solo trae Clang/LLVM (C/C++) y carece de compilador Fortran (`gfortran`/`flang` listo para cross-compile). Compilar `libwsjt_fortran` directamente en NDK rompe el mantenimiento.
* **Decisión:** Todos los motores DSP en `:core-dsp` y `:mode-*` serán **C / C++ puro (CMake NDK)**, compilados en **una `.so` aislada por familia de modos** (`libmodem_ft.so`, `libmodem_js8.so`, `libmodem_hfclassic.so`, `libmodem_sstv.so`, `libmodem_freedv.so`, `libmodem_packet.so`) con `-fvisibility=hidden -Wl,--exclude-libs,ALL` (evita colisiones de `kissfft` y carga bajo demanda), alineación obligatoria de **páginas de 16 KB** (`-Wl,-z,max-page-size=16384` para Android 15/16) y **ABI Splits** (`arm64-v8a` + `armeabi-v7a`, `minSdk = 26`):
  - **FFT común:** `marton78/pffft` (SIMD ARM NEON) para waterfall 60 FPS y análisis espectral + `aicodix/dsp` (0BSD) y `liquid-dsp` (MIT) para filtros y resampling.
  - **FT8 / FT4 / FT2 / WSPR:** Base `kgoba/ft8_lib` (C99, MIT) ampliada en C++ con **sustracción coherente en 2 pasadas + OSD-1** (perfil Profundo para alcanzar ≥90% respecto a WSJT-X) y framing/sincro **FT2** (referencia `Decodium` / `wsjt-x_improved`, GPLv3).
  - **JS8:** Integrar motor C++ `js8core` de `JS8Call-improved/Android-port` (GPLv3).
  - **PSK / RTTY / Olivia / Contestia / MFSK / THOR / DominoEX / MT63 / CW / Hell / RSID:** Módems C++ de `w1hkj/fldigi` / `VK2ETA/AndFlmsg` (GPLv3) aislados de FLTK.
  - **SSTV / DSSTV:** `xdsopl/robot36` (0BSD RX) + `olgamiller/SSTVEncoder2` (Apache-2.0 TX) + extracción HAMDRM de `ON4QZ/QSSTV` / `easypal-next` (GPLv3).
  - **Voz Digital HF y Chat/Archivos ARQ Libre:** `drowe67/codec2` (LGPL-2.1) + `drowe67/radae` (BSD-2) + **`DJ2LS/FreeDATA` (GPLv3)** (alternativa libre a VarAC) + `aicodix/rattlegram` (0BSD, OFDM acústico 1 s).
  - **Packet / APRS / Winlink:** `wb2osz/direwolf` (`GPL-2.0-or-later`) / `QtSoundModem` (GPLv3) + `pflarue/ardop` (`ardopcf`, MIT).

---

## ADR-007: Logbook SQLite (Room WAL), Doble Velocidad UX, Diplomas EA/URE y LoTW Nativo

* **Estado:** Aprobada (2026-12-26)
* **Contexto:** El usuario necesita la inmediatez de **WinURECon** junto a la profundidad de **Swisslog / Log4OM / DXKeeper / Wavelog / PoLo**, con soporte real de servicios online y de diplomas españoles (DME/VGE/concursos URE).
* **Decisión:**
  - Persistencia en **SQLite (Room) con modo WAL** y backups ADIF automáticos rotativos.
  - Modelo normalizado **ADIF 3.1.4+** (`station_profiles`, `operations`, `qsos`, `qso_awards` N:M, `qso_sync_status` con máquina de estados `N/R/Q/Y/V/I`, `sync_queue` offline-first).
  - **LoTW en Android:** Descarga nativa vía `lotwreport.adi` + **3 vías de subida**: (1) firma `.tq8` nativa en Kotlin abriendo cualquier `.p12` legado de TQSL en memoria con **`BouncyCastle` (`bcpkix-jdk18on`, MIT)** y migrando de inmediato la clave RSA al **Android KeyStore** (arquitectura `TaffyQSL`, GPLv3) + dataset actualizable in-app del **`config.xml` de ARRL**, (2) puente API hacia **Wavelog/Cloudlog**, (3) exportación incremental ADIF (`CRLF`).
  - **Soporte EA/URE nativo:** Catálogo offline de 8.131 DME + DVGE + DCE/DMVE/DEFE (Ferrocarriles) + FEA (Faros) + DEE + DIE/DIEI, concursos declarativos JSON (UDC) y exportación **Cabrillo 3.0 + EDI REG1TEST (1 fichero/banda) + ADIF 3.1.4+ (`CRLF`, `MODE` real) + SOTA CSV v2 + QDURE**.

---

## ADR-008: Interfaz Adaptativa Smartphone + Tablet (Portrait y Landscape)

* **Estado:** Aprobada (2026-12-26)
* **Contexto:** La mayoría de apps Android de radio fracasan en tablet horizontal o al girar el móvil.
* **Decisión:** Usar **Jetpack Compose + Material 3 Adaptive (`WindowSizeClass`)**:
  - **Compacto (Móvil vertical):** Navegación inferior con pulgar (*bottom-heavy UI*), modo "Una Mano / Campo" opcional, botones ≥48–56 dp, alto contraste solar y tema AMOLED oscuro.
  - **Mediano (Móvil horizontal / Foldable):** Split de 2 columnas (Waterfall + Controles/Decodes).
  - **Expandido (Tablet horizontal):** Consola completa sin cambio de pestañas (Waterfall panorámico + Decodes/Chat/Tarjetas + Panel QSO/Log + Mapa de cuadrículas/Greyline o Controles CAT/S-meter/ALC simultáneos).

---

## ADR-009: Ejecución en Foreground Service y Protección contra Android Doze / RFI

* **Estado:** Aprobada (2026-12-26)
* **Contexto:** Apps como SDRangel sufren cortes a los 30 s por Android Doze; AndFlmsg dejaba el micrófono bloqueado.
* **Decisión:** Todo el motor activo (`:core-audio`, `:core-cat`, `:core-dsp`, `:core-clock`) corre dentro de un **`RadioForegroundService`** (`foregroundServiceType="microphone|connectedDevice|mediaPlayback"` según permisos Android 14+) con notificación persistente de estado (frecuencia, modo, TX/RX, botón rápido **STOP TX / SALIR**), *partial wakelock* controlado y liberación garantizada de micrófono/audio/USB/PTT al detener la sesión.

---

## ADR-010: Metodología Spec-Driven + Vertical Slices + Tests Reales (Escudo Anti-Olvidos)

* **Estado:** Aprobada (2026-12-26)
* **Contexto:** Experiencia previa del usuario con agentes de IA que dejan funciones incompletas o se olvidan detalles críticos.
* **Decisión:**
  1. Ningún módulo se implementa sin su especificación y checklist *Definition of Done* aprobados en `docs/`.
  2. Se trabaja por **Vertical Slices completos** (profundidad antes que anchura): no se abre un nuevo bloque de modos hasta que el bloque anterior cumpla el 100% de su DoD en pruebas reales.
  3. **Prohibición estricta de stubs silenciosos (`TODO()` en producción o botones "de adorno")**.
  4. **Pruebas obligatorias automatizadas:** Banco de archivos `.wav` reales de banda para verificar tasas de decodificación DSP + Simuladores CAT virtuales (IC-7300, IC-7100, mcHF) + tests unitarios de ADIF/indicativos/diplomas/concursos + validación CI de alineación ELF de 16 KB.

---

## ADR-011: Facilidad de Uso, Sistema de Ayuda 100% Offline y Seguridad Física ante RFI

* **Estado:** Aprobada (2026-12-26)
* **Contexto:** Una suite multimodo potente fracasa si intimida a principiantes, si exige internet en la montaña para consultar un ajuste de radio, o si el retorno de RF (RFI) congela la pantalla táctil durante una transmisión.
* **Decisión:**
  - Crear `:feature-help-offline` (<2 MB en `assets/`, ES/EN, búsqueda FTS5) con **4 Semáforos tocables en cabecera**, **"Doctor de Estación / Pre-Flight Check"** en 10 s, **fichas de menús internos por emisora**, **Atlas de Modos con audio sintético**, **glosario interactivo**, **checklists pre-operación híbridas** y **Modo Simulador / SWL** sin radio desde el primer arranque.
  - Divulgación progresiva (**Modo Básico vs. Experto**), 4 temas (**Claro, AMOLED, Alto Contraste Solar, Rojo Nocturno**), **Modo Bolsillo / Bloqueo táctil**, **atajos de teclado físico (`F1–F8`, `Esc`, `ESM`)** en tablet/hubs y **botón físico de pánico `PTT OFF` en la tecla Volumen Abajo** ante congelación táctil por RFI.
