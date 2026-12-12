"""Serves the APKs in the build folder to the BlackBerry over the USB link.

    python serve.py <host> <port> <build folder>
"""
import html
import http.server
import os
import sys
import urllib.parse

host, port, folder = sys.argv[1], int(sys.argv[2]), sys.argv[3]


def apks():
    return sorted(f for f in os.listdir(folder) if f.lower().endswith('.apk'))


class Handler(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        path = urllib.parse.unquote(self.path.split('?')[0])
        if path in ('/', '/index.html'):
            links = ''.join('<p><a href="/%s">Tải %s</a></p>' % (urllib.parse.quote(f), html.escape(f))
                            for f in apks())
            page = ('<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width">'
                    '<title>Encore Flash</title></head><body style="font-family:sans-serif;padding:12px">'
                    '<h2>Encore Flash</h2>%s</body></html>' % links)
            self.send(page.encode('utf-8'), 'text/html; charset=utf-8')
        elif path[1:] in apks():
            with open(os.path.join(folder, path[1:]), 'rb') as f:
                self.send(f.read(), 'application/vnd.android.package-archive', path[1:])
        else:
            self.send_error(404)

    def send(self, body, ctype, filename=None):
        self.send_response(200)
        self.send_header('Content-Type', ctype)
        self.send_header('Content-Length', str(len(body)))
        if filename:
            self.send_header('Content-Disposition', 'attachment; filename="%s"' % filename)
        self.end_headers()
        self.wfile.write(body)


http.server.ThreadingHTTPServer((host, port), Handler).serve_forever()
