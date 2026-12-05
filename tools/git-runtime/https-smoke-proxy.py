#!/usr/bin/env python3
"""CI-only, loopback CONNECT tunnel for the public GitHub HTTPS smoke test."""
import select
import socket
import socketserver


class GithubTunnel(socketserver.StreamRequestHandler):
    def handle(self):
        self.connection.settimeout(15)
        request = self.rfile.readline(4096).split()
        if len(request) != 3 or request[:2] != [b"CONNECT", b"github.com:443"]:
            self.wfile.write(b"HTTP/1.1 403 Forbidden\r\nConnection: close\r\n\r\n")
            return
        for _ in range(64):
            line = self.rfile.readline(8192)
            if line == b"\r\n":
                break
            if not line:
                return
        else:
            return
        try:
            upstream = socket.create_connection(("github.com", 443), timeout=15)
        except OSError as exc:
            print(f"GitHub connection failed: {exc}", flush=True)
            self.wfile.write(b"HTTP/1.1 502 Bad Gateway\r\nConnection: close\r\n\r\n")
            return
        with upstream:
            self.wfile.write(b"HTTP/1.1 200 Connection Established\r\n\r\n")
            self.wfile.flush()
            upstream.settimeout(30)
            self.connection.settimeout(30)
            peers = {self.connection: upstream, upstream: self.connection}
            while True:
                ready, _, _ = select.select(list(peers), [], [], 60)
                if not ready:
                    return
                for source in ready:
                    data = source.recv(65536)
                    if not data:
                        return
                    peers[source].sendall(data)


class Server(socketserver.ThreadingTCPServer):
    allow_reuse_address = True
    daemon_threads = True


if __name__ == "__main__":
    with Server(("127.0.0.1", 18765), GithubTunnel) as server:
        print("READY", flush=True)
        server.serve_forever()
