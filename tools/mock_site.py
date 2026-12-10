"""Stand-in for the two GT Playground 1.16.0 endpoints, for testing the app on the emulator
(the app reaches the PC as http://10.0.2.2:8765). Serves patch files from a local folder; never a ROM.

  python tools/mock_site.py D:\\ROMS
"""
import hashlib, http.server, json, os, struct, sys, zlib

ROOT = sys.argv[1]
PORT = 8765
GAMES = [  # id, file in ROOT, name, version, system, rom name
    (123, "Gokinjo_Boukentai_EN_v1.0.8.bps", "Gokinjo Boukentai", "v1.0.8", "snes", "Gokinjo Boukentai (Japan).sfc"),
]

def entry(gid, fname, name, ver, system, rom_name, host):
    data = open(os.path.join(ROOT, fname), "rb").read()
    src_crc = tgt_crc = ""
    src_size = 0
    if data[:4] in (b"BPS1", b"UPS1"):
        s, t, _ = struct.unpack("<III", data[-12:])
        src_crc, tgt_crc = "%08X" % s, "%08X" % t
        pos, n, shift = 4, 0, 1
        while True:
            x = data[pos]; pos += 1; n += (x & 0x7F) * shift
            if x & 0x80: break
            shift <<= 7; n += shift
        src_size = n
    sha = hashlib.sha256(data).hexdigest()
    return data, {
        "id": gid, "name": name, "title": f"{name} English Patch ({system.upper()}) {ver}", "version": ver,
        "system": system, "thumb": "", "link": "https://gametranslate.us/", "date": "2026-11-19",
        "rom": {"crc32": src_crc, "size": src_size, "name": rom_name},
        "patch": {"format": fname.rsplit(".", 1)[1].lower(), "target_crc32": tgt_crc, "size": len(data), "sha256": sha,
                  "url": f"http://{host}/wp-json/gt/v1/app-patch/{gid}?v={sha[:12]}"},
    }

class H(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        host = self.headers.get("Host", f"10.0.2.2:{PORT}")
        built = {g[0]: entry(*g, host) for g in GAMES}
        path = self.path.split("?")[0]
        if path == "/wp-json/gt/v1/app-catalog":
            body = json.dumps({"version": 1, "generated": "now", "games": [e for _, e in built.values()]}).encode()
            self.send_response(200); self.send_header("Content-Type", "application/json"); self.send_header("Cache-Control", "public, max-age=600")
        elif path.startswith("/wp-json/gt/v1/app-patch/") and int(path.rsplit("/", 1)[1]) in built:
            body = built[int(path.rsplit("/", 1)[1])][0]
            self.send_response(200); self.send_header("Content-Type", "application/octet-stream")
        else:
            body = json.dumps({"code": 404, "message": "This game has no patch for the app."}).encode()
            self.send_response(404); self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body))); self.end_headers(); self.wfile.write(body)
        print(self.command, self.path, len(body), flush=True)

http.server.ThreadingHTTPServer(("127.0.0.1", PORT), H).serve_forever()
