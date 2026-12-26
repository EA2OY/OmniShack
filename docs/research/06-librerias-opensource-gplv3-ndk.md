# 06 — Librerías y Repositorios Open-Source Reutilizables en Android (Kotlin + C++/NDK) bajo GPLv3 (24 Recursos Verificados)

> **Auditoría de licencias verificada:**
> - **✅ Compatibles con GPLv3:** `0BSD`, `MIT`, `BSD-2/3-Clause`, `ISC`, `Apache-2.0`, `LGPL-2.1-or-later`, `GPL-2.0-or-later`, `GPL-3.0`.
> - **✅ Corrección verificada sobre `wb2osz/direwolf`:** Tras revisar directamente las cabeceras de licencia del repositorio, `direwolf` es **`GPL-2.0-or-later`** (*"either version 2 of the License, or (at your option) any later version"*), por lo que **SÍ es legalmente compatible con GPLv3**.
> - **⚠️ Evitar enlazar en binario GPLv3:** `ge0rg/aprsdroid` (`GPL-2.0-only` en varios módulos) y `tqsllib` (`TrustedQSL License` con restricciones de marca ARRL — preferir firma nativa Kotlin GPLv3 estilo `TaffyQSL`).

---

## Matriz Técnica de Decisión (24 Librerías y Datasets)

| # | Librería / Repo | URL exacta | Bloque | Licencia | Compatible GPLv3 | Lenguaje / Dificultad Android | Uso recomendado |
|---|---|---|---|---|---|---|---|
| 1 | **`kgoba/ft8_lib`** | `https://github.com/kgoba/ft8_lib` | DSP | MIT | ✅ Sí | C99 / **Baja** | **Prioridad 1:** Motor base FT8/FT4 (CMake NDK directo) |
| 2 | **`WSJTX/wsjtx`** (+ `Decodium` / `wsjt-x_improved`) | `https://github.com/WSJTX/wsjtx` · `iu8lmc/Decodium-4.0-Core-Shannon` | DSP | GPL-3.0 | ✅ Sí | Fortran + C++ / **Muy Alta** | Referencia algorítmica para portar **FT2** y multipasada a C++ (NDK no trae `gfortran`) |
| 3 | **`w1hkj/fldigi`** (+ `VK2ETA/AndFlmsg`) | `https://github.com/w1hkj/fldigi` · `github.com/VK2ETA/AndFlmsg` | DSP | GPL-3.0 | ✅ Sí | C++ / **Media** | **Prioridad 1:** PSK31/63/125, RTTY, Olivia, Contestia, MFSK, THOR, DominoEX, MT63, CW, Hell, RSID |
| 4 | **`xdsopl/robot36`** | `https://github.com/xdsopl/robot36` | DSP | **0BSD** | ✅ Sí | C++ + Android / **Baja** | **Prioridad 1:** SSTV RX nativo Android (Robot/Martin/Scottie/PD ISS) |
| 5 | **`olgamiller/SSTVEncoder2`** | `https://github.com/olgamiller/SSTVEncoder2` | DSP | Apache-2.0 | ✅ Sí | Java/Android / **Baja** | **Prioridad 1:** SSTV TX nativo Android (complemento perfecto de Robot36) |
| 6 | **`aicodix/dsp` + `modem` + `rattlegram` + `ribbit`** | `https://github.com/aicodix/dsp` · `aicodix/rattlegram` · `OpenResearchInstitute/ribbit` | DSP | **0BSD** / GPL-3.0 | ✅ Sí | C++17 header-only / **Baja** | **Prioridad 1:** Bloques DSP ultra-limpios (FIR/IIR/Hilbert/FEC) + mensajería COFDM/ROBUSTO |
| 7 | **`ON4QZ/QSSTV`** (+ `nledevil/easypal-next`) | `https://github.com/ON4QZ/QSSTV` · `github.com/nledevil/easypal-next` | DSP | GPL-3.0 | ✅ Sí | C++ / **Media-Alta** | Referencia/extracción para **HAMDRM (Digital SSTV)** y TX SSTV avanzado |
| 8 | **`windytan/slowrx`** | `https://github.com/windytan/slowrx` | DSP | ISC | ✅ Sí | C / **Media** | Opcional: algoritmos de sincronización y corrección de *slant* SSTV |
| 9 | **`wb2osz/direwolf`** | `https://github.com/wb2osz/direwolf` | DSP | **GPL-2.0-or-later** | ✅ Sí | C (CMake) / **Media** | **Prioridad 2:** Motor APRS/AX.25 300-1200/FX.25/IL2P (alternativa ligera RX: `EliasOenal/multimon-ng`, GPL-2.0+) |
| 10 | **`drowe67/codec2` + `radae`** | `https://github.com/drowe67/codec2` · `github.com/drowe67/radae` | DSP | LGPL-2.1 / BSD-2 | ✅ Sí | C99 (CMake) / **Baja-Media** | **Prioridad 2:** Voz digital HF **FreeDV** y **RADEV1/V2** neuronal |
| 11 | **`jgaeddert/liquid-dsp`** | `https://github.com/jgaeddert/liquid-dsp` | DSP | MIT | ✅ Sí | C99 (CMake) / **Baja-Media** | **Prioridad 1:** Resamplers arbitrarios (48→12/8 kHz), filtros, AGC, PLL/NCO |
| 12 | **`quiet/quiet`** | `https://github.com/quiet/quiet` | DSP | BSD-3 | ✅ Sí | C / **Media** | Opcional (superado hoy por `aicodix/modem`) |
| 13 | **`JS8Call-improved/Android-port`** | `https://github.com/JS8Call-improved/Android-port` | DSP | GPL-3.0 | ✅ Sí | C++ JNI + Kotlin / **Baja-Media** | **Prioridad 1:** Motor `js8core` ya portado a Android NDK (evita el problema Fortran) |
| 14 | **`Hamlib/Hamlib`** | `https://github.com/Hamlib/Hamlib` | CAT | LGPL-2.1+ / GPL-2+ | ✅ Sí | C (CMake NDK) / **Media-Alta** | **Prioridad 1:** >250 emisoras + `rigctld`; conectar en Android vía puente socket/fd con `usb-serial-for-android` |
| 15 | **`mik3y/usb-serial-for-android`** | `https://github.com/mik3y/usb-serial-for-android` | USB | MIT | ✅ Sí | Java/Kotlin / **Muy Baja** | **Prioridad 1:** CP210x (incl. CP2105), FTDI, CH340, CDC-ACM + RTS/DTR sin root |
| 16 | **`google/oboe`** | `https://github.com/google/oboe` | Audio | Apache-2.0 | ✅ Sí | C++ Prefab/CMake / **Baja** | **Prioridad 1:** AAudio/OpenSL ES baja latencia, `setDeviceId()`, `Unprocessed`, timestamps monotónicos |
| 17 | **`marton78/pffft`** | `https://github.com/marton78/pffft` | FFT | BSD-like | ✅ Sí | C + ARM NEON / **Muy Baja** | **Prioridad 1:** FFT `float32` acelerada con NEON para waterfall 60 FPS y DSP |
| 18 | **`mborgerding/kissfft`** / **`FFTW/fftw3`** | `github.com/mborgerding/kissfft` · `github.com/FFTW/fftw3` | FFT | BSD-3 / GPL-2.0+ | ✅ Sí | C / **Muy Baja - Media** | KissFFT (ya en `ft8_lib`); FFTW3 solo si se porta código que exija API `fftw3f` |
| 19 | **`sophiel-meow/TaffyQSL`** | `https://github.com/sophiel-meow/TaffyQSL` | LoTW | **GPL-3.0** | ✅ Sí | Kotlin (Android Keystore) / **Baja-Media** | **Prioridad 1:** Firma `.tq8` LoTW nativa en Android sin arrastrar `tqsllib` ni OpenSSL C++ |
| 20 | **`TrustedQSL` (`tqsllib`)** | `sourceforge.net/projects/trustedqsl/` | LoTW | TrustedQSL (custom) | ⚠️ Revisar | C++ (OpenSSL/LMDB) / **Alta** | Evitar en Android; usar `TaffyQSL` + puente Wavelog |
| 21 | **`MarSik/adif`** | `https://github.com/MarSik/adif` | ADIF | Apache-2.0 | ✅ Sí | Java/Kotlin / **Muy Baja** | **Prioridad 1:** Base parser/escritor ADIF 3.1 con *quirks mode* (extender a 3.1.4+) |
| 22 | **`ea4k/klog`** | `https://github.com/ea4k/klog` | Log | GPL-3.0 | ✅ Sí | C++/Qt (port a Kotlin) / **Media** | Reglas estrictas ADIF 3.1, DXCC/WAZ/WAS, satélites y validación |
| 23 | **`ham2k/ham-js-libs`** | `https://github.com/ham2k/ham-js-libs` | Log | MIT | ✅ Sí | TS (port reglas a Kotlin) / **Baja-Media** | **Prioridad 1:** Resolución de indicativos compuestos (`/P`, `/M`, `EA2/K1ABC`) con batería de tests |
| 24 | **Datasets Offline Comunitarios** | `country-files.com` (`cty.dat`), `pota.app/all_parks_ext.csv`, `sotadata.org.uk/summitslist.csv`, `lotw.arrl.org/lotw-user-activity.csv`, `supercheckpartial.com` (`master.scp`), `hamdb.org`, DME/VGE URE | Datos | Abierto (atribución) | ✅ Sí (descarga en runtime) | CSV/Texto → Room FTS5 / **Muy Baja** | **Prioridad 1:** Descarga/actualización in-app a SQLite/Room FTS5 para lookup 100% offline en campo |

---

## Notas Clave de Compilación Android NDK (Windows + Android Studio)

1. **Requisitos locales pendientes:** En este equipo ya están instalados **Android Studio** y **Android SDK (API 34, 35, 37)**; cuando arranquemos la fase de código solo habrá que instalar **NDK (LTS, ej. r27)** y **CMake** vía `sdkmanager`.
2. **Puente Hamlib en Android sin root:** Compilar `libhamlib` con `android.toolchain.cmake` (`ANDROID_PLATFORM >= android-26`) y alimentar el transporte serie desde Kotlin (`usb-serial-for-android`) mediante un puente socket local o `UsbDeviceConnection.getFileDescriptor()` / backend transporte en espacio de usuario.
3. **Resolución del obstáculo Fortran (WSJT-X / JS8Call):** Como Android NDK solo trae Clang/LLVM (sin `gfortran`), el camino sólido y mantenible es:
   - **FT8 / FT4 / FT2:** `kgoba/ft8_lib` (C99) ampliado en C++ con el framing/sincro FT2 (3,8 s) y mejoras multipasada.
   - **JS8:** `JS8Call-improved/Android-port` (`js8core` en C++ puro, ya sin dependencia Fortran en NDK).
   - **PSK / RTTY / Olivia / MFSK / THOR / CW / Hell:** Módems C++ de `fldigi` / `AndFlmsg`.
   - **SSTV:** `xdsopl/robot36` (C++ 0BSD) + `SSTVEncoder2` (Apache-2.0) + HAMDRM de `QSSTV`/`easypal-next`.
   - **Voz digital HF:** `codec2` + `radae` (C99 CMake directo).
   - **Packet / Winlink:** `direwolf` / `QtSoundModem` + `ardopcf` (C/C++ CMake directo).
