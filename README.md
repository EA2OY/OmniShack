<div align="center">

<img src="docs/omnishack-icon-512.png" alt="Icono de OmniShack: bisel VFO, torre RF y cascada SDR" width="136">

# OmniShack · estación digital y control SDR para Android

**FT8, FT4, FT2, JS8, WSPR, SSTV, RTTY, PSK, CW, Voice Keyer, consola SDR, satélites, libro de guardia y QSL en una sola app libre para móvil y tablet.**

Conecta tu emisora por USB-OTG, Bluetooth, red Wi-Fi o cable de audio y opera sin llevar cinco aplicaciones distintas.

[![Descargar v1.1.2](https://img.shields.io/badge/v1.1.2-Descargar%20APK-00b8d4?style=for-the-badge&logo=android&logoColor=white)](https://github.com/EA2OY/OmniShack/releases/tag/v1.1.2)
[![Documentación técnica](https://img.shields.io/badge/Docs-Arquitectura-1fa97f?style=for-the-badge&logo=readthedocs&logoColor=white)](docs/ARCHITECTURE.md)
[![Ko-fi](https://img.shields.io/badge/Ko--fi-Invítame%20a%20un%20café-ff5e5b?style=for-the-badge&logo=kofi&logoColor=white)](https://ko-fi.com/ea2oy)

[![Descargas](https://img.shields.io/github/downloads/EA2OY/OmniShack/total?label=descargas&color=2ea44f)](https://github.com/EA2OY/OmniShack/releases)
[![Estrellas](https://img.shields.io/github/stars/EA2OY/OmniShack?label=estrellas&color=ffd35c)](https://github.com/EA2OY/OmniShack)
[![Android 8.0–17](https://img.shields.io/badge/Android-8.0%20a%2017%20·%2016%20KB%20ELF-555)](#-instalar)
[![Licencia GPL v3](https://img.shields.io/badge/licencia-GPL%20v3-blue)](LICENSE)

[Pantallas](#-así-se-ve) · [Qué incluye](#-qué-incluye) · [¿Sirve para mi radio?](#-sirve-para-mi-radio) · [Consola SDR y puente PC](#-consola-sdr-y-puente-pc) · [Instalar](#-instalar) · [Primeros pasos](#-primeros-pasos) · [Seguridad RF](#-seguridad-rf) · [Compilar](#-compilar-desde-el-código-fuente) · [English](#-english)

</div>

> [!WARNING]
> **Versión `v1.1.2` verificada en Android real (POCO F6 Android 16 y Honor MagicPad 4 Android 17) y en simuladores DSP/CAT.**
> Antes de salir al aire por primera vez con tu equipo, comprueba el audio en recepción y haz la primera prueba de transmisión con **carga artificial** o a baja potencia vigilando el **ALC**.
> Si la pruebas con tu transceptor, [cuéntame qué tal va](https://github.com/EA2OY/OmniShack/issues/new/choose): ayuda mucho a pulir perfiles de radio y cables reales.

Hasta ahora, operar en Android desde el cuarto de radio o en portable obligaba a saltar de una app para FT8 a otra para SSTV, otra para satélites, otra para el log y otra para controlar la emisora. **OmniShack** reúne todo en un solo entorno modular con motor de audio **Oboe** a 48 kHz, cuatro librerías nativas **C++20 NDK** alineadas a páginas de 16 KB y una interfaz de instrumento pensada tanto para teléfonos veteranos (`320 dp`) como para tablets grandes en apaisado.

---

## 📺 Así se ve

<table>
<tr>
<td width="25%" valign="top"><img src="docs/img/ft8_waterfall.png" alt="FT8, FT4, FT2 y WSPR con panadapter, cascada HD y tarjetas de decodificación" width="100%"><br><b>FT8 · FT4 · FT2 · WSPR</b><br>Panadapter 2D, cascada HD 512×144, secuenciador de 7 pasos y etiquetas POTA/SOTA/DXCC.</td>
<td width="25%" valign="top"><img src="docs/img/rig_remote_icom.png" alt="Consola Remota SDR con piel Icom IC-7300 y espectro Catmull-Rom 1024px" width="100%"><br><b>Consola SDR · Icom</b><br>Espectro RF CI-V 0x27 reconstruido a 1024 px, medidores Po/SWR/ALC/Vd/Id y controles de radio.</td>
<td width="25%" valign="top"><img src="docs/img/rig_remote_yaesu.png" alt="Consola Remota SDR con piel Yaesu FTX-1/FTDX10 y S-Meter arco analógico" width="100%"><br><b>Consola SDR · Yaesu</b><br>Piel Yaesu FTX-1/FTDX10 con S-Meter analógico de aguja luminosa y cascada 3D-DSS.</td>
<td width="25%" valign="top"><img src="docs/img/satellites_radar.png" alt="Satélites y QO-100 con radar polar, brújula real y Doppler automático por CAT" width="100%"><br><b>Satélites y QO-100</b><br>Radar polar con brújula real compensada, Doppler CAT 1 Hz, FI de transverter y rotor <code>rotctld</code>.</td>
</tr>
</table>

<details>
<summary><b>Más pantallas (Voice Keyer, QSL WYSIWYG, Mapa Portable, Selector de Modos y Doctor)</b></summary>

<br>

<table>
<tr>
<td width="25%" valign="top"><img src="docs/img/voice_keyer.png" alt="Voice Keyer DVK con 8 memorias, seguro AIRE SEGURO y Auto-CQ" width="100%"><br><b>Voice Keyer (DVK)</b><br>4 bancos × 8 memorias (CI-V 0x28 u Oboe WAV), seguro <i>Aire Seguro</i> y aborto en &lt; 15 ms.</td>
<td width="25%" valign="top"><img src="docs/img/qsl_designer.png" alt="Diseñador WYSIWYG de tarjetas QSL 140x90 mm con QR vectorial y etiquetas A4" width="100%"><br><b>QSL Manager y Etiquetas A4</b><br>Vista previa 140×90 mm con QR vectorial ZXing, impresión A4 2×2 y selector interactivo de etiquetas.</td>
<td width="25%" valign="top"><img src="docs/img/portable_map.png" alt="Mapa táctico offline Qué hay cerca de mí con referencias POTA, SOTA y DME" width="100%"><br><b>Mapa Portable Offline</b><br>«¿Qué hay cerca de mí?» para POTA, SOTA, LLOTA, DME y repetidores con exportación GPX/CHIRP.</td>
<td width="25%" valign="top"><img src="docs/img/doctor_help.png" alt="Doctor de Estación y manual técnico offline en español" width="100%"><br><b>Doctor de Estación</b><br>Verificación previa a TX (reloj UTC, audio Oboe, CAT) y manual técnico offline por emisora.</td>
</tr>
</table>

<p align="center">
  <img src="docs/img/mode_deck.png" alt="Selector de modo Mode Deck con las 10 suites de OmniShack" width="32%"><br>
  <sub>Selector de modo (<i>Mode Deck</i>) con acceso en un toque a todas las suites.</sub>
</p>

</details>

<sub>Capturas tomadas directamente en un POCO F6 real (Android 16) ejecutando OmniShack <code>v1.1.1</code>. En tablets como la Honor MagicPad 4 (3000×1920) se activa automáticamente el raíl lateral y la cabina de 3 paneles.</sub>

---

## 📡 Qué incluye

| Módulo | Recibe / Muestra | Transmite / Acción |
| :--- | :--- | :--- |
| 💬 **FT8 · FT4 · FT2 · WSPR** | Decodificador nativo `ft8_lib` con sustracción multipasada, FT2 4-FSK nativo (3,8 s), colores DXCC/B4/POTA y reloj GNSS + SNTP | Secuenciador automático con `Hold TX`, `QSO Lock`, `Wait & Pounce`, cola de *pile-up*, salto de bandas WSPR, SOTAmat off-grid y UDP WSJT-X (`:2237`) |
| ✉️ **JS8Call** | 4 velocidades (`Slow`, `Normal`, `Fast`, `Turbo`), demodulador 8-FSK Costas en vivo, estaciones oídas y buzón *Inbox* | Chat en hilos, comandos dirigidos (`SNR?`, `GRID?`, `MSG`), *Heartbeat* y envío multitrama completo |
| ⌨️ **HF Clásico** | BPSK31/63/125 con *Signal Browser* multicanal, RTTY 45,45 (REV/UOS + osciloscopio XY), CW, MFSK16, Olivia 8/250, MT63-1KL, Feld-Hell y cambio automático RSID | Teclado y macros por audio Oboe 12→48 kHz o manipulación CW nativa por CAT CI-V |
| 🖼️ **SSTV** | Auto-VIS, raster en vivo, corrección manual de *Slant*, modos Robot, Martin, Scottie e **ISS PD120** | Envío de fotos de la galería del teléfono (reescaladas sin llenar RAM) o carta de ajuste |
| 🎙️ **Voice Keyer (DVK)** | 4 bancos × 8 memorias (`RUN`, `S&P`, `POTA/SOTA`, `Personalizado`), seguro `AIRE SEGURO` y cuenta atrás Auto-CQ | Disparo nativo Icom CI-V (`0x28`) o grabación/reproducción WAV Oboe 48 kHz con paso banda vocal y limitador `-1 dBFS` |
| 🎛️ **Consola Remota SDR** | Espectro RF CI-V `0x27` (475 puntos reconstruidos a 1024 columnas con interpolación Catmull-Rom), 7 pieles de fabricante y 3 estilos de S-Meter | Sintonía táctil en la cascada, controles RF/AF/Mic/Pre/Att/NB/NR/AGC/ATU/Split, puente Wi-Fi PC y procesador de voz RX/TX |
| 🛰️ **Satélites y QO-100** | Descarga en vivo CelesTrak OMM, radar polar con brújula compensada por rotación de pantalla, arco AOS–TCA–LOS y aviso de eclipse AO-91 | Doppler automático por CAT a 1 Hz (bloqueado en TX semidúplex), desplazamiento QO-100 LNB/transverter, rotor `rotctld` (`:4533`) / GS-232B y registro rápido LoTW |
| 📻 **Packet · APRS · FreeDV** | Demodulador Bell 202 AFSK + AX.25, servidor KISS TCP (`:8001`), OFDM acústico y barrido **NanoVNA** por USB-OTG (ROE y carta de Smith) | Balizas APRS, tramas KISS, ráfagas OFDM nativas C++20 y análisis de antenas |
| 📒 **Logbook · Portable · QSL** | Base de datos Room WAL, entrada rápida **WinURECon / FLE** con apilado de indicativos y **mapa cartográfico real OpenStreetMap / OpenTopoMap** (más radar offline sin cobertura) en **«¿Qué hay cerca de mí?»** (POTA, SOTA, LLOTA, DME, DVGE, DCE, DEFE, FEA, URE, FEDI-EA y repetidores FM/DMR) | Exportación ADIF 3.1.4, Cabrillo 3.0, EDI, SOTA CSV, QDURE y KML; sincronización cifrada con Android Keystore (`QRZ`, `eQSL`, `ClubLog`, `Wavelog`, `QSOnet.es / Webhook ADIF`, `HRDLog`, `LoTW`); diseñador WYSIWYG de QSL (`140×90 mm`, pliegos A4 `2×2`, etiquetas europeas A4 con QR y bureau IARU/URE) |

<details>
<summary><b>Ver las 7 pieles de consola y los 3 S-Meter</b></summary>

<br>

- **Pieles de fabricante:** `Icom IC-7300 / IC-7610`, `Yaesu FTX-1 / FTDX10` (cascada 3D-DSS), `Kenwood TS-890 / TS-990` (cascada esmeralda-oro).
- **Pieles de campo:** `AMOLED`, `Claro`, `Sol Alto Contraste` y `Rojo Nocturno`.
- **Estilos de S-Meter:** Barra segmentada Icom (20 segmentos), arco analógico Yaesu con aguja luminosa y doble pista de laboratorio Kenwood.

</details>

---

## 🔎 ¿Sirve para mi radio?

| Transceptor / Interfaz | Conexión | Estado |
| :--- | :--- | :--- |
| ✅ **Icom IC-7300 (MK1 y MK2)** | USB único CP2102 (`115.2k` o Turbo hasta `921.6k` en firmware mod) · MK2 también por red | CI-V completo, espectro `0x27`, Voice Keyer `0x28`, medidores y CW |
| ✅ **Icom IC-7100** | USB CP2105 Dual UART (Port 0 Enhanced, `0x88`) | CI-V completo HF/VHF/UHF, Voice Keyer `0x28` y medidores |
| ✅ **Icom IC-705 / IC-7610 / IC-9700** | USB nativo (`0x0C26`), Bluetooth SPP (IC-705) o red `wfview` UDP `:50001` | Perfiles separados (`0xA4`, `0x98`, `0xA2`), espectro `0x27` y satélite |
| ✅ **Yaesu modernos** (FTX-1, FT-710, FTDX10/101, FT-991A) | USB CP2105 Dual UART + audio USB | CAT ASCII completo, filtros, potencia, NB/NR, ATU y medidores |
| ✅ **Yaesu veteranos** (FT-891, FT-450D, FTDX1200/3000, FT-817/818/857/897) | Hub USB OTG con cable CAT + tarjeta de sonido USB o Jack aparte | Selecciona primero tu perfil Yaesu y la topología **Hub + Tarjeta Aparte** |
| ✅ **mcHF / UHSDR / Fénix** | USB compuesto STM32 (`0483:5732`) | Protege el códec UAC1 (no reinicia USB) y aplica espaciado CAT de 30 ms |
| ✅ **Kenwood TS-590/890/990 · QMX · Elecraft · Xiegu** | USB-Serie (FTDI, CH340, CH9102, CP210x) | Perfiles separados (`TX1;` para Kenwood, `TX;` para QMX/Elecraft) |
| ✅ **Cualquier equipo vía red o sin CAT** | Hamlib `rigctld` TCP (`:4532`), splitter Jack TRRS 3,5 mm o micrófono/altavoz (VOX / SWL) | Sin necesidad de root |

---

## 🖥️ Consola SDR y puente PC (IC-7300 MK1 por Wi-Fi)

La **IC-7300 MK1** no tiene puerto Ethernet, así que para manejarla en remoto por Wi-Fi/LAN desde el sofá o la tablet el repositorio incluye un puente ligero en Python (GPLv3): [`bridge-server/omnishack_rig_bridge.py`](bridge-server/omnishack_rig_bridge.py).

- Fija `DTR = False` y `RTS = False` **antes** de abrir el puerto serie (evita pulsos involuntarios de TX).
- Reensambla en el PC los 11 subpaquetes CI-V `0x27 0x00` (475 bins) y envía tramas UDP compactas de 498 bytes al puerto `:50010` de OmniShack.
- Admite velocidades estándar (`115200 bps`) y velocidades Turbo (`230400 / 460800 / 921600 bps`) para firmwares modificados.

```bash
pip install pyserial
python bridge-server/omnishack_rig_bridge.py --port COM4 --baud 115200 --civ 0x94 --android-ip 192.168.1.50 --udp-port 50010
```

---

## 🚀 Instalar

1. **Descarga el APK** [`OmniShack-v1.1.2-android-universal.apk`](https://github.com/EA2OY/OmniShack/releases/tag/v1.1.2) (válido para móviles y tablets `arm64-v8a` y `armeabi-v7a` desde Android 8.0 hasta Android 17).
2. **Instálalo** en tu Android (permite instalar desde origen desconocido cuando el sistema lo pida).
3. **Concede el permiso de micrófono/audio** (necesario para que Android entregue el audio de la tarjeta USB o del jack al motor Oboe) y, si operas en segundo plano, configura la batería de OmniShack en **Sin restricciones**.

---

## 🧭 Primeros pasos

1. **Completa el asistente inicial** con tu indicativo y locator Maidenhead (se guardan de forma persistente). Si no tienes la emisora enchufada todavía, elige **Modo simulador** para probar cascada, FT8, Auto-QSO y Logbook al momento.
2. **En Radio/Audio selecciona primero el perfil de tu emisora** (especialmente en Yaesu con chip CP2105/CP2102) y luego pulsa sobre tu puerto USB-Serial o Bluetooth para conectar.
3. **Elige la entrada RX y salida TX** (emisora USB integrada, tarjeta USB aparte en un hub o splitter Jack TRRS) y abre **Doctor** para comprobar los 3 puntos clave antes de transmitir: reloj UTC (`< 0,4 s` en FT8), nivel de audio sin recorte y modo `USB / DATA-U`.
4. **En tablets con teclado físico** (como la Honor MagicPad 4): `F1`–`F8` disparan las memorias del Voice Keyer y `ESC` corta la transmisión al instante.

<details>
<summary><b>Problemas típicos</b></summary>

<br>

| Qué pasa | Qué hacer |
| :--- | :--- |
| **Veo señales en la cascada pero 0 decodificaciones** | Comprueba el LED **C** (reloj UTC) en Doctor y pulsa *Sync NTP/GNSS*. Verifica que la radio esté en **USB / DATA-U** (también en 40 m y 80 m) con filtro de 2,8–3,0 kHz y NB/NR apagados. |
| **La cascada aparece negra (`-90 dBFS`)** | En **Radio/Audio** elige explícitamente el dispositivo `[USB]` o `[Jack/TRRS]` en Entrada RX. En mcHF revisa `Audio > USB Output = Audio`; en Icom revisa `ACC/USB Output Select = AF`. |
| **El USB se desconecta o la pantalla falla al transmitir** | Retorno de RF (RFI). Pulsa **Volumen Abajo** para cortar TX de inmediato, coloca ferritas Mix 31/43 en ambos extremos del cable USB y usa un hub con alimentación externa PD/5V. |
| **Mi Yaesu no responde por USB** | Selecciona primero tu modelo Yaesu en **Radio/Audio** antes de pulsar *Conectar* en el puerto CP2105, y comprueba en la radio `CAT RATE = 38400` y `DATA MOD SOURCE = REAR/USB`. |

</details>

---

## 🛡️ Seguridad RF y arquitectura

- **Parada de emergencia física:** la tecla **Volumen Abajo** (y `ESC` en teclado físico) corta el PTT y vacía Oboe TX de inmediato desde cualquier pantalla, incluso si la RFI bloquea el panel táctil.
- **Puertos serie seguros:** `DTR = false` y `RTS = false` al abrir cualquier puerto USB-Serial o el puente Python. En dispositivos USB compuestos (`mcHF 0483:5732`, `IC-705`, `QMX`) solo se reclaman interfaces serie CDC sin reiniciar el bus USB.
- **Protección de transmisión:** temporizador **TOT** por software, limpieza `NonCancellable` del PTT y audio TX, y foco de audio exclusivo (`AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE`) para que notificaciones del móvil no salgan al aire.
- **Motor nativo en 4 librerías C++20 aisladas:** `libomnishack_audio.so` (Oboe RX/TX independientes sin `mutex`/`malloc`/JNI en callbacks `SCHED_FIFO`), `libomnishack_dsp.so` (PFFFT NEON + FIR Blackman), `libmodem_ft.so` (`ft8_lib`) y `libmodem_advanced.so` (FT2, OFDM, LPC-8), todas verificadas con alineación ELF de **16 KB (`0x4000`)**.

---

## 🛠️ Compilar desde el código fuente

Requisitos: **JDK 17**, **Android SDK (API 35)** y **Android NDK `27.3.13750724`** con CMake 3.31+.

```bash
git clone https://github.com/EA2OY/OmniShack.git
cd OmniShack
./gradlew :core:core-awards:test testDebugUnitTest assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk`.

---

## 📚 Documentación técnica

- [Arquitectura multi-módulo (22 módulos)](docs/ARCHITECTURE.md)
- [Decisiones de diseño (ADR-001 a ADR-011)](docs/DECISIONS-ADR.md)
- [Especificación de hardware USB, CAT y audio Oboe](docs/HARDWARE-AND-AUDIO-SPEC.md)
- [Auditoría pre-lanzamiento y correcciones (`v1.1.1`)](docs/CARBON-PRERELEASE-AUDIT.md)
- [Registro de hitos y pruebas](docs/PROGRESS.md)
- [Avisos y licencias de terceros](THIRD_PARTY_NOTICES.md)

---

## ⚖️ Licencia y créditos

Código publicado bajo licencia **[GNU General Public License v3.0 o posterior (`GPL-3.0-or-later`)](LICENSE)**, sin garantía.

Incluye componentes de software libre con licencias compatibles (detalle completo en [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)): **Oboe** (Apache-2.0), **PFFFT** (BSD), **ft8_lib** (MIT), **usb-serial-for-android** (MIT), **ZXing** (Apache-2.0) y **BouncyCastle** (MIT).

---

## 🌍 English

**OmniShack** is an open-source (`GPL-3.0-or-later`) all-in-one Android amateur radio suite built for phones and large tablets (Android 8.0–17, 16 KB ELF page-aligned C++20 NDK libraries, no root required).

- **Digital modes:** FT8, FT4, native FT2 (3.8 s 4-FSK), WSPR + band hopper, JS8Call (multi-frame & live 8-FSK RX), BPSK31/63/125, RTTY, CW, MFSK16, Olivia 8/250, MT63-1KL, Feld-Hell, SSTV (Auto-VIS, ISS PD120, gallery photo TX), APRS Bell 202 + KISS TCP `:8001`, acoustic OFDM and USB-OTG NanoVNA sweep.
- **SDR Remote Console & Skins:** Real-time Icom CI-V `0x27` RF spectrum (475 bins → 1024 px Catmull-Rom touch-to-tune), optional Python USB-to-Wi-Fi bridge ([`bridge-server/omnishack_rig_bridge.py`](bridge-server/omnishack_rig_bridge.py)) for IC-7300 MK1, 7 switchable skins (Icom, Yaesu FTX-1/FTDX10, Kenwood TS-890/990, AMOLED, Light, Sun Contrast, Red Night) and 3 S-Meter styles.
- **Transceiver & Audio support:** Icom (`IC-7300 MK1/MK2`, `IC-705`, `IC-7100`, `IC-7610`, `IC-9700`), modern & classic Yaesu (`FTX-1`, `FT-710`, `FTDX10/101`, `FT-991A`, `FT-891`, `FT-817/818/857/897`), Kenwood, QMX, Elecraft, mcHF/UHSDR (`0483:5732`), Hamlib `rigctld`, Bluetooth SPP and `wfview` UDP. Dual independent 48 kHz Oboe streams for integrated USB audio, USB hubs with separate soundcards, or TRRS jack splitters.
- **Field & Shack tools:** Hybrid Voice Keyer (Icom CI-V `0x28` or 48 kHz WAV), satellite tracker with live CelesTrak OMM + auto-Doppler CAT + `rotctld` + QO-100 offsets, Room WAL logbook (ADIF, Cabrillo, EDI, SOTA, KML, encrypted cloud sync), offline POTA/SOTA/LLOTA/DME tactical map and WYSIWYG QSL card/label PDF designer.

Download the universal APK from [Releases (`v1.1.2`)](https://github.com/EA2OY/OmniShack/releases/tag/v1.1.2).

<div align="center">

**73 de EA2OY**

</div>
