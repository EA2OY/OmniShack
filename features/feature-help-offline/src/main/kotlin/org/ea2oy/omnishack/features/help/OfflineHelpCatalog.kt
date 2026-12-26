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
 * Manual técnico offline en español redactado bajo normas ASD-STE100 adaptadas a radioafición:
 * - Frases cortas en voz activa (máximo una instrucción por paso).
 * - Terminología de radio unívoca (CAT, CI-V, PTT, ALC, SWR, VFO, USB-D, Oboe).
 * - Modo imperativo directo en procedimientos y diagnóstico sin adjetivos superfluos.
 */
object OfflineHelpCatalog {

    val radioMenuCards: List<RadioMenuCard> = listOf(
        RadioMenuCard(
            id = "ic7300",
            title = "Icom IC-7300 (USB único o Hub alimentado)",
            connectionType = "USB-B -> CP2102 (10C4:EA60) + PCM2901 48 kHz · CI-V 0x94 @ 115200 bps",
            criticalMenus = listOf(
                "Abre MENU > SET > Connectors > CI-V > CI-V USB Port y selecciona Unlink from [REMOTE].",
                "Ajusta CI-V USB Baud Rate a 115200.",
                "Ajusta CI-V Transceive en OFF.",
                "Ajusta DATA MOD en USB.",
                "Ajusta DATA OFF MOD en MIC,USB para operar micrófono físico y Voice Keyer USB.",
                "Ajusta USB MOD Level entre 25 % y 40 % para mantener el ALC próximo a cero en FT8."
            ),
            tips = "El IC-7300 incorpora un hub USB interno. Si conectas un hub externo al móvil o tablet, usa alimentación externa PD/5V y coloca ferritas Mix 31 o 43 contra retorno de RF."
        ),
        RadioMenuCard(
            id = "ic7100",
            title = "Icom IC-7100 (HF / VHF / UHF · CP2105 Dual UART)",
            connectionType = "USB mini-B -> CP2105 Dual (10C4:EA70) + PCM2901 48 kHz · CI-V 0x88",
            criticalMenus = listOf(
                "Selecciona Port 0 (Enhanced) para control CI-V. Reserva Port 1 (Standard) para Keying o GPS.",
                "Ajusta SET > Connectors > CI-V > CI-V Address en 88h y CI-V Transceive en OFF.",
                "Ajusta SET > Connectors > DATA MOD en USB.",
                "Ajusta SET > Connectors > USB MOD Level entre 30 % y 40 % (ALC próximo a cero).",
                "Activa el temporizador TOT en el transceptor como protección adicional ante cortes USB."
            ),
            tips = "Cubre operación HF (FT8, FT4, JS8) y bandas de 2 m / 70 cm (SSTV ISS en 145,800 MHz, FT8 en 144,174 MHz y repetidores FM)."
        ),
        RadioMenuCard(
            id = "ic7300_scope",
            title = "Icom IC-7300 MK1 / MK2 / IC-705 / IC-7610 / IC-9700 — Espectro RF 0x27",
            connectionType = "CI-V 0x27 0x00 (475 bins -> Catmull-Rom 1024 px) · 115,2k a 921,6k bps",
            criticalMenus = listOf(
                "En IC-7300 MK1 ajusta CI-V USB Baud Rate a 115200 (o 230400 / 460800 / 921600 si usas firmware modificado).",
                "Ajusta CI-V USB Port = Unlink from [REMOTE] y CI-V Output (for ANT) = OFF.",
                "Conecta por USB-OTG directo o ejecuta bridge-server/omnishack_rig_bridge.py en un PC hacia el puerto UDP 50010.",
                "En IC-7300 MK2, IC-705, IC-7610 (0x98) e IC-9700 (0xA2) usa la red Ethernet o Wi-Fi en UDP 50001."
            ),
            tips = "OmniShack reconstruye los 475 puntos del espectro CI-V a 1024 columnas mediante interpolación cúbica Catmull-Rom."
        ),
        RadioMenuCard(
            id = "yaesu_all",
            title = "Yaesu Modernos (FTX-1, FT-710, FTDX10/101, FT-991A) y Veteranos (FT-891/817/857/897)",
            connectionType = "CP2105 Dual UART + Audio USB (modernos) o CAT USB + Tarjeta de sonido aparte (veteranos)",
            criticalMenus = listOf(
                "En FTX-1, FT-710, FTDX10 y FT-991A ajusta CAT RATE = 38400 bps, MODE = DATA-U y DATA MOD SOURCE = REAR/USB.",
                "En FT-891, FT-450D, FTDX1200, FT-817, FT-857 y FT-897 conecta el cable CAT USB y la tarjeta de audio en un hub OTG.",
                "Antes de pulsar Conectar en Radio/Audio, selecciona primero tu perfil Yaesu en la lista de emisoras.",
                "En Topología de Audio elige Hub + Tarjeta Aparte y asigna los dispositivos de Entrada RX y Salida TX."
            ),
            tips = "Los modelos FT-817, FT-818, FT-857 y FT-897 emplean CAT binario de 5 bytes. Los modelos recientes y FT-891/FT-450D/FTDX3000 emplean CAT ASCII."
        ),
        RadioMenuCard(
            id = "mchf",
            title = "mcHF / UHSDR / Fénix (USB Compuesto STM32)",
            connectionType = "USB compuesto 0483:5732 (UAC1 48 kHz + CDC-ACM FT-817)",
            criticalMenus = listOf(
                "En el menú UHSDR ajusta Audio > USB Output = Audio (no selecciones IQ).",
                "Selecciona la entrada de transmisión DIG EXT, LINE o USB según la versión de firmware.",
                "Mantén el muestreo de audio a 48.000 Hz.",
                "Usa el perfil mcHF / UHSDR (emulación FT-817 con espaciado CAT de 30 ms)."
            ),
            tips = "OmniShack reclama solo las interfaces serie CDC y evita reinicios USB que desconectan el códec UAC1."
        ),
        RadioMenuCard(
            id = "hub_generic",
            title = "Hub USB-C (CAT USB-Serie + Tarjeta de Sonido USB Genérica)",
            connectionType = "Hub alimentado PD + FTDI / CH340 / CH9102 / CP210x + Tarjeta CM108 / C-Media",
            criticalMenus = listOf(
                "En Radio/Audio selecciona la tarjeta USB tanto en Entrada RX como en Salida TX.",
                "Si la interfaz cablea un solo canal, selecciona RX/TX LEFT o RIGHT según el esquema.",
                "Pulsa TUNE a baja potencia y ajusta la ganancia TX hasta leer ALC mínimo."
            ),
            tips = "Un hub PD alimentado permite conectar a la vez CAT serie, audio USB y un receptor GPS NMEA."
        ),
        RadioMenuCard(
            id = "ea_ure_fediea",
            title = "Diplomas y Concursos España: URE, FEDI-EA, POTA, LLOTA, SOTA y DME",
            connectionType = "Entrada rápida WinURECon / FLE + Catálogo offline Cerca de mí",
            criticalMenus = listOf(
                "Soporte de referencias múltiples por QSO: DME, DVGE, DCE, DEFE, FEA, POTA, SOTA, LLOTA y WWFF.",
                "Soporte de actividades URE, FEDI-EA / EURAO y clasificación de tarjetas QSL para bureau IARU / URE / EuroBureauQSL.",
                "Exportación directa a ADIF 3.1.4, Cabrillo 3.0, EDI REG1TEST, SOTA CSV v2, QDURE y KML."
            ),
            tips = "Escribe una línea compacta en Entrada Rápida (ejemplo: EA2OY 59 48020 o F5ABC 59 JN18 ES-0123) para registrar sin cambiar de campo."
        ),
        RadioMenuCard(
            id = "jack_trrs",
            title = "Jack 3,5 mm / Adaptador USB-C a Jack + Splitter TRRS / Acústico",
            connectionType = "Audio interno del terminal + PTT por VOX o CAT Bluetooth",
            criticalMenus = listOf(
                "Selecciona el dispositivo [Jack/TRRS] o [Interno] en Entrada RX y Salida TX.",
                "Aumenta el volumen multimedia paso a paso hasta activar el VOX sin distorsión.",
                "En modo acústico (SWL o SSTV ISS), coloca el micrófono del terminal frente al altavoz del receptor."
            ),
            tips = "El motor Oboe solicita el perfil UNPROCESSED con respaldo VoiceRecognition para evitar cancelación de ruido de Android sobre tonos digitales."
        )
    )

    val glossary: List<GlossaryEntry> = listOf(
        GlossaryEntry(
            term = "ALC",
            shortExplanation = "Control Automático de Nivel en transmisión.",
            practicalTip = "Mantén la lectura de ALC entre 0 % y 10 % en modos digitales reduciendo la ganancia TX para evitar espurias."
        ),
        GlossaryEntry(
            term = "DT",
            shortExplanation = "Diferencia de tiempo en segundos respecto al inicio del ciclo UTC.",
            practicalTip = "Mantén DT por debajo de ±0,5 s en FT8 y ±0,1 s en FT2. Pulsa el LED C superior para sincronizar NTP o GNSS."
        ),
        GlossaryEntry(
            term = "QSO Lock",
            shortExplanation = "Bloqueo del corresponsal en curso durante la secuencia automática.",
            practicalTip = "Activa QSO Lock en pile-ups para completar el contacto activo sin saltar a otro llamador."
        ),
        GlossaryEntry(
            term = "Hold TX",
            shortExplanation = "Fijación de la frecuencia de audio de transmisión.",
            practicalTip = "Mantén Hold TX activado para transmitir en un canal libre mientras cambias la frecuencia de recepción."
        ),
        GlossaryEntry(
            term = "Wait & Pounce",
            shortExplanation = "Llamada automática al finalizar el QSO de una estación ocupada.",
            practicalTip = "Arma Wait & Pounce sobre un corresponsal DX: la app inicia la llamada cuando recibe RR73 o 73."
        ),
        GlossaryEntry(
            term = "CI-V",
            shortExplanation = "Bus serie binario de control CAT de Icom.",
            practicalTip = "Direcciones por defecto: IC-7300 = 0x94, IC-7100 = 0x88, IC-705 = 0xA4, IC-7610 = 0x98, IC-9700 = 0xA2."
        ),
        GlossaryEntry(
            term = "DME / DVGE / DEFE / FEA",
            shortExplanation = "Diplomas españoles de Municipios, Vértices Geodésicos, Estaciones y Faros.",
            practicalTip = "Un mismo QSO admite varias referencias simultáneas y genera ficheros compatibles con GDURE y QDURE."
        ),
        GlossaryEntry(
            term = "POTA / LLOTA / SOTA",
            shortExplanation = "Programas de activación portable en parques, lagos y cumbres.",
            practicalTip = "Mínimos válidos de activación: SOTA 4 QSOs, POTA 10 QSOs, LLOTA 10 QSOs, WWBOTA 25 QSOs, WWFF 44 QSOs."
        )
    )

    val troubleshooting: List<TroubleshootingCase> = listOf(
        TroubleshootingCase(
            symptom = "La cascada muestra trazas limpias pero no aparecen decodificaciones",
            likelyCauses = listOf(
                "Reloj del terminal desfasado más de 1,5 s respecto a UTC.",
                "Transceptor en banda lateral LSB en lugar de USB o DATA-U.",
                "Ancho de filtro de recepción menor de 2,4 kHz o NR/NB agresivo."
            ),
            stepByStepFix = listOf(
                "Abre Doctor y pulsa Resincronizar NTP/GNSS.",
                "Verifica el modo del equipo: FT8, FT4, FT2 y JS8 operan siempre en USB o DATA-U en todas las bandas.",
                "Abre el filtro de FI entre 2,8 kHz y 3,0 kHz y desactiva NB y NR."
            )
        ),
        TroubleshootingCase(
            symptom = "La cascada permanece negra y el nivel RX indica -90 dBFS",
            likelyCauses = listOf(
                "Dispositivo de entrada de audio incorrecto.",
                "Permiso de micrófono denegado en Android.",
                "Salida de audio USB desactivada en el menú del transceptor."
            ),
            stepByStepFix = listOf(
                "Abre Radio/Audio y selecciona el dispositivo [USB] o [Jack/TRRS] en Entrada RX.",
                "Comprueba en mcHF Audio > USB Output = Audio; en Icom comprueba ACC/USB Output Select = AF.",
                "Aumenta la pre-ganancia RX entre +6 dB y +12 dB si el nivel sigue bajo."
            )
        ),
        TroubleshootingCase(
            symptom = "El puerto USB se desconecta o la pantalla responde mal durante TX (RFI)",
            likelyCauses = listOf(
                "Retorno de RF por la pantalla del cable USB.",
                "Hub USB sin alimentación externa estable."
            ),
            stepByStepFix = listOf(
                "Pulsa la tecla física Volumen Abajo para cortar el PTT de inmediato.",
                "Enrolla 3 o 4 vueltas del cable USB en ferritas Mix 31 o 43 en ambos extremos.",
                "Reduce la potencia RF de prueba y alimenta el hub USB con fuente externa de 5 V."
            )
        )
    )
}
