"""
极简 WebDAV 测试服务器（仅用于本机联调，勿用于生产）。

用途：在开发机上跑起来，用来验证 App 的云盘/NAS 同步功能。
模拟器访问宿主机用 10.0.2.2，所以 App 里填 http://10.0.2.2:8888/ 即可。

支持：PROPFIND（连通性检查）、GET、PUT、MKCOL。

用法：python tools/webdav_test_server.py [端口]
账号：test / test123（可用环境变量 DAV_USER / DAV_PASSWORD 覆盖）
"""

import base64
import os
import sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "_webdav_root")
USER = os.environ.get("DAV_USER", "test")
PASSWORD = os.environ.get("DAV_PASSWORD", "test123")


class WebDavHandler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, fmt, *args):  # 精简日志
        sys.stderr.write("%s - %s\n" % (self.command, self.path))

    def _authorized(self) -> bool:
        header = self.headers.get("Authorization", "")
        if not header.startswith("Basic "):
            return False
        try:
            decoded = base64.b64decode(header[6:]).decode("utf-8")
            user, _, password = decoded.partition(":")
        except Exception:
            return False
        return user == USER and password == PASSWORD

    def _require_auth(self) -> bool:
        if self._authorized():
            return True
        self.send_response(401)
        self.send_header("WWW-Authenticate", 'Basic realm="dav"')
        self.send_header("Content-Length", "0")
        self.end_headers()
        return False

    def _local_path(self) -> str:
        return os.path.join(ROOT, self.path.lstrip("/"))

    def do_PROPFIND(self):  # noqa: N802
        if not self._require_auth():
            return
        body = (
            '<?xml version="1.0" encoding="utf-8"?>'
            '<d:multistatus xmlns:d="DAV:"><d:response><d:href>%s</d:href>'
            "<d:propstat><d:prop><d:resourcetype><d:collection/></d:resourcetype>"
            "</d:prop><d:status>HTTP/1.1 200 OK</d:status></d:propstat>"
            "</d:response></d:multistatus>" % self.path
        ).encode("utf-8")
        self.send_response(207)
        self.send_header("Content-Type", "application/xml; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):  # noqa: N802
        if not self._require_auth():
            return
        path = self._local_path()
        if not os.path.isfile(path):
            self.send_response(404)
            self.send_header("Content-Length", "0")
            self.end_headers()
            return
        with open(path, "rb") as handle:
            data = handle.read()
        self.send_response(200)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def do_PUT(self):  # noqa: N802
        if not self._require_auth():
            return
        length = int(self.headers.get("Content-Length", "0"))
        data = self.rfile.read(length)
        path = self._local_path()
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "wb") as handle:
            handle.write(data)
        self.send_response(201)
        self.send_header("Content-Length", "0")
        self.end_headers()

    def do_MKCOL(self):  # noqa: N802
        if not self._require_auth():
            return
        path = self._local_path()
        if os.path.isdir(path):
            self.send_response(405)
        else:
            os.makedirs(path, exist_ok=True)
            self.send_response(201)
        self.send_header("Content-Length", "0")
        self.end_headers()


def main() -> None:
    port = int(sys.argv[1]) if len(sys.argv) > 1 else 8888
    os.makedirs(ROOT, exist_ok=True)
    server = ThreadingHTTPServer(("0.0.0.0", port), WebDavHandler)
    print(f"WebDAV 测试服务器已启动: http://127.0.0.1:{port}/  根目录: {ROOT}")
    print(f"账号: {USER} / {PASSWORD}")
    server.serve_forever()


if __name__ == "__main__":
    main()
