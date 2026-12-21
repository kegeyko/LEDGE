import argparse
import asyncio
import sys
from bleak import BleakClient, BleakScanner

LED_NAME_KEYWORDS = (
    "MELK",
    "ELK",
    "BLEDOM",
    "LED",
    "LOTUS",
    "MAGIC",
    "BJ_",
    "RGB",
    "STRIP",
    "LAMP",
    "SP1",
    "SP6",
    "DMX",
    "QHM",
    "TRIONES",
    "HAPPY",
    "SYL",
    "BLE",
)

LED_SERVICE_KEYWORDS = ("fff0", "ae00", "ffe0", "ffe5", "ffb0")

DEFAULT_WRITE_CHAR = "0000fff3-0000-1000-8000-00805f9b34fb"
DEFAULT_NOTIFY_CHAR = "0000fff4-0000-1000-8000-00805f9b34fb"


def is_likely_led(name: str, service_uuids: list[str]) -> bool:
    upper_name = (name or "").upper()
    if any(k in upper_name for k in LED_NAME_KEYWORDS):
        return True
    lower_uuids = [u.lower() for u in (service_uuids or [])]
    if any(k in u for u in lower_uuids for k in LED_SERVICE_KEYWORDS):
        return True
    return False


async def cmd_scan(timeout: float) -> None:
    print(f"Scanning for BLE devices ({timeout:.1f}s)...")
    discovered = await BleakScanner.discover(timeout=timeout, return_adv=True)
    if not discovered:
        print("No BLE devices found.")
        return

    items = list(discovered.values())
    items.sort(key=lambda pair: pair[1].rssi if pair[1].rssi is not None else -999, reverse=True)

    print(f"\nFound {len(items)} device(s):\n")
    for device, adv in items:
        name = adv.local_name or device.name or "<unknown>"
        rssi = adv.rssi
        uuids = adv.service_uuids or []
        mfg = {f"0x{k:04x}": v.hex() for k, v in (adv.manufacturer_data or {}).items()}
        marker = " [LIKELY LED]" if is_likely_led(name, uuids) else ""
        print(f"{device.address}  RSSI={rssi:>4}  Name={name}{marker}")
        if uuids:
            print(f"  Service UUIDs: {', '.join(uuids)}")
        if mfg:
            print(f"  Manufacturer Data: {mfg}")


async def cmd_inspect(address: str, timeout: float) -> None:
    print(f"Connecting to {address} (timeout={timeout:.1f}s)...")
    async with BleakClient(address, timeout=timeout) as client:
        print(f"Connected: {client.is_connected}")
        for service in client.services:
            print(f"\n[Service] {service.uuid} ({service.description})")
            for char in service.characteristics:
                props = ", ".join(char.properties)
                print(f"  [Char] {char.uuid}  props=[{props}]  desc={char.description}")
                if "read" in char.properties:
                    try:
                        val = await client.read_gatt_char(char.uuid)
                        hex_val = val.hex()
                        try:
                            text_val = val.decode("utf-8")
                            printable = "".join(c if 32 <= ord(c) < 127 else "." for c in text_val)
                        except UnicodeDecodeError:
                            printable = "<binary>"
                        print(f"         read: hex={hex_val}  text={printable!r}")
                    except Exception as exc:
                        print(f"         read error: {exc}")
                for desc in char.descriptors:
                    print(f"         [Desc] {desc.uuid} ({desc.description})")


async def cmd_test(address: str, char_uuid: str, timeout: float, subscribe_notify: bool, force_response: bool) -> None:
    target_uuid = char_uuid.lower()
    notify_uuid = DEFAULT_NOTIFY_CHAR.lower()

    print(f"Connecting to {address} (timeout={timeout:.1f}s)...")
    async with BleakClient(address, timeout=timeout) as client:
        print(f"Connected: {client.is_connected}")
        await asyncio.sleep(0.3)

        write_char = None
        notify_char = None
        for service in client.services:
            for char in service.characteristics:
                cu = char.uuid.lower()
                if cu == target_uuid:
                    write_char = char
                elif cu == notify_uuid:
                    notify_char = char

        if write_char is None:
            print(f"ERROR: Characteristic {char_uuid} not found on device.")
            sys.exit(2)

        use_response = force_response or ("write-without-response" not in write_char.properties)
        print(
            f"Using write char {write_char.uuid} "
            f"(props={write_char.properties}, response={use_response})"
        )

        def on_notify(_sender: int, data: bytearray) -> None:
            print(f"  [NOTIFY] {bytes(data).hex()}")

        notify_enabled = False
        if subscribe_notify and notify_char and ("notify" in notify_char.properties or "indicate" in notify_char.properties):
            try:
                await client.start_notify(notify_char.uuid, on_notify)
                notify_enabled = True
                print(f"Subscribed to notifications on {notify_char.uuid}")
            except Exception as exc:
                print(f"Warning: could not subscribe to {notify_char.uuid}: {exc}")

        sequence = [
            ("Power ON", "7e0404f00001ff00ef"),
            ("Red (#FF0000)", "7e070503ff000010ef"),
            ("Green (#00FF00)", "7e07050300ff0010ef"),
            ("Blue (#0000FF)", "7e0705030000ff10ef"),
            ("Brightness 30%", "7e04011e01ffff00ef"),
            ("Brightness 100%", "7e04016401ffff00ef"),
            ("Soft Cyan (#00FFFF)", "7e07050300ffff10ef"),
        ]

        try:
            for label, hex_cmd in sequence:
                payload = bytes.fromhex(hex_cmd)
                print(f"-> Sending {label}: {hex_cmd}")
                await client.write_gatt_char(write_char.uuid, payload, response=use_response)
                await asyncio.sleep(1.5)
        finally:
            if notify_enabled and notify_char:
                try:
                    await client.stop_notify(notify_char.uuid)
                except Exception:
                    pass

        print("Test sequence completed.")


async def cmd_effects(address: str, char_uuid: str, timeout: float) -> None:
    target_uuid = char_uuid.lower()
    print(f"Connecting to {address} (timeout={timeout:.1f}s)...")
    async with BleakClient(address, timeout=timeout) as client:
        print(f"Connected: {client.is_connected}")
        await asyncio.sleep(0.3)

        write_char = None
        for service in client.services:
            for char in service.characteristics:
                if char.uuid.lower() == target_uuid:
                    write_char = char
                    break

        if write_char is None:
            print(f"ERROR: Characteristic {char_uuid} not found on device.")
            sys.exit(2)

        use_response = "write-without-response" not in write_char.properties
        print(f"Using write char {write_char.uuid} (response={use_response})")

        sequence = [
            ("1. Power ON", "7e0404f00001ff00ef", 2.5),
            ("2. Mode A (0x87, sub 0x03 - classic 7-color jump)", "7e05038703ffff00ef", 2.5),
            ("3. Mode B (0x88, sub 0x03 - classic RGB crossfade)", "7e05038803ffff00ef", 2.5),
            ("4. Mode C (0x80, sub 0x03 - classic mode 0x80)", "7e05038003ffff00ef", 2.5),
            ("5. Speed Slow (10%)", "7e04020affffff00ef", 2.5),
            ("6. Speed Fast (95%)", "7e04025fffffff00ef", 2.5),
            ("7. Mode D (0x01, sub 0x06 - addressable symphony)", "7e05030106ffff00ef", 2.5),
            ("8. Mode E (0x05, sub 0x06 - addressable symphony)", "7e05030506ffff00ef", 2.5),
            ("9. Power OFF", "7e0404000000ff00ef", 2.5),
            ("10a. Power ON", "7e0404f00001ff00ef", 0.3),
            ("10b. Cyan (#00FFFF)", "7e07050300ffff10ef", 1.0),
        ]

        for label, hex_cmd, delay in sequence:
            payload = bytes.fromhex(hex_cmd)
            print(f"-> Sending {label}: {hex_cmd}")
            await client.write_gatt_char(write_char.uuid, payload, response=use_response)
            await asyncio.sleep(delay)

        print("Effects sequence completed.")


async def cmd_raw(address: str, hex_frames: list[str], char_uuid: str, timeout: float) -> None:
    target_uuid = char_uuid.lower()
    print(f"Connecting to {address} (timeout={timeout:.1f}s)...")
    async with BleakClient(address, timeout=timeout) as client:
        print(f"Connected: {client.is_connected}")
        await asyncio.sleep(0.3)

        write_char = None
        for service in client.services:
            for char in service.characteristics:
                if char.uuid.lower() == target_uuid:
                    write_char = char
                    break

        if write_char is None:
            print(f"ERROR: Characteristic {char_uuid} not found on device.")
            sys.exit(2)

        use_response = "write-without-response" not in write_char.properties
        for i, frame in enumerate(hex_frames, start=1):
            clean = frame.replace(" ", "").replace(":", "").replace("-", "")
            payload = bytes.fromhex(clean)
            print(f"-> [{i}/{len(hex_frames)}] Sending {clean}")
            await client.write_gatt_char(write_char.uuid, payload, response=use_response)
            if i < len(hex_frames):
                await asyncio.sleep(0.5)

        print("Raw send completed.")


def main() -> None:
    parser = argparse.ArgumentParser(description="BLE probe utility for Magic Lantern LED strips")
    sub = parser.add_subparsers(dest="command", required=True)

    p_scan = sub.add_parser("scan", help="Scan for nearby BLE devices")
    p_scan.add_argument("--timeout", type=float, default=8.0)

    p_inspect = sub.add_parser("inspect", help="Inspect GATT services and characteristics")
    p_inspect.add_argument("address", help="BLE device address")
    p_inspect.add_argument("--timeout", type=float, default=15.0)

    p_test = sub.add_parser("test", help="Send Magic Lantern 7E..EF verification sequence")
    p_test.add_argument("address", help="BLE device address")
    p_test.add_argument("--char", default=DEFAULT_WRITE_CHAR, help="Write characteristic UUID")
    p_test.add_argument("--timeout", type=float, default=15.0)
    p_test.add_argument("--notify", action="store_true", help="Subscribe to fff4 notifications")
    p_test.add_argument("--response", action="store_true", help="Force write-with-response")

    p_effects = sub.add_parser("effects", help="Test built-in effect, speed, and power-off commands")
    p_effects.add_argument("address", help="BLE device address")
    p_effects.add_argument("--char", default=DEFAULT_WRITE_CHAR, help="Write characteristic UUID")
    p_effects.add_argument("--timeout", type=float, default=15.0)

    p_raw = sub.add_parser("raw", help="Send one or more raw hex frames")
    p_raw.add_argument("address", help="BLE device address")
    p_raw.add_argument("frames", nargs="+", help="Hex byte frame(s)")
    p_raw.add_argument("--char", default=DEFAULT_WRITE_CHAR, help="Write characteristic UUID")
    p_raw.add_argument("--timeout", type=float, default=15.0)

    args = parser.parse_args()
    if args.command == "scan":
        asyncio.run(cmd_scan(args.timeout))
    elif args.command == "inspect":
        asyncio.run(cmd_inspect(args.address, args.timeout))
    elif args.command == "test":
        asyncio.run(cmd_test(args.address, args.char, args.timeout, args.notify, args.response))
    elif args.command == "effects":
        asyncio.run(cmd_effects(args.address, args.char, args.timeout))
    elif args.command == "raw":
        asyncio.run(cmd_raw(args.address, args.frames, args.char, args.timeout))


if __name__ == "__main__":
    main()
