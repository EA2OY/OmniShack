# 01 — Aplicaciones Móviles (Android e iOS) de Modos Digitales y Radioafición (30 Apps Verificadas)

> **Criterio legal GPLv3:**
> - **Compatible:** `0BSD`, `MIT`, `Apache-2.0` (compatible hacia GPLv3), `LGPL-2.1`, `GPL-2.0-or-later`, `GPL-3.0`.
> - **Incompatible / No copiar código:** Propietarias, *All Rights Reserved*, `GPL-2.0-only`, o repositorios GitHub **sin archivo `LICENSE` explícito en raíz**.

---

## Tabla Resumen Comparativa

| # | App | Plataforma(s) | URL oficial / GitHub | Licencia exacta | Compatible GPLv3 | Modos / rol principal |
|---|---|---|---|---|---|---|
| 1 | **FT8CN** | Android | `https://github.com/N0BOY/FT8CN` | MIT | **Sí** | FT8 (RX/TX), CAT USB/BT |
| 2 | **FT8TW** | Android | `https://github.com/danleetw/FT8TW` | Sin `LICENSE` en raíz (fork de FT8CN MIT) | **No / Ambiguo** | FT8, FT4, JS8, WSPR; SOTA/POTA + GPS |
| 3 | **FT8AF** | Android | `https://github.com/patrickrb/FT8AF` · `https://ft8af.app` | MIT | **Sí** | FT8, FT4, FT2; auto-QSO, POTA |
| 4 | **qFT8** | Android, iOS, Desktop | `https://github.com/lquesada/qFT8` · `https://qft8.com` | Propietaria / Freeware | **No** | FT8, FT4, JS8, WSPR, CW, RTTY, SSTV + RTL-SDR |
| 5 | **PocketHF** | Android | `https://github.com/BubsGarage/PocketHF` | Sin `LICENSE` en raíz | **No / Verificar** | FT8, FT4, JS8, CW, RTTY, PSK31 + POTA |
| 6 | **HAMQ** | iOS, iPadOS, macOS (y Android) | `https://hamq.net` | Propietaria / Pago (~$3.99) | **No** | FT8 consola horizontal, SSTV, satélites, log LoTW |
| 7 | **FT Ham** | iOS | `https://ftham.turrion.dev/` | Propietaria / Freemium | **No** | FT8, FT4, mapa, ADIF, sync Premium |
| 8 | **SimpleFT8** | iOS, macOS | Apple App Store | Propietaria / Freemium | **No** | FT8, FT4, waterfall táctil |
| 9 | **iFTx** | iOS, iPadOS | `https://iftx.ch` | Propietaria / Pago (~$1.99) | **No** | FT8, FT4 ultraligero (acústico/VOX o cable) |
| 10 | **FT8RX** | Android | `https://ft8rx.github.io` | Propietaria / Pago (~$2.99) | **No** | FT8 solo RX con ajuste manual de DT |
| 11 | **JS8Android** / **JS8-Tactical** | Android | `https://github.com/JS8Call-improved/Android-port` · `https://github.com/s2underground/JS8-Tactical` | GPL-3.0 | **Sí** | JS8 completo (`js8core` C++ + JNI + Material 3) |
| 12 | **js8-firefly** | iOS, iPadOS, macOS | `https://github.com/NR5P/js8-firefly` | GPL-3.0 | **Sí** | JS8 (5 velocidades), CAT BLE UART / `rigctld` |
| 13 | **DroidPSK** | Android | Google Play (Wolphi LLC) | Propietaria / Pago | **No** | BPSK31, BPSK63, macros, captura táctil |
| 14 | **DroidRTTY** | Android | Google Play (Wolphi LLC) | Propietaria / Pago | **No** | RTTY amateur y meteo (DWD) |
| 15 | **DroidSSTV** | Android | Google Play (Wolphi LLC) | Propietaria / Pago | **No** | SSTV RX/TX con plantillas y cámara |
| 16 | **Robot36** | Android | `https://github.com/xdsopl/robot36` | 0BSD | **Sí** | SSTV solo RX (Robot, Martin, Scottie, PD/ISS) |
| 17 | **SSTV Encoder** (`SSTVEncoder2`) | Android | `https://github.com/olgamiller/SSTVEncoder2` | Apache-2.0 | **Sí** | SSTV solo TX (fotos + texto + export WAV) |
| 18 | **AndFlmsg** | Android | `https://github.com/VK2ETA/AndFlmsg` | GPL-3.0 | **Sí** | Módems Fldigi C++ (MT-63, Olivia, MFSK, THOR, PSK, RSID) + Flmsg |
| 19 | **TIVAR** | Android | SourceForge (`fldigi/AndFlmsg/TIVAR`) | GNU GPL (verificar versión) | **Verificar** | Solo RX modos Fldigi + RSID |
| 20 | **WoAD** | Android | `https://woad.sumusltd.com/` | Propietaria / Freeware | **No** | Winlink (Telnet, Packet AX.25, KISS BT/BLE, ARDOP, puente VARA) |
| 21 | **RadioMail** | iOS, iPadOS, macOS | `https://radiomail.app/` | Propietaria / Pago | **No** | Winlink + APRS con UX móvil sobresaliente |
| 22 | **APRSdroid** | Android | `https://github.com/ge0rg/aprsdroid` | GPL-2.0 (revisar `-only`) | **Precaución** | APRS (AFSK audio, KISS BT/USB/TCP, APRS-IS) |
| 23 | **Morse Expert** | Android | Google Play (VE3NEA) | Propietaria / Freemium | **No** | CW solo RX (motor derivado de CW Skimmer) |
| 24 | **Rattlegram** | Android, CLI | `https://github.com/aicodix/rattlegram` | 0BSD | **Sí** | Mensajería UTF-8 ultrarrápida COFDM sobre audio |
| 25 | **Ribbit** | Web/PWA móvil | `https://github.com/OpenResearchInstitute/ribbit` | GPL-3.0 (módem 0BSD) | **Sí** | Mensajería digital EmComm VHF/UHF (ROBUSTO OFDM) |
| 26 | **PocketDigi** (2 proyectos) | Android (AD8NT) / WinCE (OK1IAK) | `https://github.com/SarahRoseLives/PocketDigi` · SourceForge | Sin `LICENSE` / GPL-2.0 | **No / Precaución** | Digipeater/iGate APRS KISS BT (AD8NT) / PSK-RTTY-CW (OK1IAK) |
| 27 | **Pocket RxTx** | Android | `https://www.yo3ggx.ro` | Propietaria / Freemium | **No** | Control CAT local/remoto por ficheros `.rig`, WebSDR, FT8 |
| 28 | **SDR++ Android** | Android, Desktop | `https://github.com/AlexandreRouma/SDRPlusPlus` | GPL-3.0 | **Sí** | Receptor SDR OpenGL USB-OTG y red (`SDR++ Server`) |
| 29 | **SDRangel Android** | Android, Desktop | `https://github.com/f4exb/sdrangel` | GPL-3.0 | **Sí** | Transceptor SDR RX/TX multimodo con plugins |
| 30 | **FreeDV RADE Android** | Android | `https://github.com/pepefrog1234/RADE_decode_Android` · `https://github.com/byf3332/FreeDV-RADEV1-Android` | LGPL-2.1 | **Sí** | Voz digital HF FreeDV RADE neuronal en Android |

---

## Ideas Clave a Adoptar y Anti-Patrones a Evitar

### Mejores ideas de diseño móvil extraídas
- **De FT8AF (MIT):** Ranking inteligente de llamadores (DXCC nuevo / Grid / SNR), *self-spotting* y subida POTA, conmutador de *deep decode* frente a ahorro de batería.
- **De FT8TW:** Sincronización horaria **GPS offline** para montaña/portable sin red.
- **De qFT8:** **Modo "bajo consumo / dispositivo lento"** que limita los FPS del waterfall (~30 FPS) y pausa mapas sin degradar el motor DSP; modo SWL con RTL-SDR OTG.
- **De SimpleFT8:** **Toque directo sobre el waterfall** para fijar la frecuencia TX sin abrir diálogos.
- **De HAMQ:** Consola FT8 pensada para **horizontal (landscape)** y entrada rápida de log.
- **De FT8RX:** Control manual en pantalla de **desplazamiento temporal (DT)** como red de seguridad.
- **De JS8Android / js8-firefly (GPL-3.0):** Arquitectura limpia `js8core` C++ + JNI + Material 3 y soporte CAT sobre **Bluetooth LE (Nordic UART)** y `rigctld`.
- **De DroidPSK / DroidRTTY:** **Tocar texto RX para rellenar indicativo/RST/nombre** en el QSO activo y barra fija de macros personalizables.
- **De AndFlmsg (GPL-3.0):** Reutilización real de módems C++ de Fldigi en Android + **RSID automático**.
- **De Robot36 (0BSD) + SSTVEncoder2 (Apache-2.0):** Combinación legal perfecta para construir un **transceptor SSTV RX+TX completo** con fuente de audio `UNPROCESSED`, detección VIS, corrección de *slant* y exportación WAV.
- **De Rattlegram (0BSD) / Ribbit (GPL-3.0):** Selección explícita de fuente `UNPROCESSED` + canal L/R en Android y mensajería COFDM ultrarrápida.
- **De RadioMail / WoAD:** Arquitectura de transportes desacoplados (audio interno, USB, KISS BT/BLE, TCP) y UX moderna tipo bandeja de correo con predicción de mejor RMS y compresión automática de fotos.
- **De Pocket RxTx:** Perfiles declarativos de radios (`.rig`) editables por la comunidad sin recompilar.
- **De SDR++ (GPL-3.0):** Renderizado de waterfall OpenGL fluido a 60 FPS.

### Errores críticos en apps móviles existentes que NO debemos repetir
1. **Audio TX mudo o forzado a 192 kHz (bug de FT8CN):** Siempre permitir elegir dispositivo RX y TX por separado, fijar 48 kHz y usar `UNPROCESSED`.
2. **Micrófono secuestrado en segundo plano (bug de AndFlmsg) o escucha continua sin pausa (Robot36):** Botón claro de pausa/escucha y liberación garantizada en `onStop`/cierre de sesión.
3. **"Bug de los 30 segundos" de Android Doze (SDRangel):** Ejecutar siempre la cadena RF/audio/CAT en un **Foreground Service** con notificación persistente y *partial wakelock*.
4. **UI de escritorio encogida (SDRangel / DPI de SDR++):** Diseñar layouts nativos táctiles distintos para smartphone y tablet.
5. **Desconexiones USB sin recuperación:** Watchdog automático ante microcortes USB por RFI + apagado seguro de PTT.
