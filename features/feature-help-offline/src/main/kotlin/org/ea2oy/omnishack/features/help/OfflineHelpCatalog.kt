package org.ea2oy.omnishack.features.help

data class RadioMenuCard(
    val id: String,
    val title: String,
    val connectionType: String,
    val criticalMenus: List<String>,
    val tips: String
)

data class GlossaryEntry(
    val term: String,
    val shortExplanation: String,
    val practicalTip: String
)

data class TroubleshootingCase(
    val symptom: String,
    val likelyCauses: List<String>,
    val stepByStepFix: List<String>
)

/**
 * 100% offline Spanish knowledge base bundled directly in OmniShack (UX-MICROFEATURES-AND-HELP-SPEC §2).
 */
object OfflineHelpCatalog {

    val radioMenuCards: List<RadioMenuCard> = listOf(
        RadioMenuCard(
            id = "ic7300",
            title = "Icom IC-7300 (USB único / Hub alimentado)",
            connectionType = "USB-B → CP2102 (10C4:EA60) + PCM2901 48 kHz · CI-V 0x94 @ 115200 bps",
            criticalMenus = listOf(
                "MENU > SET > Connectors > CI-V > CI-V USB Port = Unlink from [REMOTE]",
                "MENU > SET > Connectors > CI-V > CI-V USB Baud Rate = 115200",
                "MENU > SET > Connectors > CI-V > CI-V Transceive = OFF",
                "MENU > SET > Connectors > DATA MOD = USB",
                "MENU > SET > Connectors > DATA OFF MOD = MIC,USB (permite micro físico + Voice Keyer USB)",
                "MENU > SET > Connectors > USB MOD Level = 25%–40% (ajustar para ALC ≈ 0 en FT8)"
            ),
            tips = "El IC-7300 lleva un hub USB interno: si usas un hub externo con Android, asegúrate de que sea alimentado (PD/5V) y coloca ferritas Mix 31/43 contra RFI."
        ),
        RadioMenuCard(
            id = "ic7100",
            title = "Icom IC-7100 (HF / VHF / UHF · CP2105 Dual UART)",
            connectionType = "USB mini-B → CP2105 Dual (10C4:EA70) + PCM2901 48 kHz · CI-V 0x88",
            criticalMenus = listOf(
                "En OmniShack selecciona SIEMPRE Port 0 (Enhanced) para CI-V y Port 1 (Standard) solo para Keying/GPS",
                "SET > Connectors > CI-V > CI-V Address = 88h · CI-V Transceive = OFF",
                "SET > Connectors > DATA MOD = USB",
                "SET > Connectors > USB MOD Level = 30%–40% (ALC ≈ 0)",
                "Activa TOT (Time-Out Timer) en la radio como doble seguridad ante cortes USB"
            ),
            tips = "Ideal para trabajar tanto HF (FT8/FT4/JS8) como 2m/70cm (SSTV ISS 145.800 MHz, FT8 144.174 MHz y repetidores FM/D-STAR)."
        ),
        RadioMenuCard(
            id = "mchf",
            title = "mcHF / UHSDR / Fénix (USB Compuesto STM32)",
            connectionType = "USB compuesto 0483:5732 (UAC1 48 kHz estricto + CDC-ACM FT-817)",
            criticalMenus = listOf(
                "Menú UHSDR: Audio > USB Output = Audio (NO IQ para digitales/voz)",
                "Menú UHSDR: Seleccionar entrada TX = DIG EXT / LINE / USB según firmware",
                "Audio Android SIEMPRE a 48.000 Hz (OmniShack lo fuerza automáticamente)",
                "Emulación CAT: Yaesu FT-817 con pacing 30 ms (protege el buffer STM32)"
            ),
            tips = "OmniShack protege automáticamente el audio USB del dispositivo compuesto evitando resets USB. Usa ferritas en el cable OTG en operación QRP portátil."
        ),
        RadioMenuCard(
            id = "hub_generic",
            title = "Hub USB-C (CAT USB-Serie + Tarjeta de Sonido USB Genérica)",
            connectionType = "Hub alimentado PD + FTDI/CH340/CP210x + Tarjeta C-Media/CM108",
            criticalMenus = listOf(
                "En Ajustes de Audio elige explícitamente la tarjeta USB como RX y TX (Split Routing)",
                "Si tu interfaz usa un solo canal, selecciona Izquierdo (L) o Derecho (R)",
                "Usa el botón TUNE a baja potencia para calibrar ganancia TX sin saturar ALC"
            ),
            tips = "Permite conectar además un manipulador CW K3NG o un receptor GPS USB NMEA en el mismo hub."
        ),
        RadioMenuCard(
            id = "jack_trrs",
            title = "Jack 3,5 mm / Adaptador USB-C a Jack + Splitter TRRS / Acústico",
            connectionType = "Audio interno del móvil/tablet + PTT por VOX o CAT Bluetooth",
            criticalMenus = listOf(
                "Selecciona dispositivo [Jack/TRRS] o [Interno] en Entrada y Salida",
                "Sube el volumen multimedia gradualmente hasta disparar el VOX de la emisora sin recorte",
                "En acoplamiento acústico (SWL / SSTV ISS), acerca el móvil al altavoz en entorno tranquilo"
            ),
            tips = "OmniShack usa InputPreset UNPROCESSED/VoiceRecognition para desactivar la cancelación de ruido de Android que destruye tonos digitales."
        )
    )

    val glossary: List<GlossaryEntry> = listOf(
        GlossaryEntry("ALC", "Control Automático de Nivel del transmisor.", "En FT8/FT4/PSK mantén el ALC casi a cero (0–10%) bajando la ganancia TX para no ensanchar tu señal ni generar splatter."),
        GlossaryEntry("DT", "Desfase temporal (en segundos) respecto al inicio exacto del slot UTC.", "En FT8 debe ser < ±0,5 s; en FT2 (< ±0,05 s). Toca el semáforo de Reloj para sincronizar por GPS o NTP."),
        GlossaryEntry("QSO Lock", "Candado de corresponsal activo.", "Impide que el secuenciador automático abandone un QSO a medias si entra otro llamador en un pile-up; encola al nuevo en la Cola."),
        GlossaryEntry("Hold TX", "Mantiene fija tu frecuencia de audio TX aunque toques otros decodes en RX.", "Muy recomendado tenerlo activado para evitar pisar a otras estaciones y trabajar en split."),
        GlossaryEntry("Wait & Pounce", "Espera automática a que un DX cierre su contacto actual.", "Actívalo sobre una estación ocupada: OmniShack la llamará justo cuando transmita RR73 o 73."),
        GlossaryEntry("CI-V", "Protocolo serie binario de control CAT de Icom.", "IC-7300 usa dirección 0x94 por defecto e IC-7100 usa 0x88."),
        GlossaryEntry("DME / DVGE / DEFE / FEA", "Diplomas españoles de Municipios, Vértices Geodésicos, Estaciones de Ferrocarril y Faros.", "OmniShack soporta múltiples diplomas simultáneos en un mismo QSO (tabla N:M) y exportación para GDURE/ACRACB."),
        GlossaryEntry("POTA / LLOTA / SOTA", "Activaciones portables de Parques, Lagos/Lagunas y Cumbres.", "Mínimos de activación: SOTA 4 QSOs, POTA 10 QSOs, LLOTA 10 QSOs (≤200 m orilla), WWBOTA 25 QSOs, WWFF 44 QSOs.")
    )

    val troubleshooting: List<TroubleshootingCase> = listOf(
        TroubleshootingCase(
            symptom = "Veo señales claras en la cascada pero 0 decodificaciones",
            likelyCauses = listOf("Reloj desfasado > 1,5 s", "Emisora en LSB en lugar de USB / DATA-U", "Filtro de la emisora demasiado estrecho (<2,4 kHz)"),
            stepByStepFix = listOf(
                "Comprueba el semáforo 'Reloj' arriba y pulsa Resincronizar NTP/GNSS.",
                "Comprueba el semáforo 'CAT': en 40m y 80m FT8/FT4 usan SIEMPRE USB / DATA-U (nunca LSB).",
                "Abre el filtro de recepción del equipo a 2,8–3,0 kHz y desactiva NB/NR agresivo."
            )
        ),
        TroubleshootingCase(
            symptom = "La cascada está muerta (todo negro / -90 dB)",
            likelyCauses = listOf("Dispositivo de entrada audio incorrecto", "Permiso de micrófono no concedido", "Menú DATA/USB de la radio desactivado"),
            stepByStepFix = listOf(
                "Ve a la pestaña Radio/Audio y selecciona explícitamente el dispositivo [USB] o [Jack/TRRS].",
                "En mcHF verifica Audio > USB Output = Audio; en IC-7300/7100 verifica ACC/USB Output Select = AF.",
                "Sube la ganancia digital pre-FFT (+6 a +12 dB) si el kernel Android atenúa el audio USB."
            )
        ),
        TroubleshootingCase(
            symptom = "El USB se desconecta o la pantalla táctil falla al transmitir (RFI)",
            likelyCauses = listOf("Retorno de RF por la malla del cable USB", "Hub USB sin alimentación externa"),
            stepByStepFix = listOf(
                "Pulsa la tecla física VOLUMEN ABAJO para cortar TX de inmediato (botón de pánico).",
                "Añade ferritas Mix 31/43 (3–4 vueltas) en ambos extremos del cable USB y baja potencia para probar.",
                "Con IC-7300/IC-7100 usa siempre hub USB alimentado (PD/5V)."
            )
        )
    )
}
