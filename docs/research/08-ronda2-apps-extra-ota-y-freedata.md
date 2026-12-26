# 08 — Ronda 2: 45 Apps Adicionales, Programas `*OTA`, `FreeDATA` y Micro-Features de Comunidad

Segunda vuelta de auditoría (sin repetir el núcleo de Ronda 1), sumando **45 aplicaciones, proyectos open-source 2023–2026 y programas `*OTA`** (llevando el catálogo total del repositorio a **más de 160 referencias verificadas**).

---

## Bloque A — Catálogo Completo de Programas `*OTA` (Extensible por JSON)

| # | Programa | Web Oficial | Formato ADIF / Reglas clave | Qué adoptar |
|---|---|---|---|---|
| 1 | **WWBOTA / EABOTA** *(Bunkers)* | `wwbota.net` · `eabota.es` | `MY_SIG=WWBOTA`, `MY_SIG_INFO=B/EA-xxxx`, **B2B**, ≤500 m, 25 QSOs, plazo 24 h | Autocompletado de prefijos `B/EA-` y recordatorio de subida <24 h |
| 2 | **WCA / COTA** *(Castillos)* | `wcagroup.org` · `cotagroup.org` | `EA-xxxxx`, ≤1 km, saludo `"11"`, combinable con DCE | **Modo Multi-Referencia** (1 sesión acredita POTA+WWFF+WCA+DCE+DME) |
| 3 | **GMA** *(Global Mountain)* | `cqgma.org` | Elevaciones menores y subprogramas, acepta ADIF/CSV + cruce SOTA | Perfil GMA + catálogo CSV offline por GPS |
| 4 | **ILLW & ARLHS (WLOL)** *(Faros)* | `illw.net` · `arlhs.com` | `SIG=ARLHS`/`ILLW`, códigos `SPA-xxx`, combinable con IOTA | Plantilla Faro/Isla + coincidencia IOTA+ARLHS |
| 5 | **IOTA** *(Islands)* | `iota-world.org` | Campo nativo ADIF `IOTA`/`MY_IOTA` (`EU-005`), matching vía Club Log | Validación regex estricta `CC-NNN` + alerta `NEW IOTA` |
| 6 | **WLOTA** *(World Lighthouses)* | `wlota.com` | `SIG=WLOTA`, `SIG_INFO=LH-xxxx` | Preset en catálogo JSON `*OTA` |
| 7 | **WWFF** *(Flora & Fauna)* | `wwff.co` | `EAFF-xxxx`, 44 QSOs, `CALL@EAFF-xxxx YYYYMMDD.adi` | Barras de progreso dinámicas por programa (4 / 10 / 25 / 44 QSOs) |
| 8 | **MOTA** *(Mills)* | `ddars.net` / RSGB | `SIG=MOTA` | Preset en catálogo JSON `*OTA` (junto a CHOTA/ROTA) |
| 9 | **HOTA** *(Heritage/Huts)* | Capítulos regionales | `SIG`/`SIG_INFO` | **Creador de plantillas `*OTA` personalizadas** en 10 segundos |
| 10 | **HEMA** *(Colinas 100–149 m)* | `hema.org.uk` | Prominencia 100–149 m (complemento a SOTA ≥150 m) | Etiqueta de energía autónoma/QRP y cálculo de prominencia |

---

## Bloque B — Proyectos Open-Source Emergentes Clave (2023–2026)

| # | Proyecto | URL / Repo | Licencia | Compatible GPLv3 | Joya / Qué adoptar en nuestra suite Android |
|---|---|---|---|---|---|
| 11 | **`FreeDATA`** (`DJ2LS/FreeDATA`) | `https://github.com/DJ2LS/FreeDATA` | **GPL-3.0** | **✅ Sí** | **¡Alternativa libre a VarAC!** Chat P2P + grupos + transferencia de archivos con **ARQ sobre Codec2 HF**, arquitectura desacoplada por API REST/WS. Prioridad estratégica para sustituir la dependencia de VARA propietario |
| 12 | **`QRadioLink`** | `https://github.com/qradiolink/qradiolink` | GPL-3.0 | ✅ Sí | Referencia de pipelines SDR multimodo Codec2/Opus/Mumble y tramas IP sobre radio |
| 13 | **`OpenWebRX+`** | `https://github.com/luarvique/openwebrx` | **AGPL-3.0** | **⚠️ Solo vía red/WS** | Galería persistente de SSTV/FAX en background, escáner de bookmarks y cliente remoto WebSocket |
| 14 | **`KiwiSDR`** | `https://github.com/jks-prv/KiwiSDR` | Mixta (WS libre) | Protocolo libre | Botón **"Escúchate en un KiwiSDR"** cercano al corresponsal para validar antena o recibir en split con QRM urbano |
| 15 | **`Web-888 SDR`** | `https://github.com/RaspSDR/server` | **CC-BY-SA 4.0** | **❌ NO código** (sí WS/skimmer) | Fuente de skimmer local LAN (13 canales DDC simultáneos FT8/CW/WSPR) |
| 16 | **`DigiRite`** (`w5xd`) | `https://github.com/w5xd/Digi-Rite` | **GPL-3.0** | ✅ Sí | **Cola inteligente de llamadas (Call Queue)** en concursos FT8/FT4 para trabajar varias estaciones sin frenesí táctil |
| 17 | **`WSPRdaemon`** | `https://github.com/rrobinett/wsprdaemon` | **GPL-3.0** | ✅ Sí | Medición calibrada de **piso de ruido (noise floor)** por banda y buffer offline de reportes WSPR/FST4W |
| 18 | **`SOTAmat`** (`AB6D`) | `https://github.com/SOTAmat` | Verificar por repo (protocolo público) | Implementar protocolo propio | **Botón "Self-Spot vía HF (SOTAmat)"** directo en nuestro motor FT8/CW para auto-spotearse sin cobertura móvil |
| 19 | **`Rattlegram`** (`aicodix`) | `https://github.com/aicodix/rattlegram` | **0BSD** | ✅ Sí | **Módulo "Acoustic OFDM"** en C++ NDK: mensajes UTF-8 en ~1 s sin cables por canal de voz FM/SSB |
| 20 | **`Wavelog`** | `https://github.com/wavelog/wavelog` | **MIT** | ✅ Sí | Conector nativo REST `/api/qso` con Station Profiles y cola offline |
| 21 | **`QLog`** | `https://github.com/foldynl/QLog` | **GPL-3.0+** | ✅ Sí | Coloreado semántico unificado entre Bandmap, Decoder y Cluster |
| 22 | **`Pat`** (`la5nta`) | `https://github.com/la5nta/pat` | **MIT** | ✅ Sí | Referencia de arquitectura Winlink + formularios de emergencia + adjuntos comprimidos |
| 23 | **`SatDump`** | `https://github.com/SatDump/SatDump` | **GPL-3.0+** | ✅ Sí | Referencia real de pipeline DSP C++ NDK + USB OTG SDR en Android |
| 24 | **`wfview`** | `https://gitlab.com/eliggett/wfview` | **GPL-3.0** | ✅ Sí | **Protocolo UDP de red Icom (CI-V + Audio + Scope sin cables)** — *killer feature* para IC-705 / IC-9700 / IC-7610 / RPi+IC-7300 |
| 25a | **`Not1MM`** | `https://github.com/mbridak/not1mm` | **GPL-3.0** | ✅ Sí | Flujo **ESM (*Enter Sends Message*)** y **`MASTER.SCP`** offline en concursos |
| 25b | **`OpenHamClock`** | `https://github.com/accius/openhamclock` | **MIT** | ✅ Sí | Modo Dashboard/Tablet Shack con widgets modulares |
| 25c | **`sBitx`** | `https://github.com/afarhan/sbitx` | **GPL-3.0** | ✅ Sí | UX "cero fricción": cambiar de modo reconfigura automáticamente filtro, macros y logger |
| 25d | **`Reticulum` / `Sideband`** | `https://github.com/markqvist/Reticulum` | **Licencia ética custom** | **❌ INCOMPATIBLE** | **NO copiar código**; solo inspiración conceptual en mensajería DTN tolerante a cortes |

---

## Bloque C — Spotting, Clusters, ADIF, Scoreboards y Utilidades de Campo (20)

| # | App / Servicio | Plataforma | Licencia / GPLv3 | Joya / Micro-feature a adoptar |
|---|---|---|---|---|
| 26 | **SOTA Spotter** (YO3SAW) | Android | Freeware cerrada (No código) | **Spotting híbrido 3 capas** (Internet → **SMS Gateway** 1 toque → **HF SOTAmat**) + lectura **TTS en voz alta** de spots prioritarios |
| 27 | **SOTLAS / SOTAMaps** | Web (`sotl.as`) | Comunitaria cerrada | Importación/visualización **GPX** en mapa offline y filtro "No activado aún por mí / mi grupo" |
| 28 | **POTA Hunter / POTAontheGO / AuGratin / HunterLog** | Móvil / Desktop | `augratin` & `hunterlog`: **GPL-3.0** | Pestaña "Cazador `*OTA`" con cruce SQLite (**ATNO / Dupe hoy / P2P**) + **QSY 1-tap CAT** |
| 29 | **HamAlert** (HB9DQM) | Multi | **MIT** (Sí) | Motor de reglas "IFTTT para radioaficionados" + cliente Telnet integrado |
| 30 | **ADIF Master** | Windows | Freeware cerrada | **Editor Masivo ADIF** dentro del logbook móvil (corregir/rellenar `MY_SIG_INFO` o `MY_GRIDSQUARE` en lote sobre N QSOs) |
| 31 | **LogConv / ADIF2KML / `adif-multitool`** | Multi / Go | `adif-multitool`: **Apache-2.0** (Sí) | **Exportador KML/GeoJSON** (ver activación en Google Earth/OsmAnd) + **Validador/Reparador ADIF** (FT4→`MFSK/FT4`, dedupe) |
| 32 | **Outpost PMM** | Windows | Freeware cerrada | Plantillas estructuradas **ICS-213 / Radiograma** serializables para FreeDATA / JS8 / Rattlegram / Packet |
| 33 | **Contest Online Scoreboard / Score Distributor** | Web + HTTP XML | Servicio abierto | **Publicador nativo Live Score** (POST XML cada 5 min en modo concurso) + mini-widget de posición en vivo |
| 34 | **VE7CC (`CC User`)** | Windows | Freeware cerrada | **Configurador visual de filtros DX Cluster** (chips *"Solo oídos en EU"*, *"Sin FT8"*, *"Ocultar dupes"*) traducidos a `SET/FILTER` |
| 35 | **BandMaster** (VE3NEA) | Windows | Comercial cerrada | **Bandmap táctil vertical anti-colisión** con degradado temporal de spots y 1-tap QSY |
| 36 | **DXFun / DXHeat / DXSummit / DXWatch** | Web / Telnet | Servicios públicos | Matriz **"Mapa de Calor de Bandas"** estilo DXHeat + soporte directo Telnet `dxfun.com:8000` y `EA4URE-5` |
| 37 | **HamDXMap** (`dxmap.f5uii.net`) | Web | Cerrada | Mapa unificado **Greyline + arcos PSKReporter/spots + contornos MUF** |
| 38 | **DXLab Suite** *(Commander, SpotCollector, WinWarbler, PropView)* | Windows | Freeware cerrada | **Botones CAT definibles por el usuario** ("Tune 10W", "Split +5k", "AT-Tune"), badge offline LoTW (`HB9BZA`) y **Monitor sincronizado de Balizas NCDXF/IARU** (14.100–28.200 con 1-tap CAT) |
| 39 | **LogHX** | Windows | Freeware cerrada | **Perfiles de Espacio de Trabajo (*Workspace Presets*)** conmutables en 1 toque (*Portable*, *FT8*, *Contest*, *DXing*) |
| 40 | **TRX-Manager** | Windows | Comercial cerrada | **Gestor de Memorias y Bancos de Frecuencias** del transceptor y favoritos `*OTA`/repetidores |
| 41 | **QSO Relay** | Windows | Freeware cerrada | **Receptor/Emisor UDP bidireccional** (WSJT-X + ADIF UDP) en red LAN/Wi-Fi |
| 42 | **GridTracker 2** | Multi | **BSD-3-Clause** (Sí) | Call Roster filtrado con alertas TTS y estados Trabajado/Confirmado |
| 43 | **Morse Runner** (`w7sst/MorseRunner`) | Desktop | **MPL-2.0** (Sí) | Mini-modo **Entrenador CW Pileup offline** (QSB + QRN + múltiples estaciones) |
| 44 | **LCWO / VBand / IZ2UUF Morse Koch** | Web / Android | LCWO abierta; VBand/IZ2UUF cerradas | **Soporte nativo de manipulador CW USB HID/OTG (estilo VBand)** + práctica CW con pantalla apagada |
| 45 | **`NanoVNA-Saver` / `NanoVNA-App`** | Multi | **GPL-3.0** (Sí) | **Módulo futuro "Asistente de Antena NanoVNA USB-OTG":** ROE con franjas de bandas amateur, Carta de Smith, TDR coaxial y foto/medida guardada en la activación |
