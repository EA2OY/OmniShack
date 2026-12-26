# Investigación 10 — Ecosistema de Satélites de Radioaficionados para OmniShack

**Fecha:** 2026-12-26  
**Alcance:** 37 aplicaciones, suites desktop/SDR, servicios web, redes satelitales y librerías open-source auditadas para diseñar el módulo `:feature-satellites` y el motor Doppler CAT + Rotores Az/El de **OmniShack (`GPL-3.0-or-later`)**.

---

## 1. Mapa del Ecosistema (37 Apps, Suites, Servicios y Protocolos Auditados)

### Bloque A — Apps Móviles (Android / iOS / Hardware Companion)

| # | App / Proyecto | Plataformas | URL / Repo | Licencia Verificada | Características clave e ideas a adoptar en OmniShack |
|---|---|---|---|---|---|
| 1 | **Look4Sat** | Android (Kotlin + Compose) | `github.com/rt-bishop/Look4Sat` | **GPL-3.0-or-later** ✅ | **Base de referencia directa:** motor orbital SGP4/SDP4 en Kotlin puro, 100% offline, radar polar Compose con brújula, frecuencias SatNOGS + TLEs CelesTrak, vista mapa + huella. |
| 2 | **AmsatDroid Free** *(HamSatDroid)* | Android | `github.com/g4dpz/AmsatDroidFree` | **GPL-3.0** ✅ | Pasadas LEO, Doppler en vivo, modo brújula/apuntado, alertas AOS y múltiples observadores. |
| 3 | **ISS Detector** (+ Ham Pack) | Android, iOS | Google Play / App Store | Propietaria / Freemium | UX sobresaliente de alertas configurables (5–15 min antes de AOS), radar con sensores de giroscopio y corrección Doppler segundo a segundo. |
| 4 | **Heavens-Above** | Android, Web | `heavens-above.com` | Propietaria / Freemium | Vista de mapa celeste (*sky chart*), filtros rápidos por elevación mínima y base masiva de objetos orbitales. |
| 5 | **HamSat** (`hamsats.com`) | iOS, watchOS, Web | `hamsats.com` | Propietaria / Freemium | Estado en vivo AMSAT integrado, planificador de *skeds* y **feedback háptico al alinear antena** (idea estrella adaptable al teléfono/reloj). |
| 6 | **GoSatWatch** | iOS, iPadOS | App Store | Propietaria comercial | Proyección 2D/3D de huella y **solapamiento de footprints** (ver si el corresponsal está en huella mutua contigo). |
| 7 | **SatSat / WebSat** | iOS, Web | `inair.space` | Propietaria | Mapas offline, fichas rápidas de balizas/transpondedores y Doppler integrado. |
| 8 | **Satellite Tracker by Star Walk** | Android, iOS | Google Play / App Store | Comercial | Referencia visual de **Realidad Aumentada (AR Sky View)** superponiendo la trayectoria orbital sobre la cámara real. |
| 9 | **PocketSat / PocketSat+** | Histórica móvil | Legado | Propietaria | Pionera en cálculos rápidos de pasadas offline en bolsillo. |
| 10 | **SatTrack / SatTrack Web** | Web, Móvil, CLI | Comunitario | Mixta | Pasadas ligeras en navegador con modo AR y tabla rápida de Doppler en pasos de 5 kHz para walkies FM. |
| 11 | **CSN Technologies S.A.T.** | Hardware autónomo (GPS+Wi-Fi) + Web UI | `csntechnologies.net` | Propietaria (Hardware) | Referencia UX de **operación satélite portátil sin PC** controlando CAT Doppler y rotor Az/El desde el móvil. OmniShack replica esta experiencia sin hardware propietario extra. |
| 12 | **Ham2K PoLo** | Android, iOS | `github.com/ham2k/app-polo` | MPL-2.0 | Flujo ágil de logging en campo con soporte ADIF para satélites y gridsquares. |

### Bloque B — Software Desktop, SDR, Control de Estación y Telemetría

| # | Software / Proyecto | Plataformas | URL / Repo | Licencia Verificada | Valor técnico / Regla de licencia |
|---|---|---|---|---|---|
| 13 | **Gpredict** | Linux, Win, macOS | `github.com/csete/gpredict` | **GPL-2.0-or-later** ✅ | Estándar FOSS de tracking multi-satélite, control radio (`rigctld`) con Doppler normal/invertido y control de rotores (`rotctld`). |
| 14 | **SatPC32** (DK1TB) | Windows | `amsat.org` / `dk1tb.de` | Propietaria / Shareware | Ficheros `Doppler.SQF`, precisión en transpondedores lineales, soporte dual-rig, calibración de offset por satélite y prioridad automática. |
| 15 | **MacDoppler** | macOS | Dog Park Software | Propietaria comercial | Perfiles full/half-duplex, ajuste fino manual de offset sin pelearse con el lazo Doppler y logging integrado. |
| 16 | **SkyRoof** (VE3NEA, 2025–2026) | Windows 64-bit | `github.com/VE3NEA/SkyRoof` | ⚠️ **AGPL-3.0** (**PROHIBIDO copiar código**) | **Máxima inspiración UX (2025–2026):** etiquetas de satélite y límites de transpondedor moviéndose en vivo sobre el waterfall según Doppler, consola **FT4 satélite nativa** y envío a SatNOGS. |
| 17 | **OscarWatch** (MM9SQL) | Win, macOS, Linux | `oscarwatch.org` | ⚠️ **AGPL-3.0-or-later** (**PROHIBIDO copiar código**) | Documentación pública de los *quirks* CI-V del **IC-9700** (como el NAK en `0x26` en Satellite Mode). |
| 18 | **SDRangel** | Multiplataforma + Android | `github.com/f4exb/sdrangel` | **GPL-3.0-or-later** ✅ | Plugin *Satellite Tracker* acoplado a Doppler, QO-100, DATV y rotores. |
| 19 | **SatDump** | Multiplataforma + **Android** | `github.com/SatDump/SatDump` | **GPL-3.0** ✅ | Suite C++ modular líder en demodulación satelital (**Meteor-M2-3/4 LRPT QPSK**, HRPT, SSTV, telemetría) con soporte nativo Android USB-OTG SDR. |
| 20 | **SDR Console** (G4ELI) | Windows | `sdr-radio.com` | Freeware no comercial | Referencia obligatoria en **QO-100**: **Beacon Lock** automático sobre baliza BPSK/CW para cancelar la deriva térmica de LNBs sin GPSDO. |
| 21 | **Orbitron** | Windows | `stoff.pl` | Freeware cerrada | Clásico tracker ligero con tabla rápida Doppler. |
| 22 | **PstRotator** (YO3DMU) | Windows | `qsl.net/yo3dmu` | Propietaria / Shareware | Control de rotores Az/El (GS-232, EasyComm, SPID, *flip mode* 180°, park y seguimiento lunar/solar/satélite). |
| 23 | **Hamlib (`rigctld` / `rotctld`)** | Multiplataforma + NDK | `github.com/Hamlib/Hamlib` | **LGPL-2.1+ / GPL-2.0+** ✅ | Daemons TCP estándar (`4532` radio, `4533` rotor) + biblioteca C compilable en NDK. |
| 24 | **`gr-satellites`** (EA4GPZ) | Linux / GNU Radio | `github.com/daniestevez/gr-satellites` | **GPL-3.0-or-later** ✅ | Referencia definitiva en demodulación/framing de telemetría amateur (AX.25, CCSDS, FSK/GMSK/BPSK, AMSAT-EA). |
| 25 | **FoxTelem** (AMSAT) | JVM | `github.com/ac2cz/FoxTelem` | **GPL-3.0-or-later** ✅ | Decodificador oficial AMSAT de telemetría DUV (200 bps) y FSK 9k6. |
| 26 | **UZ7HO SoundModem / HS_SoundModem** | Windows | `uz7.ho.ua` | Freeware cerrada | Estándar audio/KISS en satélites digitales (AFSK 1200, BPSK 1200, GMSK 9k6). Equivalentes libres: `direwolf` (`GPL-2.0+`) / `QtSoundModem` (`GPL-3.0`). |
| 27 | **OpenWebRX+** & **K3NG Rotator** | Linux / Arduino | `openwebrx.de` · `github.com/k3ng/k3ng_rotator_controller` | OpenWebRX+: ⚠️ **AGPL-3.0** (NO copiar) · K3NG: **GPL-3.0** ✅ | K3NG emula GS-232A/B y EasyComm II/III por USB serie en rotores Az/El DIY. |

### Bloque C — Servicios Web, APIs Comunitarias y Redes Satelitales

| # | Servicio / Plataforma | Endpoint / URL | Licencia de Datos / Acceso | Integración en OmniShack |
|---|---|---|---|---|
| 28 | **CelesTrak GP API** | `https://celestrak.org/NORAD/elements/gp.php?GROUP=amateur&FORMAT=json` (+ `stations`, `weather`) | Público (caché local obligatorio; máx. 3–4 consultas/día) | Fuente primaria **OMM JSON** (soporta IDs NORAD ≥100.000 que rompen TLEs clásicos) + fallback TLE. |
| 29 | **SatNOGS DB & Network** | `https://db.satnogs.org/api/satellites/` y `/api/transmitters/` | **CC BY-SA 4.0** (⚠️ consumir **solo en runtime vía HTTP** y cachear en Room; **NO** empotrar en el código fuente) | Catálogo vivo de transmisores, modos, baudios, tonos CTCSS, estado `alive/dead` e inversión de transpondedor. |
| 30 | **AMSAT Live OSCAR Status** | `https://status.amsat.org/api/v1/` (`catalog.php`, `reports.php`) | API REST JSON pública | Semáforo en vivo (🟢 Activo / 🟡 Intermitente / 🔴 Inactivo / 🔵 Solo baliza) + reporte 1-toque "Heard / Worked". |
| 31 | **Hams.at** | `https://hams.at/api/alerts` (OpenAPI; `GET` público, `POST/PATCH/DELETE` con Bearer Token) | API comunitaria pública | Feed de alertas de *rovers* activando grids raros por satélite, marcando **NEW VUCC GRID** y permitiendo publicar tus propias alertas rover. |
| 32 | **TinyGS** | `tinygs.com` · `github.com/tinygs/tinyGS` | **GPL-3.0** ✅ | Pasadas y telemetría de satélites **LoRa** (433/868/915 MHz) + enlace opcional con estación ESP32/LoRa. |
| 33 | **ARISS (ISS)** | `ariss.org` | Comunitario | Presets ISS: FM cross-band (`145.990` PL 67.0 Hz → `437.800`), APRS (`145.825`), **SSTV PD120** (`145.800`). |
| 34 | **QO-100 / AMSAT-DL & BATC WebSDR** | `amsat-dl.org` · `eshail.batc.org.uk` | Comunitario | Perfil geoestacionario **Es'hail-2 (25.9°E)**: bandplan NB visual, conversión LNB/transverter, alerta **LEILA** y enlace rápido a WebSDR BATC/Goonhilly. |
| 35 | **AMSAT-EA (España)** | `amsat-ea.org` | Comunitario | Catálogo destacado flota española: históricos recientes URESAT-1 (SO-120), HADES-D (SO-121), HADES-R (SO-124), HADES-ICM (SO-125) y activos/2026 **HADES-SA / SpinnyONE (SO-127)** y **UNNE-1B (SO-131)**. |
| 36 | **ARRL LoTW / VUCC & GridMaster** | `lotw.arrl.org` · `gridmaster.fr` | Estándar ADIF / Diplomas | Catálogo oficial `SAT_NAME` (desde TQSL `config.xml`), contador VUCC Satélite (100 grids) y mapa GridMaster. |
| 37 | **AMSAT-BB** | Lista oficial AMSAT | Comunitario | Referencia operativa para anomalías y eclipses (ej. AO-91). |

---

## 2. Panorama Real de Satélites Activos (2025–2026)

1. **FM LEO:** **SO-50** (botón dedicado **"Armar SO-50: 74.4 Hz · 2 s"** + 67.0 Hz), **AO-91** (**alerta automática de eclipse solar** para no transmitir en sombra), **ISS**, **PO-101**, **AO-123**, **TEVEL-2**, **AMSAT-EA (SO-127, SO-131)**.
2. **Transpondedores Lineales (SSB / CW / FT4 / FT2):** **RS-44** (UL `145.935–145.995` LSB / DL `435.610–435.670` USB, invertido), **JO-97**, **CAS-4A/4B**, **XW-2**, **FO-29**, **AO-7**.
3. **QO-100 (Es'hail-2, 25.9°E Geoestacionario):** Narrowband 250 kHz NO invertido (`2400.050–2400.300` MHz UL / `10489.550–10489.800` MHz DL, $f_{\text{DL}} = f_{\text{UL}} + 8089.500\text{ MHz}$), offsets de LNB (`9750 MHz` → FI `739.55–739.80 MHz`) y transverter TX, bandplan NB visual (CW / Digitales FT8-FT4-JS8-SSTV-FreeDV / SSB), alerta **LEILA**, WebSDR BATC y *Beacon Lock* software en fase avanzada.
4. **Satélites Meteorológicos (Actualización crítica 2025–2026):** **NOAA-15, NOAA-18 y NOAA-19 (APT analógico) fueron retirados definitivamente entre junio y agosto de 2025.** El camino meteorológico VHF activo en 2026 es **Meteor-M2-3 / Meteor-M2-4 LRPT (QPSK ~137.1/137.9 MHz)**, que requiere señal I/Q banda ancha (RTL-SDR/HackRF USB-OTG) — integración con **SatDump Android (`GPL-3.0`)**.
5. **Digipeaters y Telemetría:** **IO-117 (Greencube)** MEO 9k6 GMSK, **ISS / SONATE-2** APRS `145.825` MHz (AFSK 1200 vía `:mode-packet-winlink`), **TinyGS (LoRa)** y telemetría FSK/BPSK/DUV.

---

## 3. Decisiones de Ingeniería (Doppler CAT, Rotores, AR y ADIF)

- **Motor Orbital:** SGP4/SDP4 en Kotlin puro inspirado en **Look4Sat (`GPL-3.0-or-later`)**, 100% offline y testeable en JVM (`dnwrnr/sgp4` Apache-2.0 o `la1k/libpredict` GPL-2.0+ como alternativa C/C++ si se necesitase en NDK).
- **Doppler CAT:**
  - Downlink $f_{\text{RX}}(t) = f_{\text{DL,0}}(1 + \beta)$, Uplink $f_{\text{TX}}(t) = f_{\text{UL,0}}(1 - \beta)$ con $\beta = -v_r / c$.
  - **Half-Duplex (IC-7100, FT-817/818, IC-705, mcHF+transverter):** refresco continuo RX en recepción, **congelación estricta durante TX** para evitar saltos de PLL, actualización TX pre-PTT/post-PTT, umbral anti-saturación (500 Hz FM / 20–50 Hz SSB-CW-FT4) y *User Tune Tracking* si el usuario gira el VFO.
  - **Full-Duplex (IC-9700, IC-9100, FT-847, Dual-Rig Hub USB-C):** comandos CI-V `0x25` sin *VFO swap* en IC-9700 (evitando enviar `0x26` dentro de Satellite Mode `0x16 0x5A`), o 2 instancias `RigController` paralelas sobre Hub USB-C.
  - **Dual-HT (sin CAT):** tabla visual de 5 memorias (`+10 / +5 / 0 / -5 / -10 kHz`) destacando el canal activo en cada segundo del pase.
- **Rotores Az/El:** `rotctld` TCP (`4533`), USB-Serie `GS-232A/B`, `EasyComm II/III`, `SPID ROT2PROG` (con `DTR=false, RTS=false` al abrir), *deadband* angular, **Flip Mode 180°** y parada de seguridad.
- **Puntería Manual Yagi:** Radar Polar 2D Compose (`Canvas`, cero recomposiciones a 60 Hz) + `Sensor.TYPE_ROTATION_VECTOR` + declinación magnética real `GeomagneticField` + **AR Sky View (CameraX)** opcional + **feedback háptico al alinear**.
- **Logbook Satélite ADIF 3.1.4+:** `PROP_MODE=SAT`, `SAT_NAME` oficial LoTW, `SAT_MODE`, `BAND` + `BAND_RX`, `FREQ` + `FREQ_RX` reales (post-offset LNB/transverter), `VUCC_GRIDS` y `MY_VUCC_GRIDS`, barra **Quick-Log en 1 mano** y **grabador de audio del pase** (WAV/OGG).
