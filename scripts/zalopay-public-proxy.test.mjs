import test from 'node:test';
import assert from 'node:assert/strict';
import http from 'node:http';
import { once } from 'node:events';
import { createPaymentProxy } from './zalopay-public-proxy.mjs';

test('public tunnel forwards payment routes and hides workstation/account APIs', async t => {
  const received = [];
  const backend = http.createServer(async (req, res) => {
    const chunks = [];
    for await (const chunk of req) chunks.push(chunk);
    received.push({ method: req.method, url: req.url, headers: req.headers, body: Buffer.concat(chunks).toString() });
    res.writeHead(200, { 'content-type': 'application/json', 'set-cookie': 'private=1' });
    res.end('{"return_code":2}');
  });
  backend.listen(0, '127.0.0.1'); await once(backend, 'listening');
  const proxy = createPaymentProxy(backend.address().port);
  proxy.listen(0, '127.0.0.1'); await once(proxy, 'listening');
  t.after(() => { proxy.closeAllConnections(); proxy.close(); backend.closeAllConnections(); backend.close(); });
  const base = `http://127.0.0.1:${proxy.address().port}`;
  for (const route of ['/api/user/cards', '/api/wallet/topup', '/admin', '/api/reader/connect', '/api/payments/zalopay/callback/extra']) {
    assert.equal((await fetch(base + route, { method: 'POST', body: '{}' })).status, 404);
  }
  assert.equal((await fetch(base + '/api/payments/zalopay/callback')).status, 404);
  assert.equal(received.length, 0);
  const callback = await fetch(base + '/api/payments/zalopay/callback', {
    method: 'POST', headers: { authorization: 'Bearer private', cookie: 'private=1' }, body: '{"data":"original bytes"}',
  });
  assert.equal(callback.status, 200);
  assert.equal(callback.headers.get('set-cookie'), null);
  assert.equal(received[0].body, '{"data":"original bytes"}');
  assert.equal(received[0].headers.authorization, undefined);
  assert.equal(received[0].headers.cookie, undefined);
  assert.equal((await fetch(base + '/payments/zalopay/return?status=1')).status, 200);
  assert.equal(received[1].url, '/payments/zalopay/return?status=1');
  assert.equal((await fetch(base + '/api/payments/zalopay/callback', { method: 'POST', body: 'x'.repeat(32769) })).status, 413);
  assert.equal(received.length, 2);
});
