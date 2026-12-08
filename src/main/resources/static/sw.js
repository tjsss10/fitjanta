/* FitJanta service worker: makes the app installable and loads the
   app shell fast. API calls always go to the network (live data). */
const CACHE = "fitjanta-v12";
const SHELL = [
    "index.html", "login.html", "home.html", "offline.html",
    "css/fitjanta.css", "js/fitjanta.js", "js/coach-content.js", "js/learn-content.js",
    "img/logo-mark.svg", "img/cursor-dumbbell.svg", "img/plate.svg",
    "img/bg-dumbbells.jpg", "img/bg-deadlift.jpg", "icons/icon-192.png"
];

self.addEventListener("install", e => {
    e.waitUntil(caches.open(CACHE).then(c => c.addAll(SHELL)).then(() => self.skipWaiting()));
});

self.addEventListener("activate", e => {
    e.waitUntil(caches.keys()
        .then(keys => Promise.all(keys.filter(k => k !== CACHE).map(k => caches.delete(k))))
        .then(() => self.clients.claim()));
});

self.addEventListener("fetch", e => {
    const req = e.request;
    const url = new URL(req.url);
    if (req.method !== "GET" || url.origin !== location.origin) return;
    if (url.pathname.startsWith("/api/") || url.pathname.startsWith("/uploads/")) return;   // always live

    // Network first so every deploy shows at once; the cache is only the offline fallback
    e.respondWith(fetch(req)
        .then(res => {
            if (res.ok) { const copy = res.clone(); caches.open(CACHE).then(c => c.put(req, copy)); }
            return res;
        })
        .catch(() => caches.match(req).then(r => r || (req.mode === "navigate" ? caches.match("offline.html") : Response.error()))));
});
