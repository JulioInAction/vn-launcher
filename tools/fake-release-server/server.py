#!/usr/bin/env python3
"""
Servidor de pruebas para «Descargar e instalar»: se hace pasar por GitHub y anuncia una release 9.9.9
con un «instalador» de mentira (datos al azar) y su .sha256.

    python3 tools/fake-release-server/server.py            # huella correcta
    BAD=1 python3 tools/fake-release-server/server.py      # huella que no coincide

y se arranca la app apuntando a él (ver docs/handoff.md, «Probar la interfaz»):

    -Dvnlauncher.updates.url=http://127.0.0.1:8765/latest

El instalador pesa 12 MB y se sirve a 1,5 MB/s: tarda unos 8 segundos, lo justo para ver el progreso
y probar «Cancelar». Cambiando SIZE y RATE se alarga o se acorta.
"""
import hashlib
import json
import os
import time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = 8765
SIZE = 12 * 1024 * 1024
RATE = 1.5 * 1024 * 1024  # bytes por segundo
NAME = "VN-Launcher-9.9.9.exe"
BASE = f"http://127.0.0.1:{PORT}"

DATA = os.urandom(SIZE)
GOOD_HASH = hashlib.sha256(DATA).hexdigest()
BAD = os.environ.get("BAD") == "1"


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def reply(self, body: bytes):
        self.send_response(200)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        if self.path == "/latest":
            self.reply(json.dumps({
                "tag_name": "v9.9.9",
                "html_url": "https://github.com/JulioInAction/vn-launcher/releases/tag/v9.9.9",
                "assets": [
                    {"name": NAME, "browser_download_url": f"{BASE}/download/{NAME}", "size": SIZE},
                    {"name": NAME + ".sha256", "browser_download_url": f"{BASE}/download/{NAME}.sha256", "size": 88},
                ],
            }).encode())
        elif self.path == f"/download/{NAME}.sha256":
            self.reply(f"{'0' * 64 if BAD else GOOD_HASH}  {NAME}\n".encode())
        elif self.path == f"/download/{NAME}":
            self.send_response(200)
            self.send_header("Content-Length", str(SIZE))
            self.end_headers()
            chunk = 128 * 1024
            try:
                for i in range(0, SIZE, chunk):
                    self.wfile.write(DATA[i:i + chunk])
                    self.wfile.flush()
                    time.sleep(chunk / RATE)
            except (BrokenPipeError, ConnectionResetError):
                pass  # la app canceló la descarga
        else:
            self.send_response(404)
            self.end_headers()


if __name__ == "__main__":
    print(f"Release de mentira en {BASE}/latest ({'huella MALA' if BAD else 'huella correcta'})")
    ThreadingHTTPServer(("127.0.0.1", PORT), Handler).serve_forever()
