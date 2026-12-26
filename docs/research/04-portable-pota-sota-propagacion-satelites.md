# 04 — Apps Comunitarias Modernas (2022–2026): Portable, POTA/SOTA/WWFF, Propagación, Alertas y Satélites (25+ Ecosistemas)

> **Nota de verificación:** No existe ninguna app de radioafición llamada *"Outdorable"*; se han analizado sus equivalentes reales y punteros de 2024–2026 (**goatHAM**, **ScoutCAT**, **POTACAT**, **OpenHamClock**, **Wavelog**).

---

## Bloque 1: Loggers Portables y Activaciones (POTA / SOTA / WWFF)

| # | App / Proyecto | Plataformas | URL / GitHub | Licencia | Innovaciones UX / Ideas clave a adoptar |
|---|---|---|---|---|---|
| 1 | **Ham2K PoLo** | Android, iOS | `https://github.com/ham2k/app-polo` · `ham2k/lib-callsigns` | MPL-2.0 (`lib-callsigns`: **MIT**) | **Operaciones multi-programa** (POTA+SOTA+WWFF a la vez), **Callsign Stacking** en pile-ups, offline-first real, arquitectura de plugins, parser de indicativos compuestos (MIT portable a Kotlin) |
| 2 | **HAMRS** | Android, iOS, Desktop | `https://hamrs.app` | Propietaria / Freemium | **Plantillas por actividad** (ocultan campos sobrantes), panel de estadísticas post-activación exportable como imagen (QSOs/h + mapa por banda + P2P/S2S) |
| 3 | **VK port-a-log** | Android | `https://vk3zpf.com` | Freeware cerrada | **Teclas rápidas de prefijos configurables** con una mano, detección GPS de parque/cumbre cercana, predicción de nombres desde el historial SQLite local, generación dual S2S + Chaser |
| 4 | **World Radio League (WRL)** | Web, Android, iOS, Desktop | `https://worldradioleague.com` | Propietaria / Freemium | Outbox offline-to-online transparente y **barras de progreso locales** hacia hitos (10 QSOs POTA, 4 QSOs SOTA, DXCC) |
| 5 | **HamLog (Pignology)** | iOS / iPadOS | `https://hamlog.app` | Propietaria comercial | **Cajón Toolkit de bolsillo** sin salir del log: rumbo/distancia short/long path, longitud de onda, alfabeto fonético, reloj UTC y datos solares |
| 6 | **goatHAM** (CT7BLE) | Android (Flutter) | `https://github.com/jcalado` | FOSS / Open-Source | **Modo "Una Mano / Campo":** controles anclados en tercio inferior (*bottom-heavy UI*), botones ≥48–56 dp y tema de alto contraste legible bajo sol directo |
| 7 | **ScoutCAT** (K3SBP) | Android | `https://potacat.com/scoutcat` | Freeware cerrada | **>380.000 referencias offline** (POTA/SOTA/WWFF/WWBOTA/LLOTA) con **polígonos reales de límites de parque** para confirmar por GPS que estás dentro (y detectar *2-fers / 3-fers*) |
| 8 | **Wavelog** | Web / Docker | `https://github.com/wavelog/wavelog` | **MIT** | Conector REST estándar de facto en Europa, multi-logbook y reglas MIT de diplomas/ADIF |
| 9 | **QLog** | Desktop | `https://github.com/foldynl/QLog` | **GPL-3.0+** | Índices SQLite ultrarrápidos para estado "Necesitado por banda/modo" y soporte CAT TCI/Hamlib/flrig |

---

## Bloque 2: SOTA, POTA, Spotting, Alertas y Operación Off-Grid

| # | App / Servicio | Plataformas | URL / GitHub | Licencia | Innovaciones UX / Ideas clave a adoptar |
|---|---|---|---|---|---|
| 10 | **SOTA Goat** | iOS / iPadOS | `https://ww1x.radio` | Comercial cerrada | **Radar/Brújula de Zona de Activación SOTA** (GPS + barómetro para los 25 m verticales), exportación GPX/KML y *Shack Mode* |
| 11 | **SOTLAS** (HB9DQM) | Web SPA | `https://github.com/sotlas/sotlas-frontend` | **MIT** | **MapLibre vectorial** + zonas de activación + streaming WebSocket uniendo SOTAwatch y RBN |
| 12 | **SOTAwatch3** | Web + API REST | `https://api2.sota.org.uk/docs/index.html` | API comunitaria pública | Consumo directo de `/api/spots` y `/api/alerts` con `User-Agent` propio y caché responsable (90 s spots / 300 s alertas) |
| 13 | **SOTAmat** (+ SOTAcat) | Android, iOS, Web | `https://sotamat.com` · `github.com/SOTAmat` | **Sin `LICENSE` OSI en repos (NO copiar código)** | **¡Idea estrella!** Auto-spotting POTA/SOTA **100% off-grid por HF** generando tonos FT8 compatibles con el protocolo público de comandos SOTAmat mediante nuestro propio motor FT8 |
| 14 | **pota.app / POTAPlus / HunterLog** | Web / Extensión / Desktop | `https://pota.app` · `github.com/cwhelchel/hunterlog` | `pota.app` cerrada · POTAPlus **MIT** · HunterLog **GPL-3.0** | Plataforma central masiva de POTA: **múltiples vistas de spots (Tarjetas, Tabla, Lista, Mapa, Globo)**, integración RBN/PSKReporter, directorio `all_parks_ext.csv`, premios activador/cazador, badges **ATNO / NEW PARK / P2P** y *Click-to-Tune CAT* |
| 14b | **LLOTA (`llota.app`)** | Web + API Pública | `https://llota.app` · `https://llota.app/api/public/spots` | Plataforma comunitaria (API pública de spots) | Programa **Lakes and Lagoons On The Air** (lagos, lagunas, embalses y presas; radio ≤200 m de orilla o `/MM`, mín. 10 QSOs). **API pública `/api/public/spots`** (polling ~60 s) y soporte ADIF estándar `<MY_SIG:5>LLOTA` / `<MY_SIG_INFO>` y `<SIG:5>LLOTA` / `<SIG_INFO>` (**L2L** *Lake-to-Lake*) |
| 15 | **POTACAT** | Desktop + Web móvil | `https://github.com/Waffleslop/POTACAT` | **GPL-3.0** | **Agregador unificado** POTA + SOTA + DX Cluster en un solo feed filtrable con sintonía CAT en 1 toque |
| 16 | **HamAlert** (HB9DQM) | Android, iOS, Web | `https://github.com/HamAlert` | **MIT** | Motor de **Triggers granulares** (DXCC, banda, modo, POTA/SOTA, cuadrícula, franja horaria) + integración Telnet/Webhook JSON |

---

## Bloque 3: Propagación, Clústers, Skimmers y Dashboards

| # | App / Servicio | Plataformas | URL / GitHub | Licencia | Innovaciones UX / Ideas clave a adoptar |
|---|---|---|---|---|---|
| 17 | **OpenHamClock** | Linux, RPi, Docker, Web | `https://github.com/openhamclock/hamclock` | **MIT** | **Modo Tablet Horizontal Dashboard:** mapa Greyline/MUF + índices SFI/K/A + spots + reloj UTC en paneles acoplables |
| 18 | **DXHeat** | Web | `https://dxheat.com` | Propietaria (sin API) | Inspiración para construir nuestra propia **Matriz de Calor de Bandas (160m–6m × Continentes)** a partir de RBN + PSKReporter + decodes propios |
| 19 | **PSKReporter** | Web + API + **MQTT** | `https://pskreporter.info` | Comunitaria no comercial | Pestaña **"¿Quién me escucha?" (Live SNR Map)** usando el **feed MQTT** filtrado por tu indicativo (consumo mínimo de datos, evita el límite HTTP de 1 req/5 min) |
| 20 | **RBN & RBNHole** | Web + Telnet (`7000`/`7001`) | `https://www.reversebeacon.net` | Servicio abierto | Cliente Telnet ligero opcional + asistente de etiquetas RBNHole (`s+3`) al crear alertas SOTA |
| 21 | **KC2G Ionosphere / Proppy** | Web / Python | `prop.kc2g.com` · `github.com/G4FKH/proppy` | `prop`: sin licencia · `proppy`: GPL-2.0 | Capa opcional de **MUF (3000 km) / foF2** en tiempo real + tabla orientativa de mejor banda por hora/distancia |
| 22 | **GridTracker 2** | Desktop | `https://gridtracker.org` | **BSD-3-Clause** | **Call Roster inteligente** + mapa de cuadrículas pintadas por estado (Escuchada / Trabajada / Confirmada) en modo offline |

---

## Bloque 4: Satélites, Repetidores y Utilidades de Campo

| # | App / Proyecto | Plataformas | URL / GitHub | Licencia | Innovaciones UX / Ideas clave a adoptar |
|---|---|---|---|---|---|
| 23 | **Look4Sat** | Android (**Kotlin + Compose**) | `https://github.com/rt-bishop/Look4Sat` | **GPL-3.0-or-later** | **Directamente integrable:** motor orbital SGP4 offline en Kotlin + radar polar Compose con brújula + frecuencias Celestrak/SatNOGS |
| 24 | **ISS Detector** | Android, iOS | Google Play / App Store | Propietaria / Freemium | **Corrección Doppler segundo a segundo** (enviable por CAT) + guía de apuntado con giroscopio + alertas 5 min antes de AOS |
| 25a | **RepeaterBook** | Android, iOS, Web | `https://www.repeaterbook.com` | Propietaria / Freemium | Directorio offline de repetidores VHF/UHF cercanos con *tap-to-tune* CAT (frecuencia, shift, CTCSS) |
| 25b | **SatDump** | Android, Desktop | `https://github.com/SatDump/SatDump` | **GPL-3.0** | Referencia de pipelines DSP nativos en Android sobre USB-OTG (NOAA APT / Meteor LRPT) |
| 25c | **qthlocator / kQSO / HamGPS** | Android / PWA | `github.com/jmlich/qthlocator` · `github.com/ok1cdj/kQSO` | **GPL-3.0** | Cabecera permanente **Grid GPS** que avisa al cruzar de cuadrícula Maidenhead y actualiza `MY_GRIDSQUARE` en FT8/Log automáticamente |
