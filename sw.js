/* 玥辰汽修 · 离线缓存（发布版：站点根目录 index.html）
   首次打开后把页面与图标存进手机缓存，之后断网也能用。
   只在 https 或 localhost 下生效；用 file:// 打开时页面会自动跳过注册。 */
const CACHE = 'yuechen-qixiu-v3';
const BASE = new URL('./', self.location.href).href;
const HOME = BASE + 'index.html';
const SHELL = [
  BASE,
  HOME,
  BASE + 'manifest.webmanifest',
  BASE + 'icon-192.png',
  BASE + 'icon-512.png',
  BASE + 'icon-180.png'
];

self.addEventListener('install', (e) => {
  e.waitUntil(
    caches.open(CACHE)
      .then((c) => Promise.all(SHELL.map((u) => c.add(u).catch(() => {}))))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (e) => {
  e.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k !== CACHE).map((k) => caches.delete(k))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (e) => {
  const req = e.request;
  if (req.method !== 'GET') return;
  const url = new URL(req.url);
  if (url.origin !== self.location.origin) return;

  const isPage = req.mode === 'navigate' || (req.headers.get('accept') || '').includes('text/html');

  if (isPage) {
    /* 联网优先：在线时永远拿最新页面；断网回落到缓存 */
    e.respondWith((async () => {
      try {
        const res = await fetch(req);
        if (res && res.status === 200) {
          try {
            const c = await caches.open(CACHE);
            await c.put(HOME, res.clone());
          } catch (err) {}
        }
        return res;
      } catch (err) {
        const cached = await caches.match(HOME, { ignoreSearch: true });
        return cached || new Response('离线且无缓存，请先联网打开一次。', {
          status: 503, headers: { 'Content-Type': 'text/plain; charset=utf-8' }
        });
      }
    })());
    return;
  }

  e.respondWith((async () => {
    const cached = await caches.match(req, { ignoreSearch: true });
    if (cached) return cached;
    try {
      const res = await fetch(req);
      if (res && res.status === 200 && res.type === 'basic') {
        const c = await caches.open(CACHE);
        c.put(req, res.clone()).catch(() => {});
      }
      return res;
    } catch (err) {
      return new Response('', { status: 504 });
    }
  })());
});
