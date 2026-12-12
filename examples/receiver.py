"""Minimal Live XP Feed receiver: prints XP gains as they arrive.

Usage:  python receiver.py [--port 8080] [--token SECRET]
Then set the plugin's Endpoint URL to http://<this computer's IP>:8080/
Standard library only; Python 3.8+.
"""

import argparse
import json
from http.server import BaseHTTPRequestHandler, HTTPServer

best = {}  # skill -> highest XP seen (XP never goes down)


def make_handler(token):
    class Handler(BaseHTTPRequestHandler):
        def do_POST(self):
            if token and self.headers.get("Authorization") != "Bearer " + token:
                self.send_response(403)
                self.end_headers()
                return
            length = int(self.headers.get("Content-Length") or 0)
            try:
                data = json.loads(self.rfile.read(length) or b"{}")
            except ValueError:
                self.send_response(400)
                self.end_headers()
                return
            self.send_response(200)
            self.end_headers()

            if data.get("online") is False:
                print("Logged out")
                return
            gains = []
            for skill, xp in data.get("skills", {}).items():
                old = best.get(skill)
                if old is None or xp > old:
                    best[skill] = xp
                    if old is not None:
                        gains.append(f"{skill} +{xp - old:,}")
            total = sum(best.values())
            print(f"{data.get('rsn')} (world {data.get('world')}): total XP {total:,}"
                  + (f"  [{', '.join(gains)}]" if gains else ""))

        def log_message(self, *args):
            pass  # keep the console quiet apart from our own prints

    return Handler


if __name__ == "__main__":
    ap = argparse.ArgumentParser(description="Print Live XP Feed updates")
    ap.add_argument("--port", type=int, default=8080)
    ap.add_argument("--token", default="", help="require this Bearer token")
    args = ap.parse_args()
    print(f"Listening on port {args.port}...")
    HTTPServer(("0.0.0.0", args.port), make_handler(args.token)).serve_forever()
