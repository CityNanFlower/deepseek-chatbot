/* DeepSeek Chatbot service worker.
 * 只缓存同源应用壳；跨域请求（DeepSeek API 等）一律放行，绝不缓存或改写。
 * 导航 network-first（离线回退到壳）；带 contenthash 的 /static/ 资源 cache-first。
 * 其余同源请求（dev HMR 等）走默认网络，保证开发期热更新不受影响。
 */
const CACHE = 'dsc-shell-v1'
const SHELL = ['./', './manifest.webmanifest', './icons/icon-192.png', './icons/icon-512.png']

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches
      .open(CACHE)
      .then((cache) => cache.addAll(SHELL))
      .then(() => self.skipWaiting())
  )
})

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) => Promise.all(keys.filter((k) => k !== CACHE).map((k) => caches.delete(k))))
      .then(() => self.clients.claim())
  )
})

const networkFirstNavigation = async (request) => {
  const cache = await caches.open(CACHE)
  try {
    const response = await fetch(request)
    if (response.ok) cache.put('./', response.clone())
    return response
  } catch {
    const cached = await cache.match('./')
    if (cached) return cached
    throw new Error('offline and no shell cached')
  }
}

const cacheFirstStatic = async (request) => {
  const cache = await caches.open(CACHE)
  const cached = await cache.match(request)
  if (cached) return cached
  const response = await fetch(request)
  if (response.ok) cache.put(request, response.clone())
  return response
}

self.addEventListener('fetch', (event) => {
  const request = event.request
  if (request.method !== 'GET') return
  const url = new URL(request.url)
  // 跨域（API / CDN）不接管，保持原生网络行为
  if (url.origin !== self.location.origin) return
  if (request.mode === 'navigate') {
    event.respondWith(networkFirstNavigation(request))
    return
  }
  if (url.pathname.includes('/static/')) {
    event.respondWith(cacheFirstStatic(request))
  }
})
