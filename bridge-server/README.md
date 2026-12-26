# OmniShack Rig Bridge Server (`GPL-3.0-or-later`)

Puente ultraligero multiplataforma (Windows / Linux / Raspberry Pi) para emisoras sin puerto Ethernet nativo como la **Icom IC-7300 MK1** (o **IC-7100**), pensado para eliminar cuellos de botella en el envío del espectro RF (`0x27 0x00`) hacia **OmniShack Android**.

## Configuración recomendada en la IC-7300 MK1
1. `SET > Connectors > CI-V > CI-V USB Baud Rate`: **`115200`** (o **`230400` / `460800`** con el mod de firmware EA2OY).
2. `CI-V USB Port`: **`Unlink from [REMOTE]`**.
3. `CI-V Transceive`: **`ON`**.
4. `CI-V Output (for ANT)`: **`OFF`**.

## Uso rápido
```bash
pip install pyserial
python omnishack_rig_bridge.py --port COM4 --baud 115200 --civ 0x94 --android-ip 192.168.1.50 --udp-port 50010
```
Luego, en **OmniShack** (móvil o Honor MagicPad 4):
- Abre **Mode Deck → Consola Remota SDR (Icom / Yaesu)**.
- Pulsa **`Bridge PC UDP`** para recibir el espectro RF a máxima fluidez con super-resolución **Catmull-Rom 1024 px**.
