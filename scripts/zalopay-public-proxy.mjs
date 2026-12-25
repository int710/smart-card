import http from 'node:http';
import { pathToFileURL } from 'node:url';

const MAX_BODY_BYTES = 32 * 1024;
const UPSTREAM_TIMEOUT_MS = 15_000;

// Chỉ công khai callback và trang quay về, không chuyển tiếp API điều khiển trạm.
export function createPaymentProxy(backendPort = 7816) {
  return http.createServer((req, res) => {
    const path = req.url?.split('?')[0];
    const callback = req.method === 'POST' && path === '/api/payments/zalopay/callback';
    const returned = req.method === 'GET' && path === '/payments/zalopay/return';
    if (!callback && !returned) {
      req.resume();
      res.writeHead(404).end();
      return;
    }
    const chunks = [];
    let size = 0;
    req.on('data', chunk => {
      size += chunk.length;
      if (size <= MAX_BODY_BYTES) chunks.push(chunk);
      else if (!res.writableEnded) {
        chunks.length = 0;
        res.writeHead(413).end();
      }
    });
    req.on('end', () => {
      if (res.writableEnded) return;
      const body = Buffer.concat(chunks);
      const upstream = http.request({
        hostname: '127.0.0.1', port: backendPort, path: req.url, method: req.method,
        headers: { 'content-type': 'application/json', 'content-length': body.length },
        timeout: UPSTREAM_TIMEOUT_MS,
      }, reply => {
        res.writeHead(reply.statusCode ?? 502, {
          'content-type': reply.headers['content-type'] ?? 'text/plain; charset=utf-8',
          'cache-control': 'no-store',
          'x-content-type-options': 'nosniff',
        });
        reply.on('error', () => res.destroy());
        reply.pipe(res);
      });
      upstream.on('timeout', () => upstream.destroy());
      upstream.on('error', () => {
        if (!res.headersSent) res.writeHead(502);
        res.end();
      });
      res.on('close', () => upstream.destroy());
      upstream.end(body);
    });
    req.on('error', () => res.destroy());
  });
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const server = createPaymentProxy(Number(process.env.LOCKER_BACKEND_PORT ?? 7816));
  server.requestTimeout = 20000;
  server.listen(Number(process.env.LOCKER_PAYMENT_PROXY_PORT ?? 7817), '127.0.0.1', () => {
    console.log('ZaloPay callback proxy ready on loopback');
  });
}
