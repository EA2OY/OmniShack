# Informe de Auditoría Pre-Release v1.1 (Gemini Carbon) — OmniShack (`org.ea2oy.omnishack`)

Auditoría de código real ejecutada sobre Kotlin, C++20/JNI (NDK), manifiestos Android y `bridge-server/`.

## Resumen de Hallazgos y Estado de Corrección (`v1.1.1`)

| ID | Severidad | Hallazgo | Estado |
|---|---|---|---|
| **P0-01** | P0 | Camino TX real FT8/FT4/FT2/WSPR desconectado, despacho FT2/WSPR y audio RX a JS8Call | Corregido en `v1.1.1` |
| **P0-02** | P0 | Seguridad RF: `NonCancellable` en `finally` de PTT/Oboe TX, vaciado completo del ring-buffer TX (sin truncar cola), `interpolate12kTo48k` FIR, multitrama JS8 | Corregido en `v1.1.1` |
| **P0-03** | P0 | `singleTop` + `OmniShackApplication` singleton + `configChanges` completos + cierre de `AndroidGnssClockBridge` | Corregido en `v1.1.1` |
| **P0-04** | P0 | `RadioForegroundService` (`stopService`, `START_NOT_STICKY`, `PARTIAL_WAKE_LOCK`, `CONNECTED_DEVICE`, catch `IllegalStateException`), `elapsedRealtimeNanos()` en reloj FT8, `Dispatchers.Main` en exportación | Corregido en `v1.1.1` |
| **P0-05** | P0 | No sobrescribir perfil Yaesu USB con IC-7100/7300, rechazo NanoVNA en CAT, enrutamiento CI-V `0x27` + validación de comando en `extractRigReplyPayload`, `busMutex` por comando con prioridad PTT, bucle de lectura hasta `;` en Yaesu/Kenwood y 5 B en FT-817, perfiles IC-7610/IC-9700 (`0xA2`) + filtro VID Icom `0x0C26` & CH9102, fix `DTR/RTS=False` antes de `open()` en `omnishack_rig_bridge.py` | Corregido en `v1.1.1` |
| **P0-06** | P0 | Comprobaciones `nullptr` y límites `GetArrayLength` en JNI, `SampleRateConversionQuality::Medium` en Oboe, `mutex` en `activeInputPresetName_`, cierre seguro `cancelAndJoin` antes de `release()` nativo | Corregido en `v1.1.1` |
| **P0-07** | P0 | Persistencia real de `myCallsign` y `myGrid` en `SharedPreferences`, estados IIR RX/TX separados en `MobileVoiceAudioEnhancer` y ruta real de captura micro -> DSP TX -> Oboe TX en PTT Voz Remota | Corregido en `v1.1.1` |
| **P1-01** | P1 | Evitar recomposición 60 Hz en `RigRemoteConsoleScreen` + sincronización bitmap waterfall + `inSampleSize` y Coroutine IO en carga foto SSTV + exportación QSL en `Dispatchers.Default` | Corregido en `v1.1.1` |
| **P1-02** | P1 | Objetivos táctiles `>= 48dp` en `OmniVfoInstrumentHeader`, `icon = {}` en `SegmentedButton` FT, `horizontalScroll` en `QslManagerScreen` y `RadioAudioSettingsScreen` (eliminado duplicado Turbo Baudrate) | Corregido en `v1.1.1` |
| **P1-03** | P1 | `NavigationRail` en `Medium` (`600-839dp`), `remapCoordinateSystem` en brújula de satélites + margen inferior `"S"` + `Paint.textSize` escalado por densidad + `BandMatrixBottomSheet` desplazable | Corregido en `v1.1.1` |
| **P1-Extra** | P1 | `nativeSetChannels` en caliente, reinicio RX al cambiar dispositivo USB, restaurar baudrate base al volver a Auto, Waterfall conectado a JS8/HF Clásico, exportación real GPX/CHIRP CSV + modo FM en repetidores, resaltado `B4`/`NEW DXCC` desde Logbook | Corregido en `v1.1.1` |

---

## Detalle del Informe Original de Carbon

1. **P0-01:** `FtModemDriver.prepareTxWaveformForCurrentMessage()` carecía de scheduler de slot real hacia `transmitPcm12kOverOboe`, `FT2`/`WSPR` caían en `isFt4`/`FT8`, y `startDspAudioLoop` no alimentaba `js8Controller.feedRxPcm12k`.
2. **P0-02:** `delay()` en `finally` cancelado saltaba `setPtt(false)`; `DvkAudioPlaybackSink` carecía de `finally { stopTx() }`; `writeTxSamples` no comprobaba retorno ni vaciaba el ring-buffer antes de `stopTx()`; `upsample12kTo48k` lineal en vez de `dspEngine.interpolate12kTo48k`; `transmitJs8FramesOverOboe` solo enviaba `frames.first()`.
3. **P0-03:** `MainActivity` sin `singleTop` ni singleton en `Application` podía duplicar `OmniShackController` al enchufar USB OTG o rotar/cambiar fuente.
4. **P0-04:** `RadioForegroundService.stop()` llamaba `startService` (crash API 26+), `START_STICKY` con `MICROPHONE` en API 34+, sin `PARTIAL_WAKE_LOCK`, `System.nanoTime()` en vez de `elapsedRealtimeNanos()`.
5. **P0-05:** Autodetección USB sobrescribía Yaesu CP2105/CP2102 con Icom; CI-V `0x27` sin ruteo ni comprobación de comando; `busMutex` retenido 10 comandos seguidos; `YaesuKenwoodAsciiDriver`/`YaesuFt817Driver` lectura única parcial; `IC-9700` con dirección `0x98` en vez de `0xA2`; falta VID Icom `0x0C26` y WCH `CH9102`; `omnishack_rig_bridge.py` abría puerto antes de bajar `DTR/RTS`.
6. **P0-06:** JNI sin comprobación de `nullptr` y tamaño de array; falta `SampleRateConversionQuality::Medium` en Oboe; data race en `activeInputPresetName_`; `release()` nativo antes de terminar `dspLoopJob`.
7. **P0-07:** `PTT VOZ REMOTA` sin captura de micrófono hacia Oboe TX ni estados IIR separados; `myCallsign`/`myGrid` no persistidos en `SharedPreferences`.
8. **P1-01/02/03:** Recomposición en `RigRemoteConsoleScreen`, foto SSTV sin `inSampleSize`, botones `< 48dp`, duplicado UI Turbo Baudrate, brújula satélites sin `remapCoordinateSystem` en tablets apaisadas, `"S"` cortada y `Paint.textSize` sin densidad.
