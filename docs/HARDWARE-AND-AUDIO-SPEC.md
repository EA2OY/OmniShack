# Especificación Técnica: Hardware, Audio Universal, Hubs USB, CAT, Voice Keyer (DVK) y Reloj (<50 ms)

Este documento fija los requisitos técnicos obligatorios de las capas `:core-audio`, `:core-cat`, `:core-clock` y `:mode-voicekeyer`.

---

## 1. Matriz de Perfiles Hardware Prioritarios (Banco de Pruebas EA2OY)

### 1.1 Icom IC-7300
* **Topología USB interna:** Hub USB interno → Silicon Labs **CP2102** (`0x10C4:0xEA60`) + TI **PCM2901** Audio (`0x08BB:0x2901`, UAC1 16-bit 48 kHz estéreo).
* **Protocolo CAT:** Icom CI-V binario (`FE FE 94 E0 ... FD`), dirección por defecto `0x94` (configurable por usuario).
* **Velocidad:** 115200 bps (`CI-V USB Port = Unlink from REMOTE`), fallback 19200 bps.
* **Comandos CI-V obligatorios soportados:**
  - Frecuencia (`0x03`/`0x05`), Modo + Filtro (`0x04`/`0x06`), Modo DATA (`0x1A 0x06`), Split (`0x0F`).
  - PTT (`0x1C 0x00 0x01` TX / `0x00` RX).
  - Lecturas de medidores: S-Meter (`0x15 0x02`), RF Power (`0x15 0x11`), SWR (`0x15 0x12`), ALC (`0x15 0x13`).
  - Conmutación fuente audio (`0x1A 0x05` para `DATA MOD` / `DATA OFF MOD`).
  - Memorias Voice Keyer nativas (`0x28 0x00 0x01..0x08` play, `0x00` stop).
  - Envío CW por texto (`0x17`, máx. 30 chars/trama) + velocidad WPM (`0x14 0x0C`).
* **Asistente de menú en la app:** Mostrar guía interactiva de verificación de menús recomendados (`CI-V Transceive = OFF`, `DATA MOD = USB`, `DATA OFF MOD = MIC,USB`, `USB MOD Level` ~25–40%).
* **Reglas críticas USB:** Forzar `DTR=false, RTS=false` al abrir; advertir al usuario usar **hub alimentado (PD/5V)** si se conecta tras un hub USB externo (hub anidado).

### 1.2 Icom IC-7100
* **Topología USB interna:** Hub USB interno → Silicon Labs **CP2105 Dual UART** (`0x10C4:0xEA70`) + TI **PCM2901** Audio (`0x08BB:0x2901`, 48 kHz).
* **Requisito crítico de puerto dual:** El CP2105 expone **2 interfaces serie independientes** bajo el mismo dispositivo USB:
  - **Port 0 (`Enhanced`):** Bus CI-V (`0x88` por defecto).
  - **Port 1 (`Standard`):** Keying CW/RTTY/PTT (DTR/RTS) / Datos / GPS.
  - La UI de `:core-cat` **debe enumerar y mostrar explícitamente ambos puertos** (`Port 0 - Enhanced` y `Port 1 - Standard`) y permitir asignar Port 0 a CAT y Port 1 (opcional) a CW/PTT auxiliar.
* **Soporte Multibanda:** Cubrir HF + 6m + **2m (144 MHz)** + **70cm (430 MHz)** incluyendo FM/SSB/CW/DATA para SSTV (ISS 145.800), FT8 VHF/UHF, APRS y satélites.
* **Voice Keyer:** Doble modo igual que IC-7300 (CI-V `0x28 0x00` + inyección WAV/PCM USB).

### 1.3 mcHF (Firmware UHSDR)
* **Topología USB:** Dispositivo USB Compuesto STM32 (`0x0483:0x5732`) con UAC1 (**48 kHz estricto**) + CDC-ACM.
* **Requisito crítico de enumeración:** Registrar `0x0483:0x5732` en `ProbeTable` custom de `usb-serial-for-android` (`CdcAcmSerialDriver`) y **no asumir `interface 0`** (en UHSDR el puerto serie CDC suele estar en `interface 2`, tras las interfaces de audio UAC1 `0` y `1`).
* **Protocolo CAT:** Emulación **Yaesu FT-817** (tramas binarias de 5 bytes, BCD big-endian: frecuencia, modo, PTT `0x08`/`0x88`, lectura estado RX/TX).
* **Protección de buffer STM32:** Aplicar *pacing* mínimo entre comandos (20–40 ms) y *debouncing* al mover frecuencia para no colgar la UART virtual del STM32.
* **Audio:** Forzar estrictamente **48.000 Hz** en Oboe (44.1 kHz provoca corrupción severa en mcHF). En modo normal recordar `Audio -> USB Output = Audio` (y preparar soporte futuro para entrada **I/Q estéreo 48 kHz**).
* **Voice Keyer / CW:** Al no tener DVK CI-V nativo ni comando de texto CW en FT-817, usar **Audio WAV/PCM por Oboe + CAT PTT FT-817** (y tonos CW sintetizados por Oboe con rampa coseno alzado de 5 ms, o keyer K3NG externo en Hub USB).

---

## 2. Topologías de Audio y Hubs USB Soportadas (`:core-audio`)

La app debe operar con total naturalidad en cualquiera de estas **4 configuraciones**, guardables como **Perfiles de Hardware**:

| Topología | Entrada RX | Salida TX | Control PTT | Casos de uso reales |
| :--- | :--- | :--- | :--- | :--- |
| **1. Cable USB único (Radio con audio integrado)** | USB Audio radio (48 kHz) | USB Audio radio (48 kHz) | CAT USB-Serial (o RTS/DTR) | IC-7300, IC-7100, mcHF, IC-705, FT-710, QMX, Digirig |
| **2. Hub USB-C (CAT + Tarjeta USB genérica)** | Tarjeta USB C-Media/CM108/genérica | Tarjeta USB genérica | Adaptador USB-Serial FTDI/CH340/CP210x (CAT o RTS/DTR) | Radios clásicas sin audio USB (IC-706, FT-817/857/897, TS-480...) + periféricos extra (K3NG Keyer, GPS USB) |
| **3. Audio interno por Jack 3,5 mm / USB-C-a-Jack + Splitter TRRS** | Entrada Mic del Jack (`TYPE_WIRED_HEADSET`) | Salida Auriculares (`TYPE_WIRED_HEADSET` / `HEADPHONES`) | VOX de la radio, CAT Bluetooth/USB, o tono PTT en canal derecho | Interfaces analógicas simples, walkies HT, cables caseros splitter |
| **4. Micrófono y Altavoz internos (Cero cables)** | `TYPE_BUILTIN_MIC` | `TYPE_BUILTIN_SPEAKER` | VOX o PTT manual | Escucha SWL, SSTV de la ISS con walkie, emergencias (MT63/Rattlegram), pruebas rápidas |

### Requisitos obligatorios de `:core-audio` (Google Oboe C++)
- [ ] **Split Routing independiente:** Elegir dispositivo de entrada y dispositivo de salida por separado (incl. fuente de micrófono independiente para grabar mensajes del Voice Keyer).
- [ ] **Identificación persistente:** Asociar dispositivos USB por `VID + PID + SerialNumber + InterfaceId` (nunca por rutas temporales).
- [ ] **Pipeline limpio:** `SampleRate = 48000 Hz`, `InputPreset::Unprocessed`, `PerformanceMode::LowLatency`, fallback `SharingMode::Exclusive → Shared`.
- [ ] **Selector de canal:** `Izquierdo (L)`, `Derecho (R)`, `Suma Mono (L+R)` tanto en RX como en TX (con opción de tono de disparo VOX/PTT en el canal opuesto para interfaces especiales).
- [ ] **Asistente de niveles (anti-splatter):** Vúmetro RX con indicador de *clipping* rojo y control fino de ganancia digital TX (`-40 dB` a `0 dB`) + generador de tono de prueba **TUNE** (1000/1500 Hz) para ajustar ALC a cero en digitales o al tercio en SSB.
- [ ] **Hot-plug seguro:** `AudioDeviceCallback` que pausa TX y reconstruye el stream limpiamente si se desconecta/reconecta el cable o hub USB.

---

## 3. Especificación del Voice Keyer (DVK) Híbrido (`:mode-voicekeyer`)

* **Doble backend transparente seleccionable por perfil/banco:**
  1. **Modo Nativo CAT (Icom CI-V `0x28 0x00`):** Dispara memorias internas T1–T8 del IC-7300/IC-7100 (`0x00` para parar).
  2. **Modo Audio DSP Oboe (Universal — mcHF, tarjetas USB y Jack):** Reproduce clips `.wav` (48 kHz mono) propios de la app con PTT por CAT / RTS-DTR / VOX.
* **Funciones profesionales obligatorias (inspiradas en N1MM+, SDR-Control y Parrrot):**
  - [ ] Bancos separados configurables (**RUN**, **S&P**, **POTA/SOTA**, **Personalizado**) con botones táctiles grandes codificados por color (8–12 memorias por banco).
  - [ ] **Grabación al vuelo (*On-the-fly*):** Grabar directamente desde el micrófono interno del teléfono, headset o entrada USB con vúmetro en tiempo real.
  - [ ] **Procesado DSP de voz (opcional activable por banco):** Recorte automático de silencios iniciales/finales (*auto-trim*), filtro pasa-banda de comunicaciones (**300–2700 Hz**), normalización RMS, compresor suave de voz y limitador de pico a **-1 dBFS**.
  - [ ] **Auto-CQ (Repetición periódica):** Intervalo de escucha configurable (1–15 s) con barra visual de cuenta atrás.
  - [ ] **Aborto instantáneo (<15 ms):** Botón gigante **STOP / ABORT** + cancelación automática si el operador pulsa PTT físico/botón de volumen o empieza a escribir un indicativo en el log.
  - [ ] **Tiempos configurables de relé:** `pttLeadMs` (20–80 ms antes de iniciar audio) y `pttTailMs` (20–50 ms tras finalizar audio) para no cortar primera ni última sílaba.
  - [ ] **Voicing dinámico (Fase avanzada):** Concatenación de clips fonéticos (`A..Z`, `0..9`, `59`) para dictar automáticamente números de serie de concurso o indicativos.
  - [ ] **Conmutación automática `MIC/USB`** por CAT al alternar entre voz en vivo y reproducción DVK (cuando el equipo lo requiera).

---

## 4. Especificación del Reloj Virtual de Precisión (`:core-clock`, <50 ms sin Root)

* **Reloj maestro interno:**
  $$T_{\text{UTC}} = T_{\text{ref}} + \left(\text{elapsedRealtimeNanos}() - \text{elapsedRefNanos}\right) + \text{manualDtOffsetMs}$$
* **Jerarquía automática de fuentes:**
  1. **`GnssClock` (GPS interno / USB NMEA):** Precisión <1–5 ms sin internet (corrigiendo segundos intercalares GPS→UTC desde `GnssClock.getLeapSecond()` con tabla fallback).
  2. **SNTP multi-muestra min-RTT:** 6 consultas UDP a `pool.ntp.org`, `time.google.com` y `time.cloudflare.com`; descarte de muestras con mayor RTT; ajuste progresivo (*slew*) nunca en mitad de un slot TX.
  3. **Fallback estadístico DT:** Mediana de `DT` decodificados (mínimo 3 estaciones en los últimos 2 ciclos) cuando el usuario opera sin GPS ni cobertura.
  4. **Ajuste manual fino:** Botones `±50 ms` / `±100 ms` accesibles en pantalla.
* **Compensación de latencia de cadena de audio:** Uso de `oboe::AudioStream::getTimestamp(CLOCK_MONOTONIC)` + parámetros `rxDelayMs` y `txLeadMs` por perfil de radio.
* **Indicador permanente en cabecera:** Badge discreto `[GNSS ±3ms]`, `[NTP ±12ms]`, `[DT-SYNC ±35ms]` o aviso ámbar/rojo si la incertidumbre supera el umbral del modo activo (ej. >50 ms en FT2, >400 ms en FT8).

---

## 5. Control Doppler CAT Satelital, Transverters / LNB y Rotores Az/El

1. **Topologías Doppler CAT soportadas en `:core-cat`:**
   - **Half-Duplex (IC-7100 prioritario EA2OY, FT-817/818, IC-705, mcHF+transverter):** Split VFO A/B, actualización continua RX en recepción, **congelación estricta de envíos CAT durante TX** (evita clicks/saltos de PLL), pre-posicionamiento TX antes de PTT/al soltar PTT, umbral anti-saturación (**≥500 Hz FM**, **≥20–50 Hz SSB/CW/FT4**) y pacing de 500–1000 ms (respetando 20–40 ms entre tramas).
   - **Full-Duplex Nativo (IC-9700, IC-9100, FT-847):** En **IC-9700** usar comandos extendidos `0x25` (Main/Sub sin conmutar VFOs, eliminando el *VFO-swap flicker*) y recordar que `0x26` devuelve `FA` (NAK) en Satellite Mode (`0x16 0x5A`), por lo que el modo se fija antes de activar Satellite Mode o gestionando Split/Dual-Watch; soportar audio dual estéreo USB Main/Sub.
   - **Dual-Rig en Hub USB-C:** Abrir dos sesiones `RigController` independientes (`Rig RX` + `Rig TX`) sobre un Hub USB-C alimentado para full-duplex sin conmutación de VFO.
   - **Dual-HT (sin CAT):** Tabla visual de 5 memorias (`+10 / +5 / 0 / -5 / -10 kHz`) destacando el canal activo en cada segundo del pase.
   - **User Tune Tracking:** Si el operador gira la rueda de sintonía física en un transpondedor lineal, el lazo Doppler absorbe el nuevo offset sin devolver el dial atrás.
2. **Perfiles de Transverter / LNB (`LoOffsetConfig`):** Soporte de `rxLoHz`, `txLoHz` e inversión de mezcla para **QO-100** (LNB 9750 MHz → FI 739 MHz; transverter 144/432 → 2400 MHz) y bandas de microondas, mostrando y registrando en ADIF siempre las frecuencias RF reales (`10489.xxx` / `2400.xxx` MHz).
3. **Control de Rotores Az/El (`:core-cat` / `:feature-satellites`):**
   - **Hamlib `rotctld` sobre TCP/Wi-Fi (puerto `4533`):** comandos `p`, `P <az> <el>`, `S`.
   - **USB-Serie directo (OTG / Hub USB, siempre `DTR=false, RTS=false` al abrir):** **Yaesu GS-232A/B** (`C2`, `Waaa eee`, `S`), **EasyComm II/III** (`AZ... EL...`) y **Alfa SPID ROT2PROG** (13 bytes).
   - **Protección mecánica:** *Deadband* angular configurable (2°–5°), **Flip Mode 180°** para pases cenitales, límites `minEl`/`maxAz` (360°/450°) y botón **PARK / STOP EMERGENCIA**.
