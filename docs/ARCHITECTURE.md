# Arquitectura Técnica del Sistema

Este documento define la estructura modular, los flujos de datos en tiempo real, los contratos entre capas y la arquitectura de persistencia para la suite Android multimodo bajo **GPLv3**.

---

## 1. Vista General de Capas y Módulos Gradle

El proyecto se organiza como un **monorepo multi-módulo Gradle** para aislar dependencias, acelerar compilaciones y garantizar que cada modo digital sea un módulo verdaderamente desacoplado:

```text
proyecto/
├── app/                          # Ensamblado final, DI (Hilt/Koin), navegación, RadioForegroundService
├── core/
│   ├── core-model/               # Modelos de dominio puros (RadioState, Qso, ModeId, AudioDevice, Band)
│   ├── core-audio/               # C++ NDK + Google Oboe (AAudio), Split Routing, Resampler, Level/ALC meter
│   ├── core-dsp/                 # C++ NDK común: PFFFT (NEON), waterfall ringbuffer, aicodix/dsp, liquid-dsp
│   ├── core-cat/                 # usb-serial, Hamlib NDK, backends CI-V/FT-817/Kenwood, JSON rigs, BT/TCP, TOT
│   ├── core-clock/               # Reloj virtual <50 ms: GnssClock + SNTP min-RTT + DT median + calibración
│   ├── core-logbook/             # Room SQLite (WAL), ADIF 3.1.4+, Cabrillo, EDI, SOTA CSV, parser indicativos
│   ├── core-awards/              # Motor diplomas JSON, cty.dat/XML, 8.131 DME, VGE, POTA/LLOTA/SOTA/WWFF offline
│   ├── core-sync/                # Fan-Out Sync Queue offline-first (QRZ, eQSL, ClubLog, Wavelog, HRDLog, HamQTH, LoTW)
│   └── core-ui/                  # Sistema de diseño Material 3 Adaptive, Waterfall Compose/OpenGL, componentes táctiles
├── modes/
│   ├── mode-api/                 # Contrato ModePlugin + ModemEngine JNI + contrato de paneles Smartphone/Tablet
│   ├── mode-ft/                  # FT8, FT4, FT2, WSPR (+ SOTAmat FT8 off-grid, SuperHound, Wait & Pounce, Pile-up Queue)
│   ├── mode-js8/                 # JS8 (js8core C++ JNI + UX chat moderno, Heartbeats, Buzón, Relays)
│   ├── mode-hf-classic/          # Módems fldigi C++ (PSK, RTTY + XY, CW + Keyer, Olivia, MFSK, THOR, MT63, Hell, RSID)
│   ├── mode-sstv/                # Robot36 RX + SSTVEncoder2 TX + HAMDRM (QSSTV/easypal-next) + Galería + Slant táctil
│   ├── mode-voicekeyer/          # Voice Keyer (DVK) híbrido: CI-V 0x28 nativo + Audio DSP Oboe (RUN/S&P, Auto-CQ)
│   ├── mode-freedv/              # [Fase posterior] FreeDV Codec 2 + RADEV1/V2 + FreeDATA ARQ (alternativa GPLv3 a VarAC)
│   └── mode-packet-winlink/      # [Fase posterior] APRS/AX.25/FX.25/IL2P (Direwolf/QtSoundModem) + Winlink (ardopcf) + Rattlegram
├── features/
│   ├── feature-help-offline/     # Onboarding <60s, Doctor de Estación, Fichas menús radios, Atlas audio sintético, Glosario FTS5
│   ├── feature-logbook/          # UI Logbook doble velocidad (WinURECon/PoLo rápido + Swisslog/DXKeeper + Editor Masivo ADIF)
│   ├── feature-qsl/              # Diseñador QSL 140x90/PDF/PNG/QR, Etiquetas A4/Térmicas, Bureau IARU/QDURE/EuroBureau, OQRS, QSL Manager, SWL
│   ├── feature-portable/         # Buscador offline de referencias + Navegación Maps/OsmAnd/GPX + Combos, Spots 3-capas, MapLibre, Radar SOTA
│   ├── feature-propagation/      # PSKReporter MQTT "¿Quién me escucha?", RBN, Balizas NCDXF, Dashboard OpenHamClock
│   └── feature-satellites/       # [Fase v0.5a/v1.0] Look4Sat SGP4 Kotlin+Compose + Doppler CAT (ISS SSTV PD120 / V-UHF)
└── test-fixtures/
    ├── wav-corpus/               # Grabaciones WAV reales de banda para tests automáticos de regresión DSP
    └── rig-simulators/           # Simuladores virtuales de IC-7300, IC-7100 (dual UART) y mcHF (FT-817)
```

---

## 2. Diagrama de Arquitectura en Tiempo Real

```mermaid
flowchart LR
    subgraph HW["Hardware Físico"]
        RIG["IC-7300 / IC-7100 / mcHF / Otros"]
        HUB["Hub USB-C Alimentado<br/>(CAT + Tarjeta USB + Aux)"]
        JACK["Jack 3.5mm / Splitter TRRS<br/>o Mic/Altavoz Internos"]
        GPS["GNSS Interno / Red NTP"]
    end

    subgraph SVC["RadioForegroundService (Inmune a Doze)"]
        AUDIO["core-audio (C++ Oboe 48kHz)<br/>Split RX/TX · Unprocessed · Canal L/R"]
        DSP["core-dsp (C++ PFFFT NEON)<br/>Waterfall 60fps · Resampler 48→12/8kHz"]
        CLOCK["core-clock (<50ms)<br/>GnssClock → SNTP → DT-Sync"]
        CAT["core-cat (Bus Priorizado)<br/>usb-serial · Hamlib · CI-V/FT817 · TOT"]
        MODE["Módulo Activo (mode-*)<br/>ModemEngine JNI + Máquina de Estados"]
    end

    subgraph DATA["Datos y Sincronización"]
        LOG["core-logbook (Room WAL)<br/>ADIF 3.1.4+ · qso_awards N:M"]
        AWARDS["core-awards (Offline)<br/>cty.dat · 8.131 DME · POTA/SOTA"]
        SYNC["core-sync (Fan-Out Queue)<br/>LoTW · QRZ · eQSL · ClubLog · Wavelog"]
    end

    subgraph UI["UI Jetpack Compose Adaptive"]
        PHONE["Smartphone<br/>(Vertical / Horizontal / 1 Mano)"]
        TABLET["Tablet<br/>(Consola Multipanel + Dashboard)"]
    end

    RIG <--> HUB
    HUB <--> AUDIO
    HUB <--> CAT
    JACK <--> AUDIO
    GPS --> CLOCK

    AUDIO <--> DSP
    DSP <--> MODE
    CLOCK --> MODE
    CAT <--> MODE

    MODE --> LOG
    AWARDS <--> MODE
    AWARDS <--> LOG
    LOG --> SYNC

    DSP --> UI
    MODE <--> UI
    CAT <--> UI
    LOG <--> UI
```

---

## 3. Contratos Clave Entre Capas (Anti-Acoplamiento)

### 3.1 Contrato Desacoplado de Módulos de Modo (`:mode-api` — Revisado por Carbon)
Para evitar acoplar el ciclo de vida de Compose (`Activity`) al servicio de radio (`RadioForegroundService`) y soportar tanto módems de banda base como Voice Keyer y FreeDV de 4 extremos, cada modo implementa **dos contratos independientes**:

1. **`ModemSessionDriver` (Headless — vive en `RadioForegroundService`, cero dependencia de UI):**
   - `modeId: ModeId`, `category: ModeCategory`, `nativeLibName: String` (`.so` aislada cargada bajo demanda).
   - `audioSpec: AudioPipelineSpec` (`sealed interface`: `BasebandModem(sampleRateHz, channels)` para FT/JS8/Fldigi/SSTV/Packet · `DualEndpointVoiceCodec(radioRateHz, operatorVoiceRateHz)` para FreeDV/RADE · `OnDemandPlaybackOrCat` para Voice Keyer DVK).
   - `requiresTimeSync: Boolean`, `maxClockErrorMs: Int`, `recommendedRigMode: RigModulation`.
   - `telemetry: StateFlow<ModeTelemetry>` y `waterfallMarkers: StateFlow<List<WaterfallMarker>>` (corchetes RX/TX Split, doble línea Mark/Space RTTY, ancho 2,4 kHz SSTV/FreeDV, múltiples cursores Signal Browser).
   - `onCommand(cmd: ModeCommand)` y emisión de eventos al **`QsoDraftBus`** único (`SetCall`, `SetRst`, `SetGrid`, `SetExchange`, `AttachImageUri`, `AutoCommitQso`).
2. **`ModeScreenRenderer` (Stateless Compose — vive en `Activity`):**
   - `CompactContent(...)`, `MediumContent(...)`, `ExpandedContent(...)` adaptados a `WindowSizeClass`.
   - `onWaterfallTap(audioFreqHz: Float, isLongPress: Boolean)` y barra de macros contextuales.

### 3.2 Flujo de Audio Determinista, Cero Recomposiciones 60 Hz y Ahorro de Batería
* **Dos streams Oboe 100% independientes (RX y TX)** en hilos `SCHED_FIFO` (inmune a *clock drift* en Split Routing).
* **Prohibido** llamar a JNI, reservar memoria (`new`/`malloc`), usar mutex bloqueantes o hacer I/O dentro de `onAudioReady`.
* Transferencia entre Oboe RT y DSP/Modem mediante **Ring Buffers lock-free SPSC** con timestamps `CLOCK_MONOTONIC`.
* **Cero recomposiciones Compose a 60 Hz:** El *Waterfall* (`PFFFT` NEON) y los vúmetros leen buffers circulares preasignados directamente en `Canvas / drawWithContent` (o `GLSurfaceView`); las listas de decodificados usan modelos `@Immutable` actualizados solo por lotes al final de cada pasada (o *throttled* cada 100–150 ms en texto continuo).
* **Pausa automática de FFT gráfico en `ON_STOP`:** Al apagar la pantalla en portable, `:core-dsp` detiene las 60 FFTs/s del waterfall visual manteniendo activo únicamente el resampler + decoder (-35–45% consumo de batería).
* **Aislamiento `.so` y páginas de 16 KB:** Cada familia de modos compila su propia `.so` con `-fvisibility=hidden -Wl,--exclude-libs,ALL -Wl,-z,max-page-size=16384` para evitar colisiones de símbolos C y cumplir Android 15/16.

### 3.3 Bus CAT Priorizado (`:core-cat`)
```mermaid
flowchart TD
    REQ1["PTT ON / OFF / ABORT (Prioridad 0 - Crítica)"] --> Q["Cola Priorizada CAT"]
    REQ2["Cambio Frecuencia / Modo / Split / DVK (Prioridad 1)"] --> Q
    REQ3["Polling S-Meter / ALC / SWR / VFO (Prioridad 2 - Throttled)"] --> Q
    REQ4["Stream Espectro CI-V 0x27 (Prioridad 3 - Pausado en TX)"] --> Q
    Q --> ENGINE["Motor Protocolo<br/>(Nativo CI-V / FT-817 / Hamlib / JSON)"]
    ENGINE --> TOT["Supervisor TOT & Echo Filter"]
    TOT --> TRANS["Transporte<br/>(USB-Serial / BT-BLE / TCP rigctld)"]
```

---

## 4. Arquitectura de Seguridad Operativa (Protección de Equipos)

1. **TOT (Time-Out Timer) por software:** Límite configurable (por defecto 180 s en voz/teclado, 20 s en FT8, 10 s en FT4, 5 s en FT2). Si el hilo de UI se congela o un módem no corta, el watchdog de `:core-cat` fuerza `PTT OFF` automáticamente.
2. **Estado seguro al conectar/desconectar USB:** Al abrir cualquier puerto serie se fuerza `DTR = false`, `RTS = false`. Al detectar `ACTION_USB_DEVICE_DETACHED` o error de audio USB, se detiene la transmisión y se notifica sin crashear.
3. **Save & Restore del Transceptor:** Al iniciar sesión CAT se lee y guarda la configuración previa (`VFO`, `Modo`, `Filtro`, `DATA MOD`), restaurándola limpiamente al cerrar sesión si el usuario tiene activada la opción.
4. **Protección de Integridad del Logbook:** SQLite en modo **WAL** (`Write-Ahead Logging`), escritura transaccional inmediata por cada QSO confirmado y respaldo ADIF automático al finalizar operación.
