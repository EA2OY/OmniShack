# Especificación de Modos Digitales y Checklist Obligatorio de "Definition of Done" (DoD)

> **Regla de hierro anti-modos vagos:** Ningún modo digital puede considerarse terminado ni pasarse al siguiente bloque hasta que **el 100% de sus criterios DoD** estén implementados, verificados en tests automáticos con WAVs reales y probados en orientaciones Smartphone + Tablet.

---

## Requisitos Comunes a TODOS los Modos (DoD Transversal)
- [ ] **Waterfall táctil acelerado (60 FPS, modo ahorro 30 FPS):** Pinch-to-zoom, paleta de colores seleccionable (Clásica, Inferno, Viridis, Escala de grises alto contraste solar), indicador visual del ancho de banda real del modo y toque directo para fijar frecuencia RX/TX.
- [ ] **Layouts adaptativos reales:** Vista optimizada para Smartphone vertical, Smartphone horizontal y Tablet horizontal (sin textos cortados ni controles minúsculos <48 dp).
- [ ] **Integración directa con Logbook + Diplomas:** Al completar un QSO se registra automáticamente con frecuencia exacta (dial + audio), modo/submodo ADIF 3.1.4+, señal SNR/RST, grid y operación activa (POTA/SOTA/DME/Concurso).
- [ ] **CAT + TOT Watchdog + Foreground Service:** Sobrevive a pantalla apagada (inmune a Android Doze), libera recursos al pausar/salir y corta TX automáticamente ante fallo o timeout.
- [ ] **Tests DSP de regresión con corpus WAV:** Suite automatizada en CI/local verificando que la tasa de decodificación no empeora entre versiones.

---

## Bloque 1 — Familia Señal Débil Síncrona (`:mode-ft`: FT8, FT4, FT2, WSPR)

### Funcionalidades obligatorias
1. **Motores C/C++ (NDK):**
   - **FT8** (ciclo 15,0 s), **FT4** (ciclo 7,5 s), **FT2** (ciclo 3,8 s, interoperable con WSJT-X Improved / MSHV / Decodium) y **WSPR** (ciclo 120 s, RX/TX con salto de banda opcional).
   - Dos perfiles de CPU seleccionables: **Rápido / Batería** y **Profundo / DX (multipasada con sustracción)**.
   - Mensajes estándar, compuestos/hash (`EA2OY/P`, indicativos no estándar), mensajes de concurso (NA/EU VHF, Field Day, RTTY Roundup) y **Fox/Hound + SuperHound** (con insignia verificada).
2. **Operación inteligente y anti-caos en pile-ups:**
   - **Auto-secuenciación configurable y predecible:** Nunca salta de corresponsal a mitad de QSO salvo orden explícita del operador.
   - **Wait & Pounce** (estilo WSJT-X Improved): esperar a que un DX cierre su QSO (`RR73`/`73`) y llamarlo en el siguiente ciclo.
   - **Cola visual de pile-up** (estilo MSHV): tocar 2–5 llamadores para trabajarlos en orden durante activaciones POTA/SOTA/DME.
   - **Auto-selección de frecuencia TX libre** (estilo JTDX) + bloqueo independiente `Hold TX Freq` + conmutador claro de slot Par/Impar.
   - **Ranking de llamadores** configurable (priorizar nuevo DXCC, nueva cuadrícula, POTA/SOTA o mejor SNR).
3. **UX Móvil y Tablet de referencia:**
   - Alternancia instantánea entre **Vista Clásica de Lista** y **Vista de Tarjetas Táctiles** (estilo JTAlert: Bandera + Indicativo + SNR + Distancia/Azimut + badges `NEW DXCC`, `NEW GRID`, `POTA`, `LoTW`, `eQSL`, `B4`).
   - **Filtros por chips de 1 toque:** `Solo CQ`, `Solo POTA/SOTA`, `Solo Nuevos DXCC/Grid`, `Ocultar B4`, `SNR > X`, `Watchlist`.
   - En **FT2 (3,8 s):** barra/anillo de cuenta atrás ultravisible + respuesta háptica sutil al avanzar cada paso del QSO.
   - **Auto-spotting off-grid por FT8:** Generador de tramas compatibles con el protocolo público **SOTAmat** (sin copiar código no licenciado) para spoteo POTA/SOTA sin cobertura móvil.
   - **Alertas sonoras / TTS / vibración** cuando entra un objetivo de la Watchlist o alguien nos llama.
   - **Emisión UDP opcional estilo WSJT-X** en red local (para enlazar GridTracker/loggers de PC si el usuario quiere).

### Checklist DoD Bloque 1
- [ ] Decodifica ≥90% respecto a WSJT-X en corpus WAV de prueba FT8 (-21 dB a +10 dB con señales solapadas).
- [ ] Decodifica y transmite FT4 (7,5 s) y FT2 (3,8 s) con DT medio <±50 ms validado en aire/bucle con IC-7300, IC-7100 y mcHF.
- [ ] WSPR RX sube spots a WSPRNet (opcional) y WSPR TX respeta tabla de frecuencias y duty-cycle.
- [ ] Probados Fox/Hound, SuperHound, Wait & Pounce, Cola de Pile-up y mensajes con `/P`.
- [ ] Cero bloqueos de PTT ni saltos erráticos de auto-secuencia en prueba de estrés de 100 ciclos.

---

## Bloque 2 — Chat de Señal Débil (`:mode-js8`: JS8 Completo)

### Funcionalidades obligatorias
1. **Motor C++ `js8core` vía JNI** (basado en `JS8Call-improved/Android-port`, GPLv3) soportando todas las velocidades: **Slow (30 s)**, **Normal (15 s)**, **Fast (10 s)**, **Turbo (6 s)**.
2. **UX de Mensajería Moderna (inspirada en VarAC sobre protocolo abierto JS8):**
   - **Lista *Heard*** ordenada por actividad/SNR con cuadrícula, distancia y antigüedad.
   - **Hilos de chat por estación y por grupo** (`@ALLCALL`, `@EMCOMM`, `@HB`, grupos personalizados) con burbujas claras y estado de envío (en cola / transmitiendo / enviado / ACK recibido).
   - **Acciones dirigidas en 1 toque** (sin escribir sintaxis críptica): `SNR?`, `GRID?`, `INFO?`, `HEARING?`, `Dejar en Buzón (MSG)`, `Relay vía...`, `Enviar posición GPS → @APRSIS`.
   - **Heartbeats automáticos** configurables (con auto-ACK opcional y respeto al canal).
   - **Bandeja de entrada (Inbox)** persistente en SQLite para mensajes *Store-and-Forward*.
3. **Layout Adaptativo:**
   - Móvil: pestañas rápidas `Chat` / `Heard` / `Actividad de banda` con waterfall colapsable arriba.
   - Tablet horizontal: vista maestro-detalle (`Heard + Grupos` a la izquierda, `Hilo de chat + Waterfall` a la derecha).

### Checklist DoD Bloque 2
- [ ] Decodificación y transmisión verificadas en Slow, Normal, Fast y Turbo contra JS8Call de escritorio.
- [ ] Heartbeat, consulta dirigida (`SNR?`/`GRID?`), Relay `A>B>C` y Buzón Inbox verificados extremo a extremo.
- [ ] Vista maestro-detalle funcional en tablet horizontal y vista compacta cómoda en móvil vertical.

---

## Bloque 3 — Modos HF Clásicos de Teclado y CW (`:mode-hf-classic`)

Basado en los módems C++ de `w1hkj/fldigi` / `VK2ETA/AndFlmsg` (GPLv3), liberados de FLTK y envueltos en una UX moderna (inspirada en DigiPan, DM-780 y MMTTY):

### Modos incluidos
* **PSK:** BPSK31, BPSK63, BPSK125 (y QPSK31/63).
* **RTTY:** 45,45 baudios / 170 Hz shift (+ presets 50/75 baudios y meteo DWD).
* **CW:** Decodificador adaptativo (banda estrecha, AFC, WPM automático) + **CW Keyer** (CI-V texto `0x17` en Icom, DTR/RTS, protocolo WinKeyer/K3NG sobre Hub USB, y síntesis de audio CW con rampa de 5 ms en Oboe para mcHF/cualquier radio).
* **Modos robustos HF / EmComm / Escucha:** **Olivia** (4/250, 8/250, 8/500, 16/500), **Contestia**, **MFSK16/32**, **THOR**, **DominoEX**, **MT63** (1000/2000), **Feld-Hell** (tira gráfica visual) y **NAVTEX / SITOR-B** (en línea con `EA2OY/LINCE-7300`).

### Funcionalidades obligatorias
- [ ] **RSID automático (RxID / TxID):** Al recibir un tono preámbulo RSID, conmuta automáticamente al modo y frecuencia exactos (con opción de pedir confirmación o cambiar directo).
- [ ] **Signal Browser multicanal táctil:** En PSK31 y RTTY, decodifica en paralelo múltiples canales de la banda de 3 kHz; tocar una línea sintoniza esa conversación al instante.
- [ ] **Toque sobre indicativo/texto RX (estilo DM-780):** Tocar un indicativo en el texto recibido rellena el QSO activo, muestra historial previo y estado de diploma/dupe.
- [ ] **Controles especialistas RTTY:** Mini-osciloscopio **XY** opcional de sintonía, botones de 1 toque **REV** (invertir Mark/Space) y **UOS** (Unshift on Space), y selector de perfil DSP (**Normal / Flutter / Débil**).
- [ ] **Barras deslizables de macros por perfil** (`DX`, `Ragchew`, `POTA/SOTA`, `Concurso`) con variables dinámicas (`<CALL>`, `<NAME>`, `<RST>`, `<MYCALL>`, `<MYGRID>`, `<MYDME>`, `<SER>`).
- [ ] **Medidor de IMD / saturación TX** para evitar sobremodulación en PSK/Olivia.

### Checklist DoD Bloque 3
- [ ] Corpus WAV real decodificado con éxito en BPSK31, RTTY (con QRM/QSB), Olivia 8/250, MFSK16, MT63, CW y Feld-Hell.
- [ ] RSID detecta y conmuta automáticamente al menos 6 modos distintos en prueba.
- [ ] CW Keyer probado por CI-V (IC-7300/7100) y por audio Oboe (mcHF).
- [ ] Signal Browser PSK31 decodificando ≥8 canales simultáneos sin caída de FPS en waterfall.

---

## Bloque 4 — Imagen Analógica y Digital (`:mode-sstv`: SSTV + HAMDRM)

Basado en `xdsopl/robot36` (0BSD, RX) + `olgamiller/SSTVEncoder2` (Apache-2.0, TX) + extracción HAMDRM de `ON4QZ/QSSTV` / `easypal-next` (GPLv3):

### Funcionalidades obligatorias
- [ ] **SSTV Analógica RX y TX:** Robot 36/72, Martin M1/M2, Scottie S1/S2/DX, PD50/90/120/160/180/240 (crítico **PD120 para ISS**), Wraase SC2-180.
- [ ] **Detección automática de cabecera VIS** + botón de pausa/escucha explícito (evitando falsos disparos continuos con ruido).
- [ ] **Corrección de inclinación (*Slant*) con gesto táctil:** Arrastrar una línea guía sobre un borde inclinado de la imagen para recalibrar y enderezarla al instante.
- [ ] **Flujo rápido de cámara y plantillas TX:** Elegir foto de galería o sacar foto en campo → aplicar plantilla personalizable con `<MYCALL>`, `<MYGRID>`, `<RST>`, `<CALL>` → transmitir en 2 toques (o exportar a WAV).
- [ ] **Memorias de frecuencias SSTV** con sintonía CAT de 1 toque (14.230, 7.171, 21.340, 28.680, 145.800 ISS, QO-100).
- [ ] **Galería integrada vinculada al Logbook:** Guardar imagen recibida asociada al QSO + compartir directo vía Android Share.
- [ ] **Digital SSTV (HAMDRM — Fase 4b):** Recepción/transmisión DRM con barra visual de segmentos recibidos y botón **BSR** (*Bad Segment Request*).

### Checklist DoD Bloque 4
- [ ] Recepción limpia verificada con WAVs reales de **ISS PD120**, Martin M1, Scottie S1 y Robot 36.
- [ ] Transmisión SSTV generada por la app decodificada correctamente por MMSSTV/QSSTV/Robot36 externo.
- [ ] Corrección táctil de *slant* y guardado en galería + asociación al QSO verificados.

---

## Bloque 5 — Voice Keyer (DVK) (`:mode-voicekeyer`)
Ver especificación detallada en [HARDWARE-AND-AUDIO-SPEC.md](./HARDWARE-AND-AUDIO-SPEC.md#3-especificación-del-voice-keyer-dvk-híbrido-mode-voicekeyer).
- [ ] Probado en modo CI-V nativo (`0x28 0x00`) con IC-7300 e IC-7100.
- [ ] Probado en modo Audio DSP Oboe con mcHF, tarjeta USB genérica y jack 3,5 mm.
- [ ] Aborto <15 ms, Auto-CQ con cuenta atrás, grabación *on-the-fly* con *auto-trim* y filtro 300–2700 Hz verificados.

---

## Bloque 6 — Expansión Avanzada (Voz Digital HF, Paquete/Winlink y Satélites)
Se implementarán como módulos independientes una vez consolidados los Bloques 1–5:
1. **`:mode-freedv`:** Voz digital HF **FreeDV** (Codec 2 700D/700E/1600) y **RADE V1/V2 neuronal** (`drowe67/codec2` + `drowe67/radae`), con feed en vivo de *FreeDV Reporter* y conmutador guiado de micro/auriculares vs. USB Radio.
2. **`:mode-packet-winlink`:** TNC software **APRS / AX.25 (300/1200 bps) + FX.25 + IL2P** (`direwolf` / `QtSoundModem`), servidor **KISS TCP local** y cliente **Winlink** nativo sobre **ARDOP** (`ardopcf`) + Packet + formularios offline ICS/emergencia + compresor de adjuntos.
3. **`:feature-satellites` (Suite Completa de Satélites Radioaficionados — Ver [research/10-satelites-radioaficionados.md](research/10-satelites-radioaficionados.md)):**
   - **Motor Orbital Offline SGP4/SDP4** en Kotlin puro (basado en `rt-bishop/Look4Sat`, GPL-3.0-or-later) alimentado por **CelesTrak GP JSON** (soportando NORAD ≥100.000) + catálogo runtime **SatNOGS DB** (consumo HTTP/caché usuario, sin empotrar CC BY-SA en código) + semáforo en vivo **AMSAT Live OSCAR Status API v1** (y reporte rápido *Heard/Worked*) + alertas de rovers **Hams.at** con detección automática de **NEW VUCC GRID** y publicación autenticada.
   - **Puntería y Visualización:** Lista de pasadas con AOS/TCA/LOS/elevación/eclipse solar, **Radar Polar 2D Compose** (cero recomposiciones a 60 Hz) con brújula compensada por declinación magnética real (`GeomagneticField` WMM), **AR Sky View** opcional (CameraX), **feedback háptico al alinear Yagi portátil** y mapa de huella mutua.
   - **Perfiles Satelitales Específicos:**
     - **LEO FM:** tonos CTCSS, botón dedicado **"Armar SO-50 (74.4 Hz · 2 s)"**, **alerta automática de eclipse AO-91** (no transmitir en sombra), tabla de 5 memorias (pasos 5 kHz) para Dual-HT sin CAT y presets destacados **AMSAT-EA** (`SO-127`, `SO-131`, futuros PocketQubes).
     - **LEO Lineales (SSB / CW / FT4 / FT2):** transpondedores invertidos (RS-44, JO-97, CAS-4A/B, XW-2, FO-29, AO-7) y no invertidos con seguimiento automático del giro manual del VFO (*User Tune Tracking*) y enlace directo a `:mode-ft` (FT4/FT2 satélite) y `:mode-hf-classic` (CW).
     - **ISS (ARISS):** presets 1-toque para **SSTV PD120** (`145.800` + Doppler CAT), APRS digipeater (`145.825`) y repetidor FM cruzado (`145.990` PL 67.0 → `437.800`).
     - **QO-100 (Es'hail-2 — Geoestacionario 25.9°E):** bandplan NB visual (250 kHz), offsets LNB/transverter configurables (`9750 MHz` / `144→2400 MHz`), alerta **LEILA**, enlace rápido WebSDR BATC/Goonhilly y *Beacon Lock* software en fase avanzada.
     - **Meteorología y Telemetría:** tracking de **Meteor-M2-3 / Meteor-M2-4 LRPT** (con integración **SatDump Android** GPL-3.0 vía SDR USB-OTG; nota: NOAA-15/18/19 APT analógicos fueron retirados definitivamente en jun–ago 2025), digipeaters (**IO-117 Greencube**, **SONATE-2**) y red **TinyGS (LoRa)**.
   - **Quick-Log Satélite y Grabador de Pase:** entrada de QSO en 1 mano con `PROP_MODE=SAT`, `SAT_NAME` oficial LoTW, `SAT_MODE`, `BAND/BAND_RX`, `FREQ/FREQ_RX` reales post-offset, `VUCC_GRIDS`/`MY_VUCC_GRIDS` + grabación WAV/OGG opcional del pase + seguimiento VUCC/GridMaster.
   - **Checklist DoD `:feature-satellites`:**
     - [ ] Propagador SGP4/SDP4 validado contra vectores Vallado/CelesTrak (<0,1° Az/El y <5 Hz Doppler a 435 MHz).
     - [ ] Doppler CAT verificado en simulador IC-7100 half-duplex (congelación en TX + umbral anti-saturación) e IC-9700 full-duplex (`0x25` sin *VFO swap*, respeto a restricción `0x26` en Satellite Mode).
     - [ ] Controlador de rotor Az/El probado en mock `rotctld` TCP (`4533`) y serie virtual (`GS-232A/B`, `EasyComm II/III`, `SPID ROT2PROG`) con *deadband* y *flip mode* 180°.
     - [ ] Round-trip ADIF 3.1.4+ satélite (LEO + QO-100 con offsets + `VUCC_GRIDS`) validado contra reglas LoTW/eQSL.
