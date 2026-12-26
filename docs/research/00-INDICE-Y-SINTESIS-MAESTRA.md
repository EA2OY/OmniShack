# Investigación Maestra: Ecosistema de Software de Radioafición (120+ Apps, Herramientas, APIs y Librerías Open-Source)

**Fecha:** 2026-12-26  
**Licencia objetivo del proyecto:** **GNU GPLv3 (`GPL-3.0-or-later`)**  
**Plataforma objetivo:** Android (Smartphone + Tablet en orientación vertical y horizontal, diseño adaptativo)  
**Equipos de referencia (banco de pruebas real):** Icom **IC-7300**, Icom **IC-7100** y **mcHF (UHSDR)** + soporte general para tarjetas USB genéricas, hubs USB-C (CAT + Audio independientes) y audio interno del teléfono/tablet (jack 3,5 mm / splitter TRRS / micro-altavoz).

---

## 1. Estructura de la Investigación

Esta investigación cubre **más de 120 aplicaciones, utilidades, protocolos y librerías reales y verificadas** (superando ampliamente el objetivo de 50–100 apps), divididas en 6 documentos temáticos de consulta permanente para arquitectura e ingeniería:

| Documento | Contenido | Nº de elementos analizados |
| :--- | :--- | :---: |
| [01-apps-moviles-modos-digitales.md](./01-apps-moviles-modos-digitales.md) | Apps Android e iOS de modos digitales (clásicas y repos 2023–2026) | **30 apps** |
| [02-suites-escritorio-modos-digitales.md](./02-suites-escritorio-modos-digitales.md) | Suites digitales de escritorio (WSJT, fldigi, HRD, MultiPSK, SSTV, VarAC, FreeDV, Winlink, SDR) | **31 suites** |
| [03-logbooks-concursos-y-apis-qsl.md](./03-logbooks-concursos-y-apis-qsl.md) | Logbooks clásicos/modernos, concursos (incl. WinURECon/URE), y especificación técnica de APIs QSO/QSL | **26 apps + 9 APIs** |
| [04-portable-pota-sota-propagacion-satelites.md](./04-portable-pota-sota-propagacion-satelites.md) | Apps comunitarias nuevas (2022–2026) de portable, POTA/SOTA/WWFF, propagación, alertas y satélites | **25+ ecosistemas** |
| [05-cat-audio-hubs-voicekeyer-sincronizacion.md](./05-cat-audio-hubs-voicekeyer-sincronizacion.md) | Control CAT, Hubs USB, Audio Android/Oboe, Voice Keyer (DVK), CW Keyer, sync <50 ms y matriz IC-7300/7100/mcHF | **21 herramientas** |
| [06-librerias-opensource-gplv3-ndk.md](./06-librerias-opensource-gplv3-ndk.md) | Librerías C/C++/Kotlin open-source reutilizables bajo GPLv3 en Android NDK y datasets offline | **24 librerías/datasets** |
| [07-ronda2-apps-extras-ota-y-freedata.md](./07-ronda2-apps-extras-ota-y-freedata.md) | Ronda 2: LLOTA, POTA.app, FreeDATA, WWBOTA, NanoVNA y apps comunitarias adicionales | **25+ apps/redes** |
| [08-concursos-y-diplomas-espana-ea-ure.md](./08-concursos-y-diplomas-espana-ea-ure.md) | Concursos y diplomas de España (URE, DME, DVGE, DCE, DEFE, FEA, FEDI-EA/EURAO) | **20+ programas EA** |
| [09-ecosistema-qsl-managers-y-generadores.md](./09-ecosistema-qsl-managers-y-generadores.md) | QSL Managers, generadores de tarjetas, etiquetas europeas, bureaux IARU/URE y SWL | **30+ herramientas QSL** |
| [10-satelites-radioaficionados.md](./10-satelites-radioaficionados.md) | Ecosistema de satélites amateur (LEO FM/Lineal, QO-100, ISS, AMSAT-EA, Hams.at, Doppler CAT, rotores Az/El, AR) | **37 apps/servicios** |

*(Descontando solapamientos entre categorías —como GridTracker2, Wavelog, QLog, Ham2K PoLo, Hamlib o flrig—, el catálogo supera las **115–125 entidades únicas verificadas**).*

---

## 2. Mapa de Código Open-Source Directamente Reutilizable bajo GPLv3

Uno de los mayores resultados de esta auditoría es que **no hace falta reinventar la matemática DSP ni la criptografía LoTW desde cero**, siempre que respetemos estrictamente las licencias verificadas:

### ✅ Compatibles y Recomendadas (Prioridad Alta)

| Dominio | Proyecto / Librería | Licencia Verificada | Aporte concreto a nuestra app |
| :--- | :--- | :--- | :--- |
| **FT8 / FT4 / FT2** | `kgoba/ft8_lib` + `patrickrb/FT8AF` + `N0BOY/FT8CN` + ref. `Decodium` / `wsjt-x_improved` | MIT / GPL-3.0 | Motor C99 ultraligero (FT8/FT4), mejoras de auto-ranking/POTA y portado de framing FT2 (3,8 s) |
| **JS8 nativo Android** | `JS8Call-improved/Android-port` (`js8core` C++ + JNI) | GPL-3.0 | ¡Ya existe port C++ NDK de JS8 para Android con UI Material 3! |
| **Modos HF clásicos (PSK, RTTY, Olivia, MFSK, THOR, MT63, CW, Hell, RSID)** | `VK2ETA/AndFlmsg` + `w1hkj/fldigi` | GPL-3.0 | Módems C++ de Fldigi ya adaptados a Android NDK + detección automática RSID |
| **SSTV RX + TX completos** | `xdsopl/robot36` (RX) + `olgamiller/SSTVEncoder2` (TX) + ref. `ON4QZ/QSSTV` / `easypal-next` | 0BSD + Apache-2.0 + GPL-3.0 | Recepción y transmisión SSTV (Martin/Scottie/Robot/PD120 ISS) + opción HAMDRM |
| **Mensajería OFDM rápida / EmComm** | `aicodix/dsp`, `aicodix/modem`, `aicodix/rattlegram`, `OpenResearchInstitute/ribbit` | 0BSD / GPL-3.0 | Bloques DSP C++ header-only limpísimos + mensajería COFDM/ROBUSTO por audio |
| **Voz Digital HF moderna** | `drowe67/codec2` + `drowe67/radae` + `pepefrog1234/RADE_decode_Android` | LGPL-2.1 / BSD-2 | FreeDV clásico + RADEV1/V2 neuronal funcionando ya en tiempo real en Android |
| **Packet / APRS / Winlink** | `wb2osz/direwolf` *(verificado `GPL-2.0-or-later`)* + `g8bpq/QtSoundModem` + `la5nta/pat` + `pflarue/ardop` (`ardopcf`) | GPL-2.0+ / GPL-3.0 / MIT | AX.25 300/1200, FX.25, IL2P, ARDOP HF y correo Winlink sin depender de VARA |
| **Audio Android baja latencia** | `google/oboe` + `marton78/pffft` (FFT NEON) + `jgaeddert/liquid-dsp` | Apache-2.0 / BSD / MIT | Audio 48 kHz `UNPROCESSED`, selección explícita RX/TX (jack/mic/USB/hub), waterfall 60 FPS |
| **CAT / USB-Serial** | `Hamlib/Hamlib` + `mik3y/usb-serial-for-android` + `VE3NEA/OmniRig` (patrón `.ini`) + `wf-group/wfview` | LGPL-2.1+ / MIT / GPL-3.0 | >250 transceptores + USB multi-puerto sin root (CP2102, CP2105 dual, CDC STM32, FTDI, CH340) + CI-V/IP |
| **LoTW nativo Android** | `sophiel-meow/TaffyQSL` | GPL-3.0 | Firma `.tq8` nativa en Kotlin usando Android KeyStore + `.p12`, sin compilar `tqsllib` |
| **Logbook / ADIF / Indicativos / Diplomas** | `MarSik/adif` + `ea4k/klog` + `foldynl/QLog` + `ham2k/ham-js-libs` + `wavelog/wavelog` + `gridtracker2` | Apache-2.0 / GPL-3.0 / MIT / BSD-3 | Parser ADIF 3.1.4+, resolución de indicativos compuestos, reglas DXCC/diplomas, fan-out sync |
| **Satélites / Mapas / Dashboard** | `rt-bishop/Look4Sat` + `sotlas` + `HamAlert` + `openhamclock` | GPL-3.0 / MIT | Motor orbital SGP4 en Kotlin+Compose, MapLibre vectorial offline, alertas y dashboard tablet |

### ⚠️ Alertas Legales Verificadas (NO copiar código)
1. **Repositorios sin archivo `LICENSE` explícito en raíz:** `danleetw/FT8TW`, `BubsGarage/PocketHF`, `SOTAmat/*`, `arodland/prop`, `SarahRoseLives/PocketDigi`. Aunque sean públicos en GitHub, por defecto son *All Rights Reserved* → **NO copiar código**, solo inspirarse en ideas o implementar protocolos públicos.
2. **Licencias potencialmente incompatibles con GPLv3:**
   - `ge0rg/aprsdroid` (`GPL-2.0`, varios archivos `GPL-2.0-only`) → no mezclar en el binario GPLv3.
   - `tqsllib` (`TrustedQSL License`, cláusulas de marca ARRL) → mejor usar el enfoque Kotlin nativo GPLv3 (`TaffyQSL`) + puente Wavelog.
3. **Software propietario / cerrado:** `qFT8`, `HAMQ`, `HRD/DM-780`, `MultiPSK`, `VarAC`/`VARA`, `HAMRS`, `WRL`, `Swisslog`, `WinURECon`, `N1MM+`, `JTAlert`, `SDR-Control`, `RadioMail`, `WoAD`, `Win4Icom`, `RS-BA1`, etc. → **solo inspiración de UX/funcionalidad y soporte de formatos/protocolos abiertos estándar**.

---

## 3. Las 15 Mejores Ideas Transversales Extraídas de las 120+ Apps

1. **Interfaz Adaptativa Smartphone vs. Tablet ("Cero fricción" en móvil, "Estación Completa" en tablet):**
   - *Móvil vertical:* diseño ergonómico con pulgar (*goatHAM*, *Ham2K PoLo*), vista de **Tarjetas de Indicativos** táctiles (estilo *JTAlert*) en vez de micro-líneas de texto, toque directo en waterfall para frecuencia TX (*SimpleFT8*) y modo ahorro de batería que baja FPS del waterfall sin afectar al decoder (*qFT8*).
   - *Tablet horizontal:* modo consola/dashboard tipo *SDR-Control* + *GridTracker2* + *OpenHamClock*: Waterfall panorámico + Lista de decodificados/Chat + Mapa de cuadrículas/Greyline + controles CAT/S-meter/ALC visibles a la vez.
2. **Audio Universal en Android (Cero dolores de cabeza):**
   - Selector **independiente** de dispositivo Entrada (RX) y Salida (TX) con `Oboe/AAudio`: permite **jack 3,5 mm / splitter TRRS**, **micrófono/altavoz interno** (acoplamiento acústico), **tarjeta USB genérica**, **audio integrado del equipo** (IC-7300/7100/mcHF) o **Hub USB-C con CAT + tarjeta de sonido separados**.
   - Siempre `InputPreset::Unprocessed` (desactiva AGC/supresión de ruido Android), `48000 Hz` nativo, selector de canal (`L` / `R` / `L+R`), fallback automático `Exclusive → Shared`, y medidor visual de recorte/ALC/IMD.
3. **Perfiles de Estación Hardware + Operación (Estilo *Cloudlog/Wavelog* + *QLog* + *flrig*):**
   - Vincular automáticamente `(VID/PID/Serial/Interface CAT + Dispositivo Audio RX/TX + Método PTT + Calibración rxDelay/txLead)` a un perfil (ej. `"IC-7300 Casa"`, `"IC-7100 Móvil"`, `"mcHF Portable"`, `"Walkie + Jack Splitter"`).
   - Al conectar/desconectar, **guardar y restaurar el estado del equipo** (*flrig*: modo, ancho de filtro, `DATA MOD` / `DATA OFF MOD`), y poner `DTR=false / RTS=false` al abrir serie para no clavar TX por accidente.
4. **Sincronización Horaria <50 ms sin Root (Imprescindible para FT2 de 3,8 s):**
   - Reloj virtual interno anclado a `SystemClock.elapsedRealtimeNanos()` + timestamps `CLOCK_MONOTONIC` de Oboe, alimentado por 3 niveles automáticos:
     1. **`GnssClock` / GPS interno** (<5 ms, 100% offline en SOTA/POTA).
     2. **SNTP multi-muestra min-RTT** (5–25 ms online, estilo *Kronos-Android*, ajuste suave por *slew*).
     3. **Auto-centrado estadístico DT** (estilo *JTSync*) + botón manual de ajuste fino DT (*FT8RX*).
5. **Voice Keyer (DVK) Híbrido Profesional (Estilo *N1MM+* + *SDR-Control* + *Parrrot*):**
   - Dos motores transparentes: **Nativo CI-V** (`0x28 0x00` memorias T1-T8 en IC-7300/7100) y **Audio DSP Oboe** (compatible con mcHF, tarjetas USB y jack en cualquier radio).
   - Bancos RUN y S&P, grabación *on-the-fly* desde el micro del móvil con *auto-trim* + filtro 300–2700 Hz + compresor/limitador `-1 dBFS`, Auto-CQ con cuenta atrás visual y aborto instantáneo (<15 ms).
6. **Familia FT (FT8 / FT4 / FT2 / WSPR) de Nivel Escritorio en Móvil:**
   - **Wait & Pounce** (*WSJT-X Improved*), **Cola visual de pile-up** (*MSHV*), **SuperHound / Fox-Hound**, **Auto-selección de frecuencia TX libre** (*JTDX*), **Filtros tipo chips** (`Solo CQ`, `Nuevo DXCC`, `Nuevo Grid`, `POTA/SOTA`, `Ocultar B4`), badges de usuario **LoTW/eQSL** en vivo (*CQRLOG*/*JTAlert*) y **auto-spotting off-grid por FT8** compatible con el protocolo público *SOTAmat*.
7. **JS8 como Chat Moderno (Estilo *VarAC* sobre protocolo abierto *JS8*):**
   - Interfaz tipo mensajería (burbujas, lista *Heard* con SNR/grid, acciones guiadas `SNR?`/`GRID?`/`Relay`/`Buzón` en 1 toque en vez de escribir sintaxis críptica).
8. **Modos Clásicos de Teclado sin Fricción (Estilo *DigiPan* + *DM-780* + *fldigi* + *MMTTY*):**
   - **RSID automático** (cambia solo a Olivia/Contestia/MFSK/THOR/MT63 al detectar preámbulo).
   - **Signal Browser multicanal** para PSK31/RTTY, **toque sobre indicativo** en el texto RX para cargar el QSO, **mini-osciloscopio XY + botones REV/UOS** en RTTY, perfiles DSP (`Normal`/`Flutter`/`Débil`), y barras deslizables de macros por contexto.
9. **SSTV Completo (RX + TX + ISS) + Plantillas de Cámara:**
   - Detección VIS automática, **corrección de inclinación (*Slant*) arrastrando el dedo**, presets de frecuencias (14.230, 145.800 ISS, QO-100), cámara del móvil → superposición automática de indicativo/QTH → transmisión en 2 toques, y galería vinculada al QSO en el logbook.
10. **Logbook de Doble Velocidad: Sencillez *WinURECon / FLE* + Potencia *Swisslog / DXKeeper / Log4OM*:**
    - **Modo Entrada Rápida / Concurso EA (WinURECon):** 1 fila limpia (`Call → RST → Exchange`) o entrada inteligente de una línea estilo *Ham2K PoLo* (`EA2OY 599 ES-0123`) con **Callsign Stacking** en pile-ups y herencia de contexto (*FLE*).
    - **Esquema SQLite WAL alineado 1:1 con ADIF 3.1.4+** + tabla `qso_awards` muchos-a-muchos (un QSO acredita a la vez DME + VGE + POTA + SOTA + DXCC + IOTA) + estado QSL estricto (`N/R/Q/Y/V/I`) por servicio.
    - **Soporte EA/URE de primera clase:** Catálogo offline de los **8.131 municipios DME** + **VGE** (sugeridos por GPS), plantillas declarativas de concursos URE/internacionales (JSON/UDC estilo *N1MM/DXLog*) y exportación **ADIF 3.1.4+, Cabrillo 3.0, EDI REG1TEST (VHF/UHF) y SOTA CSV v2**.
11. **Sincronización Offline-First ("Fan-Out Queue"):**
    - Al guardar un QSO, una cola persistente sincroniza en segundo plano (y reintenta al recuperar cobertura) con **QRZ**, **eQSL**, **ClubLog**, **Wavelog/Cloudlog**, **HRDLog**, **HamQTH**, **PSKReporter (MQTT + reportes)** y **LoTW** (descarga nativa `lotwreport.adi` + subida directa vía firma `.tq8` nativa tipo *TaffyQSL* y/o puente Wavelog).
    - **Backup automático rotativo ADIF** al cerrar sesión (*Log4OM v2*).
12. **Ecosistema Portable `*OTA` Integrado (`pota.app`, `llota.app`, SOTA, WWFF):**
    - Feed unificado de spots (**POTA `pota.app` + LLOTA `llota.app/api/public/spots` + SOTA + WWFF + DX Cluster + HamAlert**) con vistas Tarjetas/Tabla/Mapa, badges `ATNO / NEW PARK / NEW LAKE / P2P / L2L / S2S` y **Click-to-Tune vía CAT**.
    - Mapas vectoriales offline (*MapLibre*) con **polígonos de límites de parque** (*ScoutCAT*), **radio de 200 m de orilla para LLOTA** (multi-activación POTA+LLOTA+WWFF+DME), **radar de Zona de Activación SOTA** (GPS + barómetro, *SOTA Goat*) y **auto-actualización de cuadrícula Maidenhead por GPS**.
13. **Módulo "¿Quién me escucha?" en vivo:**
    - Suscripción ligera al **feed MQTT de PSKReporter** filtrado por tu indicativo + Telnet RBN opcional + matriz visual de "Calor de Bandas".
14. **Voz Digital HF (FreeDV + RADE) y Paquete/EmComm (APRS + Winlink ARDOP):**
    - Posibles de integrar como módulos independientes posteriores gracias a `codec2`/`radae`, `direwolf`/`QtSoundModem` y `ardopcf`+`Pat`, todos compatibles con GPLv3.
15. **Reglas Anti-Bugs Android (lecciones de errores reales en otras apps):**
    - Ejecutar siempre audio/DSP/CAT en **Android Foreground Service** con wakelock parcial (evita el "bug de los 30 segundos" de Android Doze en *SDRangel*).
    - Liberar siempre micrófono/USB al pausar o salir (evita el bug de *AndFlmsg*).
    - **TOT (Time-Out Timer) por software** y reconexión USB automática ante microcortes por RFI en HF.

---

## 4. Resumen Técnico de Referencia para Tus 3 Emisoras (IC-7300, IC-7100, mcHF)

| Parámetro | Icom IC-7300 | Icom IC-7100 | mcHF (UHSDR) |
| :--- | :--- | :--- | :--- |
| **USB interno** | Hub interno → CP2102 + PCM2901 | Hub interno → **CP2105 Dual UART** + PCM2901 | Compuesto STM32 (UAC1 + CDC-ACM) |
| **VID:PID** | `10C4:EA60` + `08BB:2901` | `10C4:EA70` (Port 0 CAT / Port 1 Aux) + `08BB:2901` | `0483:5732` (CDC suele ser interfaz 2) |
| **CAT / Dirección** | CI-V `0x94` (115200 bps `Unlink`) | CI-V `0x88` (Port 0 Enhanced) | Emulación Yaesu FT-817 (5 bytes BCD) |
| **Audio USB** | 48 kHz 16-bit estéreo | 48 kHz 16-bit estéreo | 48 kHz estricto (Audio o I/Q) |
| **Voice Keyer** | Nativo CI-V `0x28 0x00` **y** Audio WAV (`DATA OFF MOD = MIC,USB`) | Nativo CI-V `0x28 0x00` **y** Audio WAV | Audio WAV/PCM vía UAC1 + CAT PTT FT-817 |
| **Precaución Hub** | Hub externo **alimentado (PD/5V)** (hub anidado) + `DTR/RTS=false` al abrir | Hub alimentado + seleccionar **Port 0** explícitamente | `ProbeTable` custom `0483:5732`, no asumir `interface 0`, ferritas anti-RFI |
