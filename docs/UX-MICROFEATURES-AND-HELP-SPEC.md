# Especificación de UX, Micro-Features de Comunidad y Sistema de Ayuda Completa 100% Offline

Este documento especifica el módulo `:feature-help-offline`, la ergonomía de campo/shack y las micro-features que marcan la diferencia entre una app técnica hostil y un producto fácil, confiable y querido tanto por principiantes como por operadores expertos.

---

## 1. Filosofía: Fácil desde el Minuto 1, Potente sin Techo

### 1.1 Puerta de Entrada en 3 Caminos (Onboarding < 60 segundos)
Al abrir la app por primera vez, el usuario elige sin bloqueos:
1. **"Conectar mi emisora ahora"** → Asistente guiado de 4 pasos.
2. **"Solo Escucha (SWL) / Micrófono"** → Decodifica al instante sin pedir indicativo ni CAT.
3. **"Modo Simulador / Práctica sin radio"** → Permite entrenar QSOs FT8/FT4, RTTY, CW, SSTV (ISS) o *Callsign Stacking* con señales sintéticas/WAVs internos desde el sofá antes de conectar cables.

### 1.2 Asistente de Primera Conexión en 4 Pasos (Cero jerga cruda)
1. **Perfil mínimo:** Indicativo (opcional en SWL), Locator Maidenhead (autocompletado por GPS), región IARU / país (para bandplan y guardarraíles de banda).
2. **Selección de emisora (Marca → Modelo) o conexión genérica:** Presets completos para **IC-7300, IC-7100, mcHF**, IC-705, FT-817/857/891/710/991A, Xiegu G90/X6100, QMX, Hub USB + tarjeta genérica, Splitter Jack TRRS o Mic/Altavoz + botón **Auto-detectar USB/BT** + esquema SVG offline de cableado.
3. **Audio + PTT en vivo:** Vúmetro RX visible (*"¿Se mueve la barra verde?"*), selector de PTT en lenguaje claro (*CAT recomendado / RTS-DTR / VOX*) y botón seguro **"Probar PTT 1 segundo"** con aviso previo de antena/baja potencia.
4. **Reloj + Permisos Android:** Verificación instantánea de hora (`NTP`/`GNSS`), comprobación de optimización de batería Android (botón directo a *"Sin restricciones"* para evitar Doze) y confirmación final (*"Tu IC-7300 está listo para operar"*).

### 1.3 Modo Básico vs. Modo Experto (Divulgación Progresiva)
* **Modo Básico (por defecto):** Pantalla despejada; oculta baudios, direcciones CI-V hex, splits avanzados, edición cruda de macros y filtros profundos; activa protecciones por defecto (**QSO Lock ON**, **Guardarraíl de banda/USB-DATA ON**, **TOT seguro**).
* **Modo Experto (1 toque):** Desbloquea control granular CAT/Hamlib, botones CAT definibles por el usuario (*Commander* style), texto libre, perfiles múltiples, telemetría avanzada, UDP forwarding, editor de concursos JSON y *Workspace Presets* (*Portable*, *FT8*, *Contest*, *DXing*).
* Cada pantalla permite desplegar secciones *"Avanzado ▾"* individuales sin tener que cambiar toda la app de golpe.

---

## 2. Sistema de Ayuda Completa e Interactiva 100% Offline (`:feature-help-offline`)

Todo el contenido reside en `assets/` (Markdown + SVGs vectoriales, **<2 MB totales**, bilingüe **ES / EN**) con búsqueda instantánea en SQLite FTS5 — funciona en alta montaña o en modo avión:

1. **4 Semáforos Permanentes en Cabecera (Tocar cualquiera abre su solución):**
   - **Reloj (`DT`):** Verde (`<50 ms` FT2 / `<400 ms` FT8), Ámbar, Rojo → botón 1-toque de resincronización `GNSS`/`NTP`/`DT-Sync`.
   - **Audio:** Silencio total / Nivel óptimo / Clipping-Saturación → acceso directo a ganancia y selector RX/TX.
   - **CAT / Radio:** Conectado + Frecuencia + Modo → **alerta inmediata si estás en `LSB` en vez de `USB/DATA-U`** en 40m/80m o fuera de segmento autorizado.
   - **Sistema Android:** Avisa si Doze/ahorro de batería amenaza la sesión en segundo plano.
2. **"Doctor de Estación / Pre-Flight Check" en 10 segundos:**
   - Test automatizado de 5 pasos: `(1) Permiso/Puerto USB` → `(2) Handshake CAT y modo DATA` → `(3) Nivel de ruido RX (-50 a -20 dBFS)` → `(4) Precisión de reloj` → `(5) Pulso TUNE 800 ms midiendo ALC y SWR por CAT`.
   - **Diagnóstico por síntoma ("¿Qué te pasa?"):** Flujos interactivos para *"Cascada muerta"*, *"Veo señales pero 0 decodes"*, *"No dispara PTT"*, *"Sin potencia / ALC disparado"*, *"El USB se cae al transmitir (RFI)"*.
   - Si detecta un fallo conocido en un modelo concreto, abre la solución exacta (ej.: *"En tu IC-7300 ve a `MENU > SET > Connectors > USB MOD Level` y bájalo al 30%"*).
   - **Consola CAT de diagnóstico** (muestra tramas enviadas/recibidas en texto legible) + botón **"Copiar paquete de soporte"** (modelo de teléfono, Android, radio, rutas de audio y log de handshake).
3. **Fichas Offline de Menús Internos por Emisora:**
   - Tarjetas de 1 página con los 4–6 ajustes exactos de menú de **IC-7300, IC-7100, mcHF (UHSDR), IC-705, FT-891, FT-710, FT-991A, Xiegu G90/X6100, QMX, Digirig** y **pinout TRRS de cables jack**.
4. **Ayuda Contextual `?` (Bottom Sheet sin cortar RX/TX):**
   - En cada pantalla/modo abre una guía concisa con secuencia de QSO, tiempos, colores, frecuencias estándar (con botón **"Sintonizar Rig aquí"**) y errores típicos.
5. **Atlas de Modos con "🔊 Escuchar cómo suena":**
   - Sintetiza 3 segundos reales del modo usando el propio codificador C++ de la app hacia el altavoz del móvil (0 MB de MP3s, 100% educativo).
6. **Glosario Interactivo ("Traductor de Jerga"):**
   - Términos subrayados (*ALC, DT, Fake It, Split, CI-V, UOS, REV, VIS, Slant, RSID, P2P, S2S, L2L, B2B, DME, DVGE, EDI, Cabrillo, B4, ATNO*) que muestran al tocarlos 2 frases claras + recomendación práctica.
7. **Checklists Pre-Operación Híbridas (POTA / LLOTA / SOTA / DME / Concurso):**
   - Mitad **auto-verificadas** por la app (reloj ✅, GPS/Grid ✅, catálogo de referencia cargado ✅, batería sin restricciones ✅, CAT/Audio ✅) y mitad **físicas marcables** (SWR comprobado, ferritas RF en cable USB, cable OTG de datos, batería LiFePO4, compresor OFF en digitales).

---

## 3. Micro-Features de Campo, Seguridad y Comunidad (Checklist de Excelencia)

### A. Seguridad RF y Robustez Física
- [ ] **Botón físico de pánico `PTT OFF` con tecla Volumen Abajo:** Salvavidas real cuando el retorno de RF (RFI) congela o vuelve loca la pantalla táctil capacitiva en portable.
- [ ] **Botón gigante `STOP TX` siempre accesible** + **TOT (Time-Out Timer)** visible.
- [ ] **Aislamiento estricto de audio de alertas vs. TX:** Las alertas sonoras/TTS suenan **siempre** por el altavoz del teléfono o auricular Bluetooth y **jamás** se mezclan con el dispositivo TX USB/Jack. En TX se pide `AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE` para evitar que suene un WhatsApp en 14.074 MHz.
- [ ] **Guardarraíl de banda y modo:** Aviso visual/bloqueo suave si el VFO está fuera de banda/sub-banda de la región o en `LSB` en digitales.
- [ ] **"Candado de QSO" (QSO Lock):** Impide que el modo automático abandone un QSO a medias en un pile-up.

### B. Ergonomía en Campo y Tablet
- [ ] **5 Temas Reales:** Claro, Oscuro AMOLED, **Estilo Consola Icom / Transceptor** (estética de instrumento de radio limpia y nítida, en la línea de `EA2OY/mchf-firmware-ea2oy` [Fénix] e IC-7300, con S-meter/ALC/SWR de alta legibilidad), **Alto Contraste Solar** (blanco/negro puro sin grises lavados bajo sol directo) y **Rojo Nocturno** (preserva visión nocturna).
- [ ] **Modo Bolsillo / Bloqueo Táctil** (desbloqueo manteniendo 2 s / deslizando) + **apagado automático del FFT del waterfall con pantalla apagada** (-35–45% batería).
- [ ] **Bloqueo manual de orientación (Vertical / Horizontal)** dentro de la app para evitar rotaciones accidentales y reconexiones USB.
- [ ] **Gestos de 1 pulgar en tarjetas/spots:** *Swipe derecha* = Llamar / Sintonizar CAT; *Swipe izquierda* = Añadir a Cola de Pile-up / Wait & Pounce.
- [ ] **Atajos de teclado físico (USB / Bluetooth) en Tablet y Hubs:** `F1–F8` (macros DVK/CW/RTTY/FT), `Esc` (`STOP TX`), `Espacio` (Call → Exchange) y flujo **ESM (*Enter Sends Message*)**.

### C. Inteligencia Operativa y Comunidad
- [ ] **Alertas sonoras diferenciadas + TTS opcional** (*"POTA: EA2OY en 20 metros"*, *"New DXCC"*, *"Calling You"*, *"73"*) con botón **Mute 1-toque** en cabecera.
- [ ] **Deshacer (`Undo`) QSO accidental** mediante Toast temporal + edición rápida del último QSO sin salir de la operación.
- [ ] **Tarjeta Resumen Compartible en 1 Toque (WhatsApp / Telegram / Redes):** Genera una imagen limpia con mapa gran círculo de los QSOs, total contactos, bandas/modos, DX más lejano, referencia (POTA/LLOTA/SOTA/DME), indicativo y fecha.
- [ ] **Monitor sincronizado de Balizas NCDXF/IARU** (14.100–28.200 MHz con 1-tap CAT) y **Toolkit de bolsillo** (rumbo/distancia short & long path, longitud de onda, alfabeto fonético, reloj UTC grande, índices solares).
- [ ] **Spotting Híbrido en 3 Capas:** 1º API Internet → 2º Pasarela SMS en 1 toque (1 rayita GSM sin datos) → 3º Self-Spot HF vía FT8 (SOTAmat).
