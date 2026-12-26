#!/usr/bin/env python3
"""
OmniShack Rig Bridge Server (GPL-3.0-or-later)
Ultra-low-latency USB-to-LAN/Wi-Fi Bridge for Icom IC-7300 MK1 (no Ethernet), IC-7100, and Yaesu rigs!

Features:
- Connects to Icom IC-7300 MK1 at 115200 bps (or Turbo 230400/460800/921600 bps with EA2OY firmware mod!)
- Enables CI-V Scope Data Output (0x27 0x10 0x01 + 0x27 0x11 0x01) with zero polling collisions
- Reassembles all 11 CI-V sub-packets (475 bins) locally and blasts compact 498-byte `OMNI` UDP frames
  directly to OmniShack Android (which applies Catmull-Rom 1024px super-resolution + 60/120 Hz smoothing).

Usage:
  pip install pyserial
  python omnishack_rig_bridge.py --port COM4 --baud 115200 --civ 0x94 --android-ip 192.168.1.50 --udp-port 50010
"""

import argparse
import socket
import struct
import sys
import time

try:
    import serial
except ImportError:
    print("Install pyserial first: pip install pyserial", file=sys.stderr)
    sys.exit(1)


def bcd_to_int(b: int) -> int:
    return ((b >> 4) & 0x0F) * 10 + (b & 0x0F)


def decode_civ_bcd_freq(buf: bytes, offset: int) -> int:
    freq = 0
    mult = 1
    for i in range(5):
        v = buf[offset + i]
        freq += (v & 0x0F) * mult
        mult *= 10
        freq += ((v >> 4) & 0x0F) * mult
        mult *= 10
    return freq


def build_civ_frame(rig_addr: int, ctrl_addr: int, payload: bytes) -> bytes:
    return bytes([0xFE, 0xFE, rig_addr & 0xFF, ctrl_addr & 0xFF]) + payload + bytes([0xFD])


def run_bridge(port: str, baud: int, civ_addr: int, android_ip: str, udp_port: int):
    ctrl_addr = 0xE0
    udp = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    print(f"[OmniShack Bridge] Opening {port} @ {baud} bps (CI-V 0x{civ_addr:02X}) -> UDP {android_ip}:{udp_port}")

    # CRITICAL RF SAFETY: Pre-configure DTR=False, RTS=False BEFORE opening port so USB-Send never pulses TX!
    ser = serial.Serial()
    ser.port = port
    ser.baudrate = baud
    ser.timeout = 0.05
    ser.dtr = False
    ser.rts = False
    ser.open()

    with ser:
        # Enable Scope display + Scope wave output on IC-7300 / IC-705 / IC-7610
        ser.write(build_civ_frame(civ_addr, ctrl_addr, bytes([0x27, 0x10, 0x01])))
        time.sleep(0.05)
        ser.write(build_civ_frame(civ_addr, ctrl_addr, bytes([0x27, 0x11, 0x01])))

        rx_buf = bytearray()
        bins = bytearray(475)
        received_divs = set()
        center_mode = 1
        start_freq = 14_049_000
        end_freq = 14_099_000
        sweeps = 0
        t_stat = time.time()

        try:
            while True:
                chunk = ser.read(512)
                if not chunk:
                    continue
                rx_buf.extend(chunk)
                if len(rx_buf) > 4096:
                    del rx_buf[:-2048]

                while True:
                    s_idx = rx_buf.find(b"\xfe\xfe")
                    if s_idx < 0:
                        # Preserve a trailing 0xFE in case the 0xFE 0xFE preamble split across reads
                        if rx_buf and rx_buf[-1] == 0xFE:
                            del rx_buf[:-1]
                        else:
                            rx_buf.clear()
                        break
                    if s_idx > 0:
                        del rx_buf[:s_idx]
                    e_idx = rx_buf.find(b"\xfd", 4)
                    if e_idx < 0:
                        break
                    frame = bytes(rx_buf[: e_idx + 1])
                    del rx_buf[: e_idx + 1]

                    if len(frame) < 7 or frame[3] != civ_addr:
                        continue
                    payload = frame[4:-1]
                    if len(payload) >= 6 and payload[0] == 0x27 and payload[1] == 0x00:
                        div_num = bcd_to_int(payload[3])
                        div_max = max(1, bcd_to_int(payload[4]))
                        if div_num == 1 and len(payload) >= 17:
                            received_divs.clear()
                            received_divs.add(1)
                            center_mode = 1 if payload[5] == 0x00 else 0
                            f1 = decode_civ_bcd_freq(payload, 6)
                            f2 = decode_civ_bcd_freq(payload, 11)
                            if center_mode:
                                start_freq = max(0, f1 - f2)
                                end_freq = f1 + f2
                            else:
                                start_freq = f1
                                end_freq = max(f1 + 1000, f2)
                        elif 2 <= div_num <= div_max:
                            slice_off = (div_num - 2) * 50
                            data = payload[5:]
                            end_off = min(475, slice_off + len(data))
                            bins[slice_off:end_off] = data[: end_off - slice_off]
                            received_divs.add(div_num)
                            if div_num == div_max and len(received_divs) >= div_max:
                                pkt = struct.pack(">4sBQQH", b"OMNI", center_mode, start_freq, end_freq, 475) + bytes(bins)
                                udp.sendto(pkt, (android_ip, udp_port))
                                sweeps += 1
                                now = time.time()
                                if now - t_stat >= 5.0:
                                    fps = sweeps / (now - t_stat)
                                    print(f"[OmniShack Bridge] Streaming {fps:.1f} fps ({start_freq/1e6:.3f}..{end_freq/1e6:.3f} MHz)")
                                    sweeps = 0
                                    t_stat = now
        except KeyboardInterrupt:
            print("\n[OmniShack Bridge] Stopping scope output cleanly...")
            ser.write(build_civ_frame(civ_addr, ctrl_addr, bytes([0x27, 0x11, 0x00])))


if __name__ == "__main__":
    p = argparse.ArgumentParser(description="OmniShack IC-7300 MK1 / Icom USB-to-LAN Scope Bridge (GPLv3)")
    p.add_argument("--port", required=True, help="Serial port (e.g. COM4 or /dev/ttyUSB0)")
    p.add_argument("--baud", type=int, default=115200, help="Baudrate (115200 standard; 230400/460800/921600 turbo mod)")
    p.add_argument("--civ", default="0x94", help="Icom CI-V address (0x94 IC-7300, 0xA4 IC-705, 0x98 IC-7610)")
    p.add_argument("--android-ip", required=True, help="IP address of your Android phone/tablet")
    p.add_argument("--udp-port", type=int, default=50010, help="Target UDP port in OmniShack Rig Remote")
    args = p.parse_args()
    run_bridge(args.port, args.baud, int(args.civ, 0), args.android_ip, args.udp_port)
