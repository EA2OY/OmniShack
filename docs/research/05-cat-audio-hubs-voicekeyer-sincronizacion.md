# 05 — Control CAT, Audio Android/Hubs USB, Voice Keyer (DVK), CW Keyer, Sincronización Horaria (<50 ms) y Matriz IC-7300 / IC-7100 / mcHF

---

## Parte 1: 21 Herramientas y Ecosistemas Analizados

| # | Herramienta / App | Plataformas | URL / Repo | Licencia | Aporte clave a nuestra arquitectura Android |
|---|---|---|---|---|---|
| 1 | **Hamlib (`libhamlib`/`rigctld`)** | Multi + Android NDK | `https://github.com/Hamlib/Hamlib` | LGPL-2.1+ / GPL-2.0+ | >250 transceptores, `send_voice_mem`, caché TTL de estado, cliente/servidor TCP `4532` |
| 2 | **flrig** | Win, Linux, macOS | `https://github.com/w1hkj/flrig` | GPL-3.0+ | **Save/Restore automático del estado del rig** (modo, filtro, `DATA MOD`), polling selectivo para UARTs lentos, separación puerto CAT vs. PTT |
| 3 | **OmniRig** | Windows (concepto portable) | `https://github.com/VE3NEA/OmniRig` | MIT | **Perfiles declarativos `.ini`/JSON por radio** (`ReplyEnd=FD`, BCD) para soportar rigs nuevos sin recompilar |
| 4 | **wfview** | Multi + ARM | `https://github.com/wf-group/wfview` | GPL-3.0 | Implementación abierta de referencia **Icom CI-V USB y LAN/Wi-Fi** + espectro CI-V (`0x27`) + `rigctld` embebido |
| 5 | **Win4Icom Suite** | Windows | `https://icom.va2fsq.com/` | Comercial | Bus interno pub/sub CI-V sin colisiones; **pausar/priorizar stream de espectro durante TX** para no bloquear PTT |
| 6 | **Icom RS-BA1** | Windows | `icomjapan.com` | Comercial | Protocolo oficial UDP Icom (50001–50003) y mute limpio de RX durante TX |
| 7 | **SDR-Control (DL8MRE)** | iOS, iPadOS, macOS | `https://ham-radio-apps.com/` | Comercial | **Benchmark UX móvil** para Icom: waterfall táctil, filtros IF arrastrables, **Voice Keyer integrado** con 1 toque y medidor ALC/SWR en vivo |
| 8 | **Pocket RxTx** | Android | `https://www.yo3ggx.ro` | Freemium cerrada | OTG directo sin root, archivos `.rig` editables, gestión de **índice de interfaz USB** en chips duales (CP2105) |
| 9 | **RigPi (RSS)** | Linux/RPi + Web | `https://github.com/hlnurse/rigpi` | MIT | Persistencia de dispositivos USB por `VID/PID/Serial/InterfaceId` (no por path volátil) + macros CAT + Mumble |
| 10 | **CATSync** | Windows | `catsyncsdr.wordpress.com` | Shareware | **Debouncing de VFO** (vital para no saturar el buffer STM32 del mcHF) y apoyo opcional de WebSDR/KiwiSDR |
| 11 | **RemoteTx / HamRadio Control** | Web/RPi / Win | `remotetx.net` · SourceForge | Comercial / Abierta | Ergonomía táctil móvil y documentación exacta de menús USB de IC-7300/7100 |
| 12 | **RemoteHamRadio / RCForb** | Web / Win / Android | `remotehamradio.com` · `remotehams.com` | Comercial / Freeware | **Modelo canónico de radio**, **TOT (Time-Out Timer) de seguridad por software** y soporte de botón de volumen/headset como PTT |
| 13 | **K3NG CW Keyer** | Arduino/STM32 (USB) | `https://github.com/k3ng/k3ng_cw_keyer` | GPL-3.0 | Protocolo **WinKeyer sobre USB-Serial** en Hub USB; memorias con contador serie; síntesis CW en C++ Oboe con rampa 5 ms (nunca `Thread.sleep`) |
| 14 | **CW Skimmer** | Windows | `dxatlas.com/CwSkimmer/` | Shareware | Explotación de salida **USB Audio I/Q 48 kHz del mcHF** para decodificar espectro simultáneo |
| 15 | **CwGet** | Windows | `dxsoft.com/en/products/cwget/` | Shareware | Filtro Goertzel + envolvente adaptativa ultraligero en NDK C++, usable incluso por micrófono interno |
| 16 | **N1MM+ Voice Keyer (DVK)** | Windows | `n1mmwp.hamdocs.com` | Freeware cerrada | **Referente DVK:** bancos RUN/S&P, grabación *on-the-fly* con *auto-trim*, voicing fonético/números, Auto-CQ con aborto instantáneo, lead/tail PTT |
| 17 | **Parrrot / IcomKeyPad / yo3hjv** | Multi / Win / HW | `https://github.com/DB4SCW/parrrot` | MIT | Tramas directas CI-V `0x28 0x00 0x01..0x08` (play) / `0x00` (stop) + UI minimalista con botón gigante STOP y cuenta atrás |
| 18 | **HamSphere / Mumble** | Multi + Android | `https://github.com/mumble-voip/mumble` | Comercial / **BSD-3** | Audio remoto **Opus** (10–20 ms), puerta de ruido/VAD y EQ comunicaciones 300–2800 Hz |
| 19 | **ClockSync / JTSync / Kronos / TrueTime / `GnssClock`** | Android / Win | `lyft/Kronos-Android` · `instacart/truetime-android` | Apache-2.0 / SDK | **Reloj virtual interno sin root (<5–20 ms)** combinando `GnssClock` + SNTP min-RTT + fallback estadístico DT |
| 20 | **Google Oboe + USB Audio Recorder PRO** | Android NDK | `https://github.com/google/oboe` | **Apache-2.0** | Audio C++ `SCHED_FIFO`, selección independiente RX/TX (`setDeviceId`), `InputPreset::Unprocessed`, `getTimestamp(CLOCK_MONOTONIC)`, manejo de Hubs USB |
| 21 | **usb-serial-for-android** | Android | `https://github.com/mik3y/usb-serial-for-android` | **MIT** | CP210x (incluido **CP2105 dual**), FTDI, CH340, CDC-ACM con `ProbeTable` custom (`0x0483:0x5732` mcHF) y **RTS/DTR = false al abrir** |

---

## Parte 2: Matriz Hardware Verificada para Android USB OTG / Hub (Tus 3 Emisoras)

| Parámetro | **Icom IC-7300** | **Icom IC-7100** | **mcHF (Firmware UHSDR)** |
| :--- | :--- | :--- | :--- |
| **Arquitectura USB** | **Hub USB interno** → puente serie + codec audio en 1 cable USB-B | **Hub USB interno** → puente serie **dual** + codec audio en 1 cable mini-B | **Dispositivo USB Compuesto STM32** (UAC1 + CDC-ACM nativo) |
| **Chip USB-Serial** | Silicon Labs **CP2102** (1 UART) | Silicon Labs **CP2105 Dual UART** (Port 0 `Enhanced` = CI-V; Port 1 `Standard` = Keying/GPS) | **STM32 USB CDC-ACM** |
| **VID : PID típicos** | `0x10C4:0xEA60` (CP2102) + `0x08BB:0x2901` (PCM2901) | `0x10C4:0xEA70` (CP2105) + `0x08BB:0x2901` (PCM2901) | **`0x0483:0x5732`** (compuesto UHSDR) |
| **Codec Audio USB** | TI PCM2901 (UAC1, 16-bit, **48 kHz** estéreo) | TI PCM2901 (UAC1, 16-bit, **48 kHz** estéreo) | UAC1 STM32 (**48 kHz estricto**; soporta Audio o **I/Q**) |
| **Protocolo CAT** | Icom CI-V (`FE FE 94 E0 ... FD`), dirección **`0x94`** | Icom CI-V (`FE FE 88 E0 ... FD`), dirección **`0x88`** | Emulación **Yaesu FT-817** (5 bytes BCD big-endian) |
| **Baudrate recomendado** | **115200 bps** (`CI-V USB Port = Unlink from REMOTE`) | **19200 bps** (o 115200 si `Unlink` soportado) | **9600 / 38400 bps** (respetar pacing de comandos) |
| **Menús clave en la radio** | `CI-V Transceive = OFF`, `DATA MOD = USB`, **`DATA OFF MOD = MIC,USB`** (permite micro físico + DVK USB sin tocar menús) | `CI-V Transceive = OFF`, `DATA MOD = USB`, seleccionar **Port 0 (Enhanced)** para CI-V | `Audio -> USB Output = Audio` (no IQ para digitales), entrada TX `DIG EXT / LINE / USB`, forzar **48 kHz** en Android |
| **Voice Keyer (DVK)** | **Doble modo:** (1) Nativo CI-V `0x28 0x00 0x01..0x08` (stop `0x00`), (2) Audio WAV/PCM Oboe + CAT PTT `0x1C 0x00 0x01` | **Doble modo:** Nativo CI-V `0x28 0x00` **y** Audio WAV/PCM Oboe | **Audio WAV/PCM Oboe** por UAC1 + CAT PTT FT-817 (`0x08` TX ON / `0x88` TX OFF) |
| **CW Keying desde Android** | Texto CI-V nativo (`0x17`) + DTR/RTS + Audio CW | Texto CI-V nativo (`0x17`) + DTR/RTS (Port 1) + Audio CW | Audio CW (tono senoidal Oboe con rampa 5 ms) o keyer externo (K3NG) en Hub |
| **Trampas con Hubs USB** | **Hub anidado:** usar hub externo **alimentado (PD/5V)**; inicializar `DTR=false / RTS=false` al abrir puerto para no clavar TX | Hub alimentado + exponer **Port 0 y Port 1** explícitamente en la UI | `ProbeTable` custom `0x0483:0x5732`; **no asumir `interface 0`** (CDC suele ser `interface 2` tras UAC1) |
| **Resiliencia RFI** | Ferritas Mix 31/43 + watchdog de reconexión USB + TOT software | Igual + TOT en radio por si DTR/RTS queda alto al caer USB | Evitar cargadores PD ruidosos en el mismo hub + ferritas |

---

## Parte 3: Reglas de Oro de Audio Android (Jack / Mic / USB Genéricas / Hubs)

1. **Soporte simultáneo de 4 topologías de audio:**
   - **Audio integrado de emisora USB** (IC-7300, IC-7100, mcHF, IC-705, FT-710, QMX, Digirig).
   - **Hub USB-C (CAT USB-Serial + Tarjeta de sonido USB genérica C-Media/CM108 independientes)** — e incluso periféricos extra (K3NG Keyer, GPS USB NMEA).
   - **Jack 3,5 mm TRRS / adaptador USB-C a jack + splitter** hacia interfaz analógica/emisora (PTT por VOX, CAT Bluetooth/USB o tono en canal derecho).
   - **Micrófono y altavoz internos del teléfono/tablet** (acoplamiento acústico de emergencia o recepción SSTV ISS con un walkie).
2. **Configuración obligatoria de Google Oboe (C++):**
   - `AudioManager.getDevices()` → pasar `device.id` independiente a `setDeviceId()` para Input y Output (*Split Routing*: p. ej. grabar Voice Keyer desde micro del móvil y emitirlo por la tarjeta USB del transceptor).
   - `SampleRate = 48000` (resampleo interno C++ de calidad hacia 12 kHz / 8 kHz según módem).
   - `InputPreset::Unprocessed` (desactiva AGC, AEC y supresión de ruido del sistema).
   - `PerformanceMode::LowLatency`, probar `SharingMode::Exclusive` con **fallback automático a `SharingMode::Shared`** (imprescindible con codecs tras Hubs USB).
   - **Selector de canal (`Izquierdo` / `Derecho` / `L+R`):** soluciona interfaces mono cableadas a un solo canal.
   - `AudioDeviceCallback` para reconstrucción segura ante hot-plug en Hubs USB.

---

## Parte 4: Arquitectura de Reloj de Precisión (<50 ms para FT2 sin Root)

Android prohíbe cambiar el reloj del sistema sin root, por lo que la app mantendrá un **Reloj Virtual Interno** anclado a `SystemClock.elapsedRealtimeNanos()` + `oboe::AudioStream::getTimestamp(CLOCK_MONOTONIC)`:

1. **Nivel 1 — `GnssClock` / GPS interno (<1–5 ms, 100% offline):** Descuenta segundos intercalares GPS→UTC (18 s). Ideal en montaña (SOTA/POTA).
2. **Nivel 2 — SNTP multi-muestra con filtro min-RTT (5–25 ms online):** Patrón *Kronos-Android* (5–8 ráfagas UDP a `pool.ntp.org`, `time.google.com`, `time.cloudflare.com`, descarte de outliers y corrección suave por *slew*).
3. **Nivel 3 — Auto-centrado estadístico DT (fallback sin GPS ni red):** Patrón *JTSync* (mediana de los `DT` decodificados con N≥3) + ajuste manual fino en pantalla.
4. **Calibración por perfil (`rxDelayMs` / `txLeadMs`):** Descuenta latencia fija de codec/DSP (IC-7300 ~10–20 ms, mcHF ~20–40 ms) y pre-dispara PTT 15–30 ms antes del slot FT2.
