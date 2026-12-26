# Third-Party Notices & Open-Source Attributions — OmniShack

**OmniShack** (`org.ea2oy.omnishack`) is licensed under the **GNU General Public License v3.0 or later (`GPL-3.0-or-later`)**.

All third-party libraries incorporated or linked in this project are audited for strict compatibility with `GPL-3.0-or-later`.

---

## Incorporated / Linked Open-Source Components

| Component | Upstream Repository | License (SPDX) | Role in OmniShack |
| :--- | :--- | :--- | :--- |
| **AndroidX / Jetpack Compose / Room / WorkManager** | `https://android.googlesource.com/` | `Apache-2.0` | UI Material 3 Adaptive, SQLite WAL persistence, background sync |
| **Kotlin & Kotlinx Coroutines / Serialization** | `https://github.com/JetBrains/kotlin` | `Apache-2.0` | Core language, structured concurrency, JSON serialization |
| **Google Oboe** | `https://github.com/google/oboe` | `Apache-2.0` | Low-latency C++ Android audio (AAudio / OpenSL ES) |
| **usb-serial-for-android** | `https://github.com/mik3y/usb-serial-for-android` | `MIT` | Rootless Android USB-Serial drivers (CP210x/CP2105, FTDI, CH340, CDC-ACM) |
| **PFFFT** (Julien Pommier / marton78) | `https://github.com/marton78/pffft` | `BSD-like (FFTPACKv5)` | SIMD ARM NEON real/complex FFT for waterfall & DSP |
| **ft8_lib** (Karlis Goba, YL3JG) | `https://github.com/kgoba/ft8_lib` | `MIT` | Lightweight C99 FT8 / FT4 codec & LDPC/CRC/Costas baseline |
| **KissFFT** (Mark Borgerding, via `ft8_lib`) | `https://github.com/mborgerding/kissfft` | `BSD-3-Clause` | Compact FFT used internally by `ft8_lib` |
| **ham2k/lib-callsigns** (rules ported to Kotlin) | `https://github.com/ham2k/ham-js-libs` | `MIT` | Compound amateur callsign parsing & prefix rules |
| **Big CTY (`cty.dat`)** (Jim Reisert, AD1C) | `https://www.country-files.com/` | Open Amateur Dataset (with attribution) | Offline DXCC / CQ / ITU prefix lookup database |
| **OkHttp** (Square) | `https://github.com/square/okhttp` | `Apache-2.0` | HTTP client for QRZ, eQSL, Club Log, Wavelog, HRDLog & LoTW sync |
| **BouncyCastle (`bcpkix-jdk18on`)** | `https://github.com/bcgit/bc-java` | `MIT` | Legacy TQSL `.p12` PKCS#12 decoding & LoTW `.tq8` signing |
| **ZXing Core** | `https://github.com/zxing/zxing` | `Apache-2.0` | Vector QR code generation for QSL cards & labels |

*(Updated automatically whenever a new dependency or vendored library is added.)*
