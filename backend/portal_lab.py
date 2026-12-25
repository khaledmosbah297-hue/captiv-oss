import argparse

STATE = {
    "ext_iface": "wlan0",
    "iface": "wlan0",
    "scan_iface": "wlan0",
    "ssid": "TestNetwork",
    "channel": "6",
    "template": "we",
    "handshake_path": "",
    "enable_injection_concurrent": False,
}

THEMES = {
    "we": {}, "we_fiber": {}, "vodafone": {}, "orange": {}, "orange_livebox": {},
    "etisalat": {}, "zte": {}, "zain": {}, "mobily": {}, "stc": {}, "huawei": {},
    "settings_renew": {}, "free_carriers": {}, "update_download": {},
}

def apply_cli_args() -> bool:
    parser = argparse.ArgumentParser(add_help=False)
    parser.add_argument("--non-interactive", action="store_true")
    parser.add_argument("--iface", default="")
    parser.add_argument("--ssid", default="")
    parser.add_argument("--channel", default="")
    parser.add_argument("--template", default="")
    parser.add_argument("--handshake", default="")
    parser.add_argument("--inject", action="store_true")
    args, _ = parser.parse_known_args()
    if not args.non_interactive:
        return False
    if args.iface:
        STATE["ext_iface"] = STATE["iface"] = STATE["scan_iface"] = args.iface
    if args.ssid:
        STATE["ssid"] = args.ssid
    if args.channel:
        STATE["channel"] = str(args.channel)
    if args.template in THEMES:
        STATE["template"] = args.template
    if args.handshake:
        STATE["handshake_path"] = args.handshake
    STATE["enable_injection_concurrent"] = bool(args.inject)
    return True

def interactive_setup() -> None:
    print("Placeholder interactive_setup()")

def main() -> None:
    if not apply_cli_args():
        interactive_setup()
    print("STATE:", STATE)

if __name__ == "__main__":
    main()
