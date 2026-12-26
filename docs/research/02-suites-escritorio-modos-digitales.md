# 02 — Suites y Aplicaciones de Escritorio para Modos Digitales (31 Suites Verificadas)

> **Criterio legal GPLv3:** Son reutilizables en código/algoritmos las bases bajo **GPLv3**, **GPL-2.0-or-later (`GPLv2+`)**, **LGPL-2.1/3.0**, **MIT** y **BSD**. El software propietario/freeware cerrado sirve únicamente como referencia funcional y de UX.

---

## A. Familia Señal Débil (FT8 / FT4 / FT2 / Q65 / Meteor Scatter / JS8)

| # | App | URL / Repo | Licencia | Reusable GPLv3 | Puntos fuertes clave | Ideas a adoptar | Defectos a evitar |
|---|---|---|---|---|---|---|---|
| 1 | **WSJT-X** | `https://github.com/wsjtx/wsjtx` | GPL-3.0 | **Sí** | Referencia FT8/FT4/Q65/MSK144/FST4/WSPR, AP multipasada, SuperFox/SuperHound, UDP | 2 listas en tablet (Banda vs. Dirigidos a mí), SuperHound, presets concurso, UDP out | Checkboxes diminutos, *Wide Graph* con 8 controles crípticos, 9 pestañas de ajustes |
| 2 | **WSJT-X Improved** | `https://sourceforge.net/projects/wsjt-x-improved/` | GPL-3.0 | **Sí** | FT2 temprano, *Wait & Pounce/Reply/Call*, band hopping, tema oscuro | Botón 1-toque Hound/SuperHound, **Wait & Pounce**, filtro 1-toque, AMOLED oscuro | Múltiples compilaciones distintas en vez de 1 UI adaptativa |
| 3 | **JTDX** (+ Improved) | `https://github.com/jtdx-project/jtdx` | GPL-3.0 | **Sí** | Máxima sensibilidad HF en congestión, Hint/Matched-filter, filtros DXCC/continente | Azimut/distancia por decodificación, **auto-selección de ranura TX libre**, perfiles CPU (Rápido vs. Profundo) | Parámetros internos hiper-técnicos expuestos sin guía, menús ocultos en clic derecho |
| 4 | **WSJT-Z** | `https://github.com/sq9fve/wsjt-z` | GPL-3.0 | **Sí** | Filtros multicriterio (DXCC, estado, prefijo, SNR, nuevos), Watchlist | **Filtros tipo chips táctiles** y Watchlist con alerta sonora/vibración | Automatización 100% desatendida (riesgo legal y de PA) — siempre watchdog y supervisión |
| 5 | **MSHV** | `https://github.com/LZ2HV/MSHV` | GPL-3.0 | **Sí** | Rey VHF/Meteor Scatter (MSK144) y DXpedition multi-stream (MASTD/MADX), FT2 | **Cola visual de pile-up** (encolar 2-3 estaciones en POTA/SOTA), detector de ráfagas MSK144 | UI espartana, atajos de ratón opacos, diálogos modales bloqueantes |
| 6 | **Decodium (FT2)** | `https://ft2.it` · `https://github.com/iu8lmc` | GPL-3.0 | **Sí** | Impulsor del modo ultrarrápido **FT2** (~3,8 s/ciclo) | Barra de progreso/temporizador circular ultra-claro + auto-secuencia rápida + háptica en ciclos <4 s | Fragmentación de protocolo (garantizar compatibilidad con WSJT-X Improved/MSHV) |
| 7 | **JS8Call** (+ Improved) | `https://github.com/JS8Call-improved/JS8Call-improved` | GPL-3.0 | **Sí** | Chat débil HF (Slow/Normal/Fast/Turbo), Heartbeats, Store-and-Forward, Relays, `@APRSIS` | **UX tipo WhatsApp/Telegram sobre HF** con botones guiados (`SNR?`, `Buzón`, `Relay`) y maestro-detalle en tablet | 4 paneles apretados e ilegibles en móvil; comandos escritos a mano (`CALL> MSG?`) |

---

## B. Suites Multimodo Clásicas y Modernas (PSK, RTTY, Olivia, MFSK, CW)

| # | App | URL / Repo | Licencia | Reusable GPLv3 | Puntos fuertes clave | Ideas a adoptar | Defectos a evitar |
|---|---|---|---|---|---|---|---|
| 8 | **fldigi** (+ flrig/flmsg/flamp) | `https://github.com/w1hkj/fldigi` | GPL-3.0 | **Sí** | >100 submodos (PSK, RTTY, Olivia, Contestia, MFSK, THOR, DominoEX, MT63, Hell, CW, WEFAX, NAVTEX), **RSID**, Signal Browser | **Auto-detección RSID**, Signal Browser táctil multicanal, barra deslizable de macros con variables, todo en 1 app | UI FLTK recargada (>60 subpaneles) y tener que lanzar 4 programas separados |
| 9 | **HRD / DM-780** | `https://www.hamradiodeluxe.com/` | Propietaria | **No** | SuperBrowser multicanal con colores de logbook, macros por contexto, integración total | **Tocar indicativo en texto RX** para llenar QSO + historial previo ("Trabajado 2 veces") + perfiles de macros (DX/Ragchew/POTA/Concurso) | Monolito pesado estilo Office 2003 |
| 10 | **MultiPSK** | `http://f6cte.free.fr/` | Propietaria (cerrada) | **No** | ~100 modos amateur y utilitarios (NAVTEX, WEFAX, ALE, ACARS, GMDSS, etc.) | Categorías limpias incluyendo sección opcional "Escucha SWL / Clima" | **Anti-patrón UX absoluto:** +100 botones chillones sin jerarquía |
| 11 | **MixW** (v2/v3/v4) | `http://mixw.net/` | Propietaria | **No** | Waterfall con zoom/filtro arrastrable, **múltiples RX simultáneos** en 3 kHz | **Pinch-to-zoom** en waterfall con ancho de banda visual del modo + **Sub-RX** en tablet | Plugins propietarios fragmentados |
| 12 | **TrueTTY** | `http://www.dxsoft.com/en/products/truetty/` | Propietaria | **No** | Ultra-ligero en CPU, sólido en RTTY con QSB y NAVTEX/SITOR-B | Bajo consumo en modos clásicos + botones rápidos **REV** (invertir Mark/Space) y **UOS** en RTTY | UI rígida Windows 95 |
| 13 | **DigiPan** | `http://www.digipan.net/` | Freeware cerrada | **No** | Creador del "Digital Panoramic Tuning" en PSK31/63: máxima sencillez | **Vista limpia 3 zonas** (Waterfall → RX → Escritura/Macros) + AFC al tocar cerca de la traza | Sin CAT ni logging moderno |
| 14 | **ROS / SIM31** | `rosmodem.wordpress.com` / `on4nb.be` | Freeware cerrada | **No** | SIM31: plantillas estructuradas multilingües + reporte automático PSKReporter | Plantillas traducibles en chat + indicador de ancho de banda/normativa | Protocolos cerrados monocultura Windows |

---

## C. Especialistas en RTTY y Concursos

| # | App | URL / Repo | Licencia | Reusable GPLv3 | Puntos fuertes clave | Ideas a adoptar | Defectos a evitar |
|---|---|---|---|---|---|---|---|
| 15 | **MMTTY** | `https://github.com/n5ac/mmtty` | LGPL-3.0+ | **Sí** | Estándar RTTY: **osciloscopio XY**, perfiles (`Standard`, `Flutter`, `Hyper`), AFC/NET | **Mini-indicador XY** de sintonía táctil + **selector de perfil DSP RTTY** (Normal / Flutter / Débil) | Coeficientes internos de filtros expuestos al usuario |
| 16 | **MMVARI** | `https://github.com/n5ac/mmvari` | LGPL-3.0+ | **Sí** | BPSK/QPSK/MFSK/RTTY velocidad variable, multicanal, control IMD | **Medidor visual de IMD / saturación ALC** en TX para modos lineales | Ventanas MDI / OCX Windows |
| 17 | **2Tone** (G3YYD) | `rttycontesting.com/downloads/2tone/` | Freeware cerrada | **No** | Máxima sensibilidad RTTY en *Selective Fading* y *Flutter*; modo DOOK | Concepto de **decodificador dual paralelo** en tablet para RTTY en condiciones extremas | Sin UI standalone, configuración por INI manual |

---

## D. Imagen Analógica y Digital (SSTV / DSSTV)

| # | App | URL / Repo | Licencia | Reusable GPLv3 | Puntos fuertes clave | Ideas a adoptar | Defectos a evitar |
|---|---|---|---|---|---|---|---|
| 18 | **MMSSTV** | `https://github.com/n5ac/mmsstv` | LGPL-3.0+ | **Sí** | Todos los modos SSTV, detección VIS, corrección *Slant*, plantillas | **Corrección de Slant arrastrando el dedo**, cámara móvil → plantilla indicativo → TX en 2 toques | Editor gráfico arcaico y calibración manual de reloj tediosa |
| 19 | **YONIQ** (EA1RCG) | `https://radiogalena.es/` | GNU LGPL | **Sí** | Evolución española de MMSSTV con CAT OmniRig, QRZ y memorias de frecuencias | **Memorias SSTV** (14.230, 7.171, 145.800 ISS, QO-100) con CAT en 1 toque + miniatura en logbook | Layout clásico heredado con botones pequeños |
| 20 | **QSSTV** | `https://github.com/ON4QZ/QSSTV` | GPL-3.0 | **Sí** | SSTV analógica + **HAMDRM (Digital SSTV)** + plantillas SVG + Hamlib | Unificar SSTV analógica + HAMDRM en un solo módulo de Imagen con galería compartida | Pestañas separadas donde se pierde de vista el audio/waterfall |
| 21 | **EasyPal / EasyPal Next** | `https://github.com/nledevil/easypal-next` | Clásico cerrada / **Next: GPL-3.0** | **Sí (Next)** | DSSTV sobre DRM con Reed-Solomon y **BSR** (pedir solo bloques faltantes) | **Barra visual de bloques recibidos** + botón 1-toque "Solicitar BSR" | UI caótica del EasyPal clásico de Windows |
| 22 | **KG-STV** | Espejos AMSAT/UBA | Freeware cerrada | **No** | Imagen digital por bloques 16×16 sobre MSK/4FSK + Viterbi (QO-100 / ISS) | Renderizado progresivo por rejilla y compresión adaptativa | Legacy Windows sin código abierto |

---

## E. Compañeros de Alertas, Mapas y Seguimiento

| # | App | URL / Repo | Licencia | Reusable GPLv3 | Puntos fuertes clave | Ideas a adoptar | Defectos a evitar |
|---|---|---|---|---|---|---|---|
| 23 | **GridTracker / GT2** | `https://gitlab.com/gridtracker.org/gridtracker2` | BSD-3-Clause | **Sí** | Mapa de grids, arcos de propagación, Greyline, Call Roster, **fan-out logging** multi-servicio | **Vista dividida en tablet** (Mapa + Decodificados), Call Roster con iconos LoTW/eQSL y fan-out offline-first | Consumo alto de Electron y sobrecarga visual de capas |
| 24 | **JTAlert** | `https://hamapps.com/` | Freeware cerrada | **No** | **Ventana de Tarjetas de Indicativos** por color, alertas TTS habladas, B4 | **Tarjetas táctiles grandes** (Bandera + Call + SNR + `NEW DXCC`/`POTA`/`LoTW`) + alertas habladas/vibración | Dependencia de ventanas múltiples y actualización manual de BD |

---

## F. Chat ARQ, Voz Digital, Packet/APRS, Winlink y SDR Multimodo

| # | App | URL / Repo | Licencia | Reusable GPLv3 | Puntos fuertes clave | Ideas a adoptar | Defectos a evitar |
|---|---|---|---|---|---|---|---|
| 25 | **VarAC** (+ VARA) | `https://www.varac-hamradio.com/` | Propietaria / Freemium | **No** | Mejor UX moderna de chat RF: burbujas, Ping SNR, QSY automático de slot, VMail, archivos | Aplicar esta UX brillante sobre **protocolos abiertos (JS8 / ARDOP / Packet)** | Dependencia de módem propietario cerrado exclusivo Windows |
| 26 | **FreeDV** (Codec 2 + RADE) | `https://github.com/freedv/rade_c` · `drowe67/codec2` | LGPL-2.1 / BSD-2 | **Sí** | Voz digital HF Codec 2 + **RADE neuronal** (calidad casi FM a SNR negativo en CPU ARM64) | Módulo de voz digital HF + feed **FreeDV Reporter** con 1-toque CAT | Configuración confusa de doble tarjeta de audio |
| 27 | **Direwolf** | `https://github.com/wb2osz/direwolf` | **GPL-2.0-or-later** *(verificado en cabeceras)* | **Sí** | Módem software TNC rey mundial: AX.25 300/1200/9600, **FX.25**, **IL2P**, APRS, KISS | Motor C para APRS/Packet + servidor KISS TCP local + medidor visual de nivel de entrada | Configuración 100% CLI de cientos de líneas |
| 28 | **UZ7HO / QtSoundModem** | `https://github.com/g8bpq/QtSoundModem` | UZ7HO cerrada / **Qt: GPL-3.0+** | **Sí (Qt)** | Waterfall visual para Packet HF 300 bps, FX.25/IL2P, satélites Packet | Waterfall táctil para Packet HF 30m + presets de satélites (ISS 145.825) | Parámetros KISS/TXDelay crípticos sin presets |
| 29 | **Pat + ardopcf** | `https://github.com/la5nta/pat` · `https://github.com/pflarue/ardop` | MIT | **Sí** | Cliente Winlink responsive + **ARDOP HF 100% abierto en C** | Correo Winlink nativo en Android (ARDOP + Packet) + selector RMS por distancia/banda + compresor de fotos | Orquestar 3 procesos manuales (ocultarlo todo bajo el capó) |
| 30 | **Winlink Express** | `https://winlink.org/` | Freeware cerrada | **No** | Plantillas HTML emergencia (ICS-213), estimador VOACAP de mejor gateway RMS, GRIB | Estimador semáforo (verde/amarillo/rojo) de mejor banda/RMS + formularios offline móviles | UI estilo Outlook 98 con múltiples ventanas inconexas |
| 31 | **SparkSDR** | `https://www.sparksdr.com/` | Propietaria cerrada | **No** | Módems digitales nativos sobre SDR sin VAC + **múltiples receptores virtuales simultáneos** | Arquitectura sin cables virtuales (pipeline directo audio/IQ → múltiples decoders) | Código cerrado, limitado a hardware SDR específico |
