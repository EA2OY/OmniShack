# Revisión Crítica de Arquitectura (Dictamen de Segunda Opinión — Gemini Carbon High)

**Fecha:** 2026-12-26  
**Rol:** Arquitecto Principal de Sistemas Embebidos / Android DSP y Operación RF  
**Alcance auditado:** `README.md`, `DECISIONS-ADR.md`, `ARCHITECTURE.md`, `HARDWARE-AND-AUDIO-SPEC.md`, `MODES-SPEC-AND-DOD.md`, `LOGBOOK-AND-PORTABLE-SPEC.md`, `ROADMAP-AND-QUALITY-GATES.md` y `00-INDICE-Y-SINTESIS-MAESTRA.md`.

Todas las recomendaciones técnicas críticas de esta auditoría han sido **aceptadas e incorporadas** en los ADRs, la arquitectura y el roadmap del repositorio.

---

## 1. Hallazgos Críticos de Bajo Nivel (NDK / Oboe / USB / Hamlib / FT2 / LoTW)

1. **Fuga de sonidos del sistema Android hacia TX HF ("WhatsApp en 14.074 MHz"):**
   - *Riesgo:* Abrir Oboe TX con `Usage::Media` permite que notificaciones o clics táctiles salgan radiados por el PCM2901/USB Audio.
   - *Solución adoptada:* Pedir `AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE` en TX, desactivar efectos de sonido en vistas de TX, comprobar `getActivePlaybackConfigurations()` y enrutar alertas propias exclusivamente al altavoz/BT del teléfono.
2. **Fallo silencioso de `InputPreset::Unprocessed` en OEMs (Samsung/Xiaomi/Pixel):**
   - *Riesgo:* Muchos kernels OEM rechazan `Unprocessed` en USB o atenúan `-18 dB`.
   - *Solución adoptada:* Verificar `stream->getInputPreset()` tras abrir; fallback explícito `Unprocessed → VoiceRecognition` (nunca `Generic`) + ganancia digital pre-FFT (`0` a `+24 dB`).
3. **Deriva de cristales (*Clock Drift*) en Split Routing (`inputDeviceId != outputDeviceId`):**
   - *Riesgo:* Dos códecs físicos distintos (±50–150 ppm) acoplados en full-duplex provocan *xruns* y *slant* en SSTV/MT63.
   - *Solución adoptada:* **Dos streams Oboe 100% independientes** (RX y TX) con ring-buffers SPSC asíncronos separados.
4. **"Bug Mortal" de Dispositivos USB Compuestos (mcHF `0483:5732`, IC-705, QMX):**
   - *Riesgo:* Un `claimInterface(..., force=true)` erróneo o reset USB sobre un dispositivo compuesto desengancha `snd-usb-audio` del kernel Linux de Android y mata Oboe.
   - *Solución adoptada:* Reclamar estrictamente solo interfaces `USB_CLASS_COMM (0x02)` y `USB_CLASS_CDC_DATA (0x0A)` y prohibir resets USB con audio activo.
5. **Hamlib en Android NDK (`ENOTTY` sobre `socketpair()`):**
   - *Riesgo:* Hamlib usa Autotools y llama a `tcgetattr()`/`ioctl(TIOCMGET)`, que fallan con `ENOTTY` sobre un `socketpair()`.
   - *Solución adoptada:* En **`v0.1`**, prescindir de Hamlib y usar **4 drivers nativos limpios** (Icom CI-V, Yaesu 5-byte FT-817/mcHF, Yaesu ASCII FT-991A/710/FTDX10, Kenwood/Elecraft ASCII — cubre >90% de radios incluyendo Xiegu y QMX) + motor JSON declarativo. En **`v0.2+`**, integrar `libhamlib` parcheando las ~120 líneas de `hamlib/src/serial.c` directamente a callbacks JNI sobre `UsbSerialPort`.
6. **Trampa de `GnssClock.hasLeapSecond()` en interiores y arranque en frío:**
   - *Riesgo:* En >60% de chips Qualcomm/MediaTek devuelve `false` durante 12,5 min (o siempre) → error exacto de **18,000 s**. En interiores GPS nunca fija.
   - *Solución adoptada:* Constante base `DEFAULT_GPS_UTC_LEAP_SECONDS = 18` (actualizable por JSON) + validación de sanidad (`|T_gnss - T_sys| < 3 s` o `DT` de banda) + lanzar SNTP en paralelo en `t=0`.
7. **Presupuesto de latencia en FT2 (3,8 s) y rendimiento real de `ft8_lib`:**
   - *Riesgo:* Con <800 ms libres entre fin RX y arranque TX en FT2, una decodificación multipasada completa puede llegar tarde al slot. Además `ft8_lib` base (1 pasada) rinde ~65% en 20m congestionado, no 90%.
   - *Solución adoptada:* **Decodificación FT2 en 2 Fases con *Hard Deadline* (`T_tx_start - 150 ms`)** (Fase 1 decodifica canal estrecho ±50 Hz del QSO activo en <35 ms y dispara PTT; Fase 2 decodifica el resto de los 3 kHz en hilo secundario) + presupuestar **sustracción coherente en 2 pasadas + OSD-1** en C++ para el perfil *Profundo*.
8. **LoTW en Android (`.p12` legados de TQSL y `config.xml` de ARRL):**
   - *Riesgo:* `Conscrypt` de Android 12–16 rechaza `.p12` antiguos cifrados con `RC2-40`/`3DES`; LoTW rechaza modos no listados en `config.xml` (p. ej. `FT2` → `DATA`).
   - *Solución adoptada:* Abrir `.p12` en memoria con **`BouncyCastle` (`bcpkix-jdk18on`, MIT)** y migrar inmediatamente la clave RSA al **Android KeyStore**; gestionar `config.xml` de ARRL como dataset actualizable in-app.
9. **Páginas de 16 KB (Android 15/16) y aislamiento de librerías `.so`:**
   - *Solución adoptada:* Compilar todas las `.so` con `-Wl,-z,max-page-size=16384` (verificado en CI), **una `.so` aislada por familia de modos** (`libmodem_ft.so`, `libmodem_js8.so`, etc.) con `-fvisibility=hidden -Wl,--exclude-libs,ALL` (evita colisiones de `kissfft` y carga bajo demanda), y **ABI Splits** (`arm64-v8a` + `armeabi-v7a` para tablets de shack de 32 bits, `minSdk = 26`).

---

## 2. Mejoras Adoptadas en Arquitectura Modular y Roadmap

* **Desacoplamiento estricto en `:mode-api`:** Separar `ModemSessionDriver` (headless en `RadioForegroundService`) de `ModeScreenRenderer` (Compose stateless en `Activity`), adoptar `sealed interface AudioPipelineSpec` (`BasebandModem`, `DualEndpointVoiceCodec` para FreeDV/RADE, `OnDemandPlaybackOrCat` para DVK), `WaterfallMarker` overlays y `QsoDraftBus` único.
* **Rendimiento y batería Android:** Cero recomposiciones Compose a 60 Hz (waterfall y vúmetros leen ring-buffers en `Canvas/drawWithContent`) y **pausa automática del FFT gráfico en `ON_STOP`** (-35–45% batería con pantalla apagada).
* **Recorte inteligente de `v0.1` sin bajar calidad:** Dividir `v0.1` en **`v0.1-alpha` (Primer QSO Real al Aire: FT8 + FT4 + 3 radios + Oboe + Doctor de Estación)** y **`v0.1.0` (Familia FT completa: FT2, WSPR, Wait & Pounce, Cola Pile-up, Fox/Hound, SOTAmat, BT/TCP)**. Separar SSTV analógica + ISS Doppler CAT (`v0.5a`) de HAMDRM (`v0.5b`).

---

## 3. Decisión de Nombre y Candidatos Auditados (Sin Colisiones en Radioafición)

> **Decisión final del autor (2026-12-26):** **`OmniShack`** (`org.ea2oy.omnishack`) — verificado libre en el ecosistema de radioafición (sin colisión con `OpenShack` [`openshack.com`], `ShackDeck` ni `SignalDeck`).

*(Descartados por colisión previa: `OpenShack`, `ShackDeck`, `SignalDeck`, `QSOForge`, `DigiShack`, `HamDeck`, `QSOPilot`, `AetherRig`).*

| # | Nombre | Paquete sugerido | Enfoque de marca |
| :-: | :--- | :--- | :--- |
| **1** | **`OndaDX`** *(Recomendado)* | `org.ea2oy.ondadx` | Raíz hispana elegante (*Onda*) + universalidad radioaficionada (*DX*), 6 letras, limpio e internacional |
| **2** | **`RigDeck`** | `org.ea2oy.rigdeck` | Consola táctica completa (*Field Deck* móvil + *Console Deck* tablet), 7 letras |
| **3** | **`IonDeck`** | `org.ea2oy.iondeck` | Enfoque ionosfera/DSP moderno, 7 letras |
| **4** | **`BandCraft`** | `org.ea2oy.bandcraft` | Dominio multibanda y artesanía open-source, memorable en GitHub/F-Droid |
| **5** | **`OndaRig`** | `org.ea2oy.ondarig` | Simbiosis onda digital + control físico del transceptor, 7 letras |
