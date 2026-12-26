<p align="center">
  <img src="docs/omnishack-icon-512.png" width="140" alt="OmniShack Icon" />
</p>

# OmniShack (`org.ea2oy.omnishack`)

**Suite multimodo digital, consola remota SDR, control CAT, gestor de satélites, libro de guardia y generador QSL para Android.**  
Licencia: **GNU General Public License v3.0 o posterior (`GPL-3.0-or-later`)** · Desarrollado por **EA2OY**.

---

## Capacidades Principales (`v1.1.1`)

- **Modos de Señal Débil (C++20 NDK nativo):** FT8, FT4, FT2 (3,8 s 4-FSK nativo), WSPR (con salto de bandas) y SOTAmat off-grid. Secuenciador automático con `Hold TX`, `QSO Lock`, `Wait & Pounce`, cola de pile-up y emisión UDP WSJT-X (`:2237`).
- **Modos Conversacionales, Imagen y Paquetes:** JS8Call (multitrama y heartbeat), PSK31/63/125, RTTY 45,45, CW, MFSK16, Olivia 8/250, MT63-1KL, Feld-Hell, SSTV (Auto-VIS, RX en vivo, Slant, envío de foto de galería y carta de ajuste), APRS Bell 202 + servidor KISS TCP `:8001` y FreeDV / OFDM acústico + NanoVNA USB-OTG.
- **Consola Remota SDR y Pieles de Fabricante:**
  - Espectro RF en tiempo real por CI-V `0x27 0x00` (475 bins reconstruidos a 1024 columnas mediante interpolación cúbica Catmull-Rom y sintonía táctil).
  - Puente PC opcional [`bridge-server/omnishack_rig_bridge.py`](bridge-server/omnishack_rig_bridge.py) (GPLv3) para conectar IC-7300 MK1 / IC-7100 por Wi-Fi/LAN sin cuello de botella USB, con `DTR=False / RTS=False` antes de abrir el puerto serie.
  - 7 pieles intercambiables: **Icom IC-7300/7610**, **Yaesu FTX-1/FTDX10**, **Kenwood TS-890/990**, **AMOLED**, **Claro**, **Sol Alto Contraste** y **Rojo Nocturno**, más 3 estilos de S-Meter (Barra Icom, Arco Analógico Yaesu, Laboratorio Kenwood).
  - Procesador DSP de voz RX/TX a 48 kHz (puerta de ruido, paso banda vocal, realce de presencia 2 kHz y limitador -1 dBFS).
- **Compatibilidad de Transceptores y Audio Universal:**
  - **Icom:** IC-7300 MK1/MK2 (con soporte de baudios Turbo hasta 921,6k para firmware modificado), IC-705, IC-7100 (CP2105 Dual UART), IC-7610/IC-7110 (`0x98`) e IC-9700 (`0xA2`).
  - **Yaesu modernos y veteranos:** FTX-1, FT-710, FTDX10/101, FT-991A, FT-891, FTDX3000/1200, FT-450D y serie binaria de 5 bytes FT-817/818/857/897.
  - **Kenwood / QRP / SDR / Red:** TS-590/890/990, QRP Labs QMX, Elecraft KX2/KX3, mcHF / UHSDR / Fénix (`0483:5732` USB compuesto seguro), Hamlib `rigctld` TCP (`:4532`), Bluetooth Classic SPP y `wfview` UDP (`:50001`).
  - **Audio Oboe 48 kHz dual-stream independiente:** Emisora USB integrada, Hub USB-C con tarjeta de sonido aparte, splitter Jack TRRS 3,5 mm o micrófono/altavoz interno.
- **Voice Keyer (DVK) Híbrido:** 4 bancos × 8 memorias (`RUN`, `S&P`, `POTA/SOTA`, `Personalizado`), disparo nativo Icom CI-V `0x28` o WAV Oboe 48 kHz con grabación en vivo, Auto-CQ y aborto inmediato (`< 15 ms`).
- **Satélites Amateur y QO-100:** Descarga en vivo CelesTrak OMM, radar polar con brújula física compensada por rotación de pantalla, Doppler automático por CAT a 1 Hz con bloqueo en TX semidúplex, control de rotor `rotctld` (`:4533`) / GS-232B, aviso de eclipse AO-91 y registro rápido LoTW.
- **Logbook, Portables España y QSL Manager:**
  - Base de datos Room WAL, entrada rápida WinURECon / FLE con apilado de indicativos, exportación ADIF 3.1.4, Cabrillo 3.0, EDI REG1TEST, SOTA CSV v2, QDURE y KML.
  - Sincronización en la nube cifrada con Android Keystore (`QRZ`, `eQSL`, `ClubLog`, `Wavelog`, `HRDLog`, `LoTW`).
  - Catálogo portable offline y mapa táctico **"¿Qué hay cerca de mí?"** (POTA, SOTA, LLOTA, DME, DVGE, DCE, DEFE, FEA, URE, FEDI-EA y repetidores FM/DMR con sintonía CAT en 1 toque).
  - Diseñador WYSIWYG de tarjetas QSL (`140×90 mm`, pliegos A4 `2×2`, etiquetas europeas A4 con selector interactivo y códigos QR vectoriales ZXing) + clasificación de bureau IARU/URE.

---

## Seguridad RF y Rendimiento Android

- `DTR = false` y `RTS = false` en la apertura de cualquier puerto serie USB o puente Python.
- Tecla física **Volumen Abajo** y tecla **ESC** configuradas como **PTT OFF inmediato** en todas las pantallas.
- Temporizador **TOT** por software y limpieza `NonCancellable` del stream Oboe TX y PTT CAT.
- 4 librerías nativas C++20 aisladas (`libomnishack_audio.so`, `libomnishack_dsp.so`, `libmodem_ft.so`, `libmodem_advanced.so`) con alineación ELF de **16 KB (`0x4000`)** verificada para Android 15, 16 y 17 (`minSdk 26` — Android 8.0+).
- Diseño adaptable para teléfonos veteranos (`320–360 dp`), tablets medianas (`600–839 dp`) y tablets de gran formato (probado en **POCO F6** y **Honor MagicPad 4** `3000×1920`).

---

## Compilación desde Código Fuente

Requisitos: JDK 17, Android SDK (API 35) y Android NDK r27+.

```bash
./gradlew :core:core-awards:test testDebugUnitTest assembleDebug
```

El APK compilado se genera en `app/build/outputs/apk/debug/app-debug.apk` y también está disponible en la sección **Releases** de este repositorio.

---

## Documentación Técnica

- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md)
- [`docs/DECISIONS-ADR.md`](docs/DECISIONS-ADR.md)
- [`docs/HARDWARE-AND-AUDIO-SPEC.md`](docs/HARDWARE-AND-AUDIO-SPEC.md)
- [`docs/CARBON-PRERELEASE-AUDIT.md`](docs/CARBON-PRERELEASE-AUDIT.md)
- [`docs/PROGRESS.md`](docs/PROGRESS.md)
- [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)
