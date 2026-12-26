# Auditoría Implacable UX/HMI y Especificación de Rediseño Flagship — OmniShack v2 ("Shack Tactical Instrument UI")

**Autor:** Gemini Carbon (High) — Principal Android UX/UI Designer & Ham Radio HMI Architect  
**Fecha:** 2026-12-26  
**Dispositivos objetivo:**
1. **Smartphone:** POCO (Android 16, `Compact`, operación a 1 pulgar en campo POTA/SOTA).
2. **Tablet Flagship:** **Honor MagicPad 4** (12.3" OLED, `3000 × 1920 px`, relación **3:2**, **144 Hz**, `~1440 × 960 dp` Landscape / `~960 × 1440 dp` Portrait).

---

## 1. Diagnóstico Crítico de la UI v0.1–v0.5 (12 Defectos Resueltos en HMI v2)
1. **Iconografía ASCII (`"TRX"`, `"LOG"`, `"RIG"`, `"?"`)** pese a tener `material-icons-extended` compilado → sustituida íntegramente por `Icons.Rounded.*`.
2. **Sopa de 17–27 `FilterChip`s horizontales** mezclando modos, bandas y bloqueo de bolsillo encima de la operación → eliminada con **`OmniModeDeckSheet`**, **`BandMatrixBottomSheet` (3×5, 13 bandas)** y **`FtFilterBottomSheet`**.
3. **VFO invisible** (truncado a `"14074k"` en `10.sp` y `"OFF"` sin CAT, sin alerta visible de `LSB` ni reloj UTC) → sustituido por **`OmniVfoInstrumentHeader`** con frecuencia tabular gigante (`14.074.00 MHz`), alerta activa `LSB`, reloj UTC en vivo y medidor calibrado.
4. **Waterfall sin Panadapter, baja resolución (`256×96`), escala falsa y ausente en JS8/PSK/RTTY/SSTV** → evolucionado a **`OmniSpectrumWaterfallDock`** (`512×144` bins + Panadapter 2D + Peak Hold + regla RF/AF exacta + banderolas flotantes estilo SkyRoof + arrastre táctil con lupa y háptica + compartido en todos los modos espectrales).
5. **`STOP TX` intermitente de `36.dp` y `Modo Bolsillo` desbloqueable por 1 roce** → botón permanente `≥48×48.dp` en 3 estados (`RX / ARMED / TX`) + **`PocketLockGuardOverlay`** con pulsación mantenida de `2.0 s` y anillo circular de progreso.
6. **Colores hardcodeados que rompen `RED_NIGHT` / `PURE_SUN_CONTRAST` y tipografía sin `tnum`** → **`LocalOmniRadioColors`** (5 paletas semánticas completas) + **`OmniShackTypography`** con `fontFeatureSettings = "tnum, zero"` (cero barrado `Ø` y dígitos fijos sin baile horizontal).
7. **Desaprovechamiento de la Honor MagicPad 4 (12.3" 3:2 144 Hz)** → **`OmniTabletCockpitLayout`** tri-panel simultáneo (`Panel A` modo activo | `Panel B` QSO/controles | `Panel C` sidecar plegable con Mini-Logbook FLE / Satélite / Balizas NCDXF + atajos teclado físico `F1–F8` / `ESC`).
8. **Pantallas especialistas sin feedback visual directo** → Monitor **SSTV 4:3** en vivo con rejilla de *Slant*, Radar Polar **Look4Sat** con puntos cardinales `N/E/S/O` + arco de pase `AOS→TCA→LOS` + Dual-VFO Doppler, **Vista previa WYSIWYG 140×90 mm** y **Selector visual de etiqueta A4 clicable** en QSL Manager, chips de *tokens* parseados en tiempo real en **`OmniFastLogBar`**, y **Pads Broadcast DVK** con modo seguro Aire vs. Grabación.

---

## 2. Plan de Implementación Ejecutado (P0 + P1 + P2)
* **P0 (Cimientos & Cabecera Instrumento):** `OmniRadioSemanticColors`, `OmniShackTypography` (`tnum, zero`), `OmniHaptics`, `OmniVfoInstrumentHeader` + `OmniCalibratedMeters`, `OmniModeDeckSheet`, `BandMatrixBottomSheet`, `PocketLockGuardOverlay` (2 s hold), `Icons.Rounded.*` en `NavigationBar` y `NavigationRail`.
* **P1 (Espectro HD + Cockpit MagicPad 4 + FT8/DVK):** `WaterfallBitmapStore` (`512×144` + `smoothedSpectrumBins` + `peakHoldBins`), `OmniSpectrumWaterfallDock` (Panadapter 2D + Peak Hold + Regla RF/AF exacta + Banderolas SkyRoof + arrastre con lupa), `OmniTabletCockpitLayout` tri-panel 3:2 con sidecar Mini-Logbook/Satélite/Balizas, `FtModeRenderer` v2 (`SegmentedButton`, `FtFilterBottomSheet`, `FtTacticalDecodeCard` con badges DXCC/POTA/B4 y stepper 6 fases), `VoiceKeyerScreen` v2 estilo consola broadcast.
* **P2 (Pantallas Especialistas):** `SstvScreen` v2 con monitor 4:3 + rejilla *Slant*, `SatelliteTrackerScreen` v2 con puntos cardinales + arco `AOS→TCA→LOS` + Dual-VFO Doppler, `QslManagerScreen` v2 con preview WYSIWYG 140×90 mm + selector visual de cuadrícula A4 clicable, `LogbookTabScreen` v2 con chips de *tokens* FLE en vivo, y `ContextualModeHelpSheet` (`?` sin cortar RX/TX).
