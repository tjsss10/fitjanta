/* =====================================================================
   FITJANTA shared app logic
   Every page loads this file after Bootstrap.
   ===================================================================== */

const FJ = (() => {

    const USER_KEY = "fitjantaUser";

    // ------------------------------------------------------------------
    // Session
    // ------------------------------------------------------------------

    function user() {
        try {
            return JSON.parse(localStorage.getItem(USER_KEY));
        } catch (e) {
            return null;
        }
    }

    function setUser(u) {
        if (u) localStorage.setItem(USER_KEY, JSON.stringify(u));
    }

    function logout() {
        localStorage.removeItem(USER_KEY);
        window.location.href = "login.html";
    }

    function requireUser() {
        const u = user();
        if (!u || !u.id) {
            window.location.replace("login.html");
            throw new Error("Not logged in");
        }
        return u;
    }

    async function refreshUser() {
        const u = user();
        if (!u) return null;
        try {
            const fresh = await api("/api/users/" + u.id);
            if (fresh && fresh.deactivated) { logout(); return null; }
            setUser(fresh);
            return fresh;
        } catch (e) {
            if (e.status === 404) logout();
            return u;
        }
    }

    // ------------------------------------------------------------------
    // API helper: JSON in, JSON out, readable error messages
    // ------------------------------------------------------------------

    // On the Vercel copy, phones talk to the Render server directly (their own
    // connection), instead of all users sharing Vercel's proxy.
    const API_BASE = /\.vercel\.app$/.test(location.hostname) ? "https://fitjanta.onrender.com" : "";

    /** Photos stored on the server ("/uploads/...") load from the API server too. */
    function withBase(data) {
        if (!API_BASE || data == null) return data;
        if (typeof data === "string") return data.startsWith("/uploads/") ? API_BASE + data : data;
        if (Array.isArray(data)) return data.map(withBase);
        if (typeof data === "object") {
            for (const k of Object.keys(data)) data[k] = withBase(data[k]);
        }
        return data;
    }

    async function api(path, options = {}) {
        const init = { method: options.method || "GET", headers: {} };
        if (options.form) {
            init.body = options.form;
        } else if (options.body !== undefined) {
            init.headers["Content-Type"] = "application/json";
            init.body = JSON.stringify(options.body);
        }

        let response;
        try {
            response = await fetch(API_BASE + path, init);
        } catch (e) {
            const err = new Error("Can't reach the FitJanta server. Check your Wi-Fi.");
            err.status = 0;
            throw err;
        }

        const text = await response.text();
        let data = null;
        try { data = text ? JSON.parse(text) : null; } catch (e) { data = text; }

        // A web page instead of data (e.g. a hosting "too many requests" or security check)
        const looksLikePage = typeof data === "string" && /^\s*<(!doctype|html)/i.test(data);
        if (looksLikePage || response.status === 429 || response.status === 503 && !(data && data.message)) {
            const err = new Error(response.status === 429 || looksLikePage
                ? "FitJanta's server is busy right now. Please try again in a minute."
                : "FitJanta is waking up. Please try again in a few seconds.");
            err.status = response.status || 503;
            throw err;
        }

        if (!response.ok) {
            const message = (data && data.message) || (typeof data === "string" && data.length < 300 && data) || "Something went wrong.";
            const err = new Error(message);
            err.status = response.status;
            throw err;
        }
        return withBase(data);
    }

    // ------------------------------------------------------------------
    // UI helpers
    // ------------------------------------------------------------------

    function esc(value) {
        return String(value ?? "").replace(/[&<>"']/g, c => ({
            "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;"
        }[c]));
    }

    function initials(name) {
        const parts = String(name || "?").trim().split(/\s+/);
        return ((parts[0] || "?")[0] + (parts.length > 1 ? parts[parts.length - 1][0] : "")).toUpperCase();
    }

    const AVATAR_GRADIENTS = [
        "linear-gradient(135deg,#F6E2A0,#9C7623)",
        "linear-gradient(135deg,#3A3A40,#121214)",
        "linear-gradient(135deg,#B23A48,#5C1A22)",
        "linear-gradient(135deg,#7FCB9B,#2E6B4A)",
        "linear-gradient(135deg,#9DB8C9,#3F5A6B)",
        "linear-gradient(135deg,#A98FD6,#4A3A6E)"
    ];

    // Avatar: profile photo if the user has one, otherwise coloured initials
    function avatar(name, size = 40, ring = false, url = null) {
        let hash = 0;
        for (const ch of String(name || "")) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
        const bg = AVATAR_GRADIENTS[hash % AVATAR_GRADIENTS.length];
        const el = url
            ? `<img class="avatar avatar-img" src="${esc(url)}" alt="${esc(name)}" style="--s:${size}px;background:${bg}" loading="lazy">`
            : `<span class="avatar" style="--s:${size}px;background:${bg}">${esc(initials(name))}</span>`;
        return ring ? `<span class="avatar-ring">${el}</span>` : el;
    }

    // Avatar for a user object ({ name, avatarUrl })
    function avatarOf(u, size = 40, ring = false) {
        return avatar(u && u.name, size, ring, u && (u.avatarUrl || u.userAvatar));
    }

    // Link to a user's profile (your own profile page for yourself)
    function profileHref(userId) {
        const me = user();
        return me && me.id === userId ? "profile.html" : "user.html?id=" + userId;
    }

    function colorFor(id) {
        const palette = ["#D4AF37", "#A98FD6", "#7FCB9B", "#9DB8C9", "#E6C77A", "#C0495A", "#6E8FD8", "#C98B4E"];
        return palette[Math.abs(Number(id) || 0) % palette.length];
    }

    function distanceKm(lat1, lon1, lat2, lon2) {
        const R = 6371, toRad = d => d * Math.PI / 180;
        const dLat = toRad(lat2 - lat1), dLon = toRad(lon2 - lon1);
        const a = Math.sin(dLat / 2) ** 2 + Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLon / 2) ** 2;
        return R * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    function fmtDistance(km) {
        if (km == null) return "";
        return km < 1 ? Math.round(km * 1000) + " m" : (Math.round(km * 10) / 10) + " km";
    }

    function timeAgo(value) {
        if (!value) return "";
        const date = new Date(value);
        const s = Math.floor((Date.now() - date.getTime()) / 1000);
        if (s < 45) return "just now";
        if (s < 3600) return Math.floor(s / 60) + "m ago";
        if (s < 86400) return Math.floor(s / 3600) + "h ago";
        if (s < 604800) return Math.floor(s / 86400) + "d ago";
        return date.toLocaleDateString(undefined, { day: "numeric", month: "short" });
    }

    function greeting() {
        const h = new Date().getHours();
        if (h < 5) return "Good night";
        if (h < 12) return "Good morning";
        if (h < 17) return "Good afternoon";
        return "Good evening";
    }

    function fmt(n) {
        return Number(n || 0).toLocaleString("en-IN");
    }

    function brand(size = "") {
        return `<a href="home.html" class="brand ${size}">
                    <img src="img/logo-mark.svg" alt="">
                    <span class="wordmark">FIT<span>JANTA</span></span>
                </a>`;
    }

    // Bottom tab bar
    function nav(active) {
        const items = [
            ["home", "home.html", "bi-house-door-fill", "Home"],
            ["food", "food.html", "bi-egg-fried", "Food AI"],
            ["feed", "feed.html", "bi-images", "Feed"],
            ["post", "new-post.html", "bi-plus-lg", ""],
            ["map", "map.html", "bi-geo-alt-fill", "Map"],
            ["challenges", "challenges.html", "bi-flag-fill", "Challenges"],
            ["coach", "coach.html", "bi-lightning-charge-fill", "Coach"]
        ];
        const html = items.map(([key, href, icon, label]) => key === "post"
            ? `<a href="${href}" class="nav-plus" aria-label="New post"><span><i class="bi ${icon}"></i></span></a>`
            : `<a href="${href}" class="${key === active ? "active" : ""}"><i class="bi ${icon}"></i>${label}</a>`
        ).join("");
        const el = document.createElement("nav");
        el.className = "bottom-nav";
        el.innerHTML = html;
        document.body.appendChild(el);
    }

    // ------------------------------------------------------------------
    // Sound effects: synthesised with the Web Audio API (no audio files).
    // Low, warm, metallic tones that feel like a premium gym, not a game.
    // ------------------------------------------------------------------
    const sound = (() => {
        let ctx = null, master = null, verb = null, noiseBuf = null;
        const KEY = "fjSound";
        const enabled = () => { try { return localStorage.getItem(KEY) !== "off"; } catch (e) { return true; } };
        const setEnabled = on => { try { localStorage.setItem(KEY, on ? "on" : "off"); } catch (e) { /* ignore */ } };

        // Audio graph: voices -> master (compressor, gentle limiter) -> speakers,
        // with a short "small room" reverb send so sounds feel physical, not beepy.
        function ac() {
            if (!ctx) {
                const AC = window.AudioContext || window.webkitAudioContext;
                if (!AC) return null;
                ctx = new AC();
                const comp = ctx.createDynamicsCompressor();
                comp.threshold.value = -18; comp.knee.value = 12; comp.ratio.value = 4;
                comp.attack.value = 0.002; comp.release.value = 0.12;
                master = ctx.createGain();
                master.gain.value = 0.9;
                master.connect(comp).connect(ctx.destination);

                // Small-room impulse response made from decaying noise
                const len = Math.floor(ctx.sampleRate * 0.45);
                const ir = ctx.createBuffer(2, len, ctx.sampleRate);
                for (let ch = 0; ch < 2; ch++) {
                    const d = ir.getChannelData(ch);
                    for (let i = 0; i < len; i++) d[i] = (Math.random() * 2 - 1) * Math.pow(1 - i / len, 3.2);
                }
                const conv = ctx.createConvolver();
                conv.buffer = ir;
                verb = ctx.createGain();
                verb.gain.value = 0.22;
                verb.connect(conv).connect(master);

                noiseBuf = ctx.createBuffer(1, ctx.sampleRate, ctx.sampleRate);
                const n = noiseBuf.getChannelData(0);
                for (let i = 0; i < n.length; i++) n[i] = Math.random() * 2 - 1;
            }
            if (ctx.state === "suspended") ctx.resume();
            return ctx;
        }

        /** A pitched voice with a fast attack and natural exponential decay. */
        function voice({ f, f2 = null, at = 0, dur = 0.1, type = "sine", vol = 0.1, wet = 0, glide = null, pan = 0 }) {
            const c = ac(); if (!c) return;
            const t = c.currentTime + at;
            const o = c.createOscillator(), g = c.createGain();
            o.type = type;
            o.frequency.setValueAtTime(f, t);
            if (f2) o.frequency.exponentialRampToValueAtTime(f2, t + (glide || dur));
            g.gain.setValueAtTime(0.0001, t);
            g.gain.exponentialRampToValueAtTime(vol, t + 0.003);
            g.gain.exponentialRampToValueAtTime(0.0001, t + dur);
            let out = g;
            if (pan && c.createStereoPanner) { const p = c.createStereoPanner(); p.pan.value = pan; g.connect(p); out = p; }
            o.connect(g);
            out.connect(master);
            if (wet) { const s = c.createGain(); s.gain.value = wet; out.connect(s).connect(verb); }
            o.start(t); o.stop(t + dur + 0.05);
        }

        /** A filtered burst of noise: clicks, taps, swishes. */
        function burst({ at = 0, dur = 0.02, vol = 0.05, type = "bandpass", freq = 2000, q = 1, freq2 = null, wet = 0 }) {
            const c = ac(); if (!c) return;
            const t = c.currentTime + at;
            const src = c.createBufferSource(), f = c.createBiquadFilter(), g = c.createGain();
            src.buffer = noiseBuf;
            f.type = type; f.Q.value = q;
            f.frequency.setValueAtTime(freq, t);
            if (freq2) f.frequency.exponentialRampToValueAtTime(freq2, t + dur);
            g.gain.setValueAtTime(0.0001, t);
            g.gain.exponentialRampToValueAtTime(vol, t + 0.002);
            g.gain.exponentialRampToValueAtTime(0.0001, t + dur);
            src.connect(f).connect(g).connect(master);
            if (wet) { const s = c.createGain(); s.gain.value = wet; g.connect(s).connect(verb); }
            src.start(t, Math.random() * 0.5); src.stop(t + dur + 0.02);
        }

        const SOUNDS = {
            // Crisp, soft "pop" like a premium phone keyboard
            tap: () => {
                voice({ f: 1250, f2: 520, dur: 0.045, vol: 0.07, glide: 0.03 });
                burst({ dur: 0.012, vol: 0.05, type: "highpass", freq: 3500 });
            },
            // Main buttons: a solid mechanical "thock" with a hint of room
            press: () => {
                voice({ f: 210, f2: 92, dur: 0.11, vol: 0.16, glide: 0.07, wet: 0.5 });
                voice({ f: 640, f2: 300, dur: 0.035, type: "triangle", vol: 0.04 });
                burst({ dur: 0.018, vol: 0.06, freq: 2400, q: 0.9, wet: 0.3 });
            },
            // Like: a bubbly rising pop with a gold sparkle
            like: () => {
                voice({ f: 420, f2: 980, dur: 0.11, vol: 0.11, glide: 0.08 });
                voice({ f: 2093, at: 0.05, dur: 0.35, vol: 0.035, wet: 0.8, pan: -0.2 });
                voice({ f: 3136, at: 0.09, dur: 0.3, vol: 0.025, wet: 0.8, pan: 0.2 });
            },
            // Save / bookmark: soft paper swish + click
            save: () => {
                burst({ dur: 0.09, vol: 0.04, freq: 900, freq2: 4200, q: 1.2 });
                voice({ f: 880, f2: 660, at: 0.07, dur: 0.06, vol: 0.06 });
            },
            // Follow: warm two-note "yes"
            follow: () => {
                voice({ f: 587.33, dur: 0.16, type: "triangle", vol: 0.08, wet: 0.4 });
                voice({ f: 880, at: 0.08, dur: 0.28, type: "triangle", vol: 0.08, wet: 0.5 });
            },
            // Achievements: shimmering bell arpeggio (C6 E6 G6 C7)
            success: () => {
                [1046.5, 1318.5, 1568, 2093].forEach((f, i) => {
                    voice({ f, at: i * 0.075, dur: 0.9 - i * 0.1, vol: 0.06, wet: 0.9, pan: (i - 1.5) * 0.15 });
                    voice({ f: f * 2.01, at: i * 0.075, dur: 0.25, vol: 0.015, wet: 0.6 });
                });
                voice({ f: 130.8, dur: 0.25, vol: 0.08, f2: 120 });
            },
            // Errors: muted low double knock, never harsh
            error: () => {
                voice({ f: 196, f2: 150, dur: 0.1, vol: 0.1, glide: 0.08 });
                voice({ f: 164.8, f2: 120, at: 0.12, dur: 0.14, vol: 0.1, glide: 0.1 });
            },
            // Tabs and chips: a tiny, clean tick
            tick: () => {
                voice({ f: 2400, f2: 1900, dur: 0.02, vol: 0.03 });
                burst({ dur: 0.008, vol: 0.025, type: "highpass", freq: 5000 });
            },
            // Switches: a two-step latch
            toggle: () => {
                voice({ f: 1400, f2: 900, dur: 0.03, vol: 0.05 });
                voice({ f: 1800, f2: 1300, at: 0.045, dur: 0.03, vol: 0.05 });
            }
        };

        function play(name) {
            if (!enabled()) return;
            try { (SOUNDS[name] || SOUNDS.tap)(); } catch (e) { /* audio unavailable */ }
        }

        // One listener for the whole app: every button and link gets a sound
        document.addEventListener("click", e => {
            const el = e.target.closest("button, a, .chip, label[for], [data-sound], input[type=checkbox]");
            if (!el || el.disabled) return;
            if (el.dataset.sound === "none") return;
            const name = el.dataset.sound
                || (el.matches("input[type=checkbox]") ? "toggle"
                    : el.classList.contains("btn-grad") || el.classList.contains("btn-lime") ? "press"
                    : el.classList.contains("chip") || el.matches("[data-bs-toggle='pill'], .nav-link, [role='tab']") ? "tick" : "tap");
            play(name);
            if (name === "tap" || name === "press") { try { navigator.vibrate && navigator.vibrate(name === "press" ? 12 : 6); } catch (err) { /* ignore */ } }
        }, true);

        return { play, enabled, setEnabled };
    })();

    function toast(message, type = "info") {
        if (type === "error") sound.play("error");
        let box = document.getElementById("fjToasts");
        if (!box) {
            box = document.createElement("div");
            box.id = "fjToasts";
            box.className = "toast-container position-fixed top-0 start-50 translate-middle-x p-3";
            box.style.zIndex = 2100;
            document.body.appendChild(box);
        }
        const icons = { success: "bi-check-circle-fill text-lime", error: "bi-exclamation-circle-fill text-pink", info: "bi-stars text-orange" };
        const el = document.createElement("div");
        el.className = "toast fj-toast align-items-center";
        el.setAttribute("role", "status");
        el.innerHTML = `<div class="d-flex align-items-center gap-2 px-3 py-2">
                <i class="bi ${icons[type] || icons.info} fs-5"></i>
                <div class="flex-grow-1 small fw-semibold">${esc(message)}</div>
            </div>`;
        box.appendChild(el);
        const t = bootstrap.Toast.getOrCreateInstance(el, { delay: 2800 });
        el.addEventListener("hidden.bs.toast", () => el.remove());
        t.show();
    }

    function haptic() {
        if (navigator.vibrate) navigator.vibrate(12);
    }

    // Animated number counter
    function countUp(el, to, duration = 900) {
        if (!el) return;
        const from = 0;
        const start = performance.now();
        const step = now => {
            const p = Math.min(1, (now - start) / duration);
            const eased = 1 - Math.pow(1 - p, 3);
            el.textContent = fmt(Math.round(from + (to - from) * eased));
            if (p < 1) requestAnimationFrame(step);
        };
        requestAnimationFrame(step);
    }

    // Full-screen XP celebration with confetti
    function celebrate(title, subtitle = "") {
        haptic();
        const overlay = document.createElement("div");
        overlay.className = "celebrate";
        overlay.innerHTML = `<div class="burst px-4">
                <div class="xp text-grad">${esc(title)}</div>
                <div class="fw-semibold mt-1">${esc(subtitle)}</div>
                <div class="small text-muted mt-3">Tap to continue</div>
            </div>`;
        document.body.appendChild(overlay);

        sound.play("success");
        const colors = ["#F6E2A0", "#D4AF37", "#9C7623", "#F4EFE6", "#B23A48", "#E6C77A"];
        for (let i = 0; i < 60; i++) {
            const c = document.createElement("span");
            c.className = "confetti";
            c.style.left = Math.random() * 100 + "vw";
            c.style.background = colors[i % colors.length];
            c.style.animationDuration = 1.6 + Math.random() * 1.6 + "s";
            c.style.animationDelay = Math.random() * .3 + "s";
            c.style.transform = `rotate(${Math.random() * 360}deg)`;
            document.body.appendChild(c);
            setTimeout(() => c.remove(), 3600);
        }
        const close = () => overlay.remove();
        overlay.addEventListener("click", close);
        setTimeout(close, 2600);
    }

    function setLoading(button, loading, text) {
        if (!button) return;
        if (loading) {
            button.dataset.label = button.innerHTML;
            button.disabled = true;
            const dark = button.classList.contains("btn-grad") || button.classList.contains("btn-lime");
            button.innerHTML = `<span class="plate-spinner ${dark ? "dark" : ""} me-2"></span>${esc(text || "Please wait")}`;
        } else {
            button.disabled = false;
            if (button.dataset.label) button.innerHTML = button.dataset.label;
        }
    }

    // Resize a photo in the browser before upload (fast uploads over Wi-Fi)
    async function compressImage(file, maxSide = 1440, quality = 0.86) {
        const url = URL.createObjectURL(file);
        try {
            const img = await new Promise((resolve, reject) => {
                const i = new Image();
                i.onload = () => resolve(i);
                i.onerror = () => reject(new Error("This photo format isn't supported. Try a JPG or PNG."));
                i.src = url;
            });
            const scale = Math.min(1, maxSide / Math.max(img.naturalWidth, img.naturalHeight));
            const w = Math.round(img.naturalWidth * scale);
            const h = Math.round(img.naturalHeight * scale);
            const canvas = document.createElement("canvas");
            canvas.width = w;
            canvas.height = h;
            canvas.getContext("2d").drawImage(img, 0, 0, w, h);
            return await new Promise(resolve => canvas.toBlob(resolve, "image/jpeg", quality));
        } finally {
            URL.revokeObjectURL(url);
        }
    }

    // Turns #hashtags into highlighted text (safe: input is escaped first)
    function formatCaption(text) {
        return esc(text).replace(/(^|\s)(#[\p{L}\p{N}_]+)/gu, '$1<span class="hashtag">$2</span>');
    }

    const ACTIVITY_META = {
        Walking: { icon: "bi-person-walking", tint: "tint-lime" },
        Running: { icon: "bi-lightning-charge-fill", tint: "tint-orange" },
        Cycling: { icon: "bi-bicycle", tint: "tint-cyan" },
        Swimming: { icon: "bi-water", tint: "tint-cyan" },
        Workout: { icon: "bi-heart-pulse-fill", tint: "tint-pink" },
        Yoga: { icon: "bi-flower1", tint: "tint-violet" },
        Nutrition: { icon: "bi-egg-fried", tint: "tint-amber" }
    };

    function activityMeta(type) {
        return ACTIVITY_META[type] || { icon: "bi-activity", tint: "tint-orange" };
    }

    // Fitness goals used across the app
    const GOALS = {
        LOSE_FAT: { label: "Lose fat", icon: "bi-fire", blurb: "Lean down while keeping your muscle" },
        BUILD_MUSCLE: { label: "Build muscle", icon: "bi-lightning-charge-fill", blurb: "Grow size with a lean surplus" },
        STRENGTH: { label: "Get stronger", icon: "bi-trophy-fill", blurb: "Lift heavier with smart programming" },
        MAINTAIN: { label: "Stay fit", icon: "bi-heart-pulse-fill", blurb: "Stay lean, healthy and consistent" }
    };

    function goalLabel(goal) {
        return (GOALS[goal] || GOALS.MAINTAIN).label;
    }

    // ------------------------------------------------------------------
    // Workout proof UI (shared by the workout page and profiles)
    // ------------------------------------------------------------------

    /** Draws a GPS route as a small gold line (no map tiles needed). */
    function routeSvg(routeJson, w = 300, h = 140) {
        let pts;
        try { pts = typeof routeJson === "string" ? JSON.parse(routeJson) : routeJson; } catch (e) { return ""; }
        if (!pts || pts.length < 2) return "";
        const lats = pts.map(p => p[0]), lngs = pts.map(p => p[1]);
        const minLat = Math.min(...lats), maxLat = Math.max(...lats), minLng = Math.min(...lngs), maxLng = Math.max(...lngs);
        const kx = Math.cos(((minLat + maxLat) / 2) * Math.PI / 180);
        const spanX = Math.max((maxLng - minLng) * kx, 1e-6), spanY = Math.max(maxLat - minLat, 1e-6);
        const pad = 14, s = Math.min((w - 2 * pad) / spanX, (h - 2 * pad) / spanY);
        const ox = (w - spanX * s) / 2, oy = (h - spanY * s) / 2;
        const xy = pts.map(p => [ox + (p[1] - minLng) * kx * s, h - (oy + (p[0] - minLat) * s)]);
        const d = xy.map((p, i) => (i ? "L" : "M") + p[0].toFixed(1) + " " + p[1].toFixed(1)).join(" ");
        const [sx, sy] = xy[0], [ex, ey] = xy[xy.length - 1];
        return `<svg class="route-svg" viewBox="0 0 ${w} ${h}" role="img" aria-label="GPS route">
            <defs><linearGradient id="rg${w}${h}" x1="0" x2="1"><stop offset="0" stop-color="#9C7623"/><stop offset="1" stop-color="#F3D98B"/></linearGradient></defs>
            <path d="${d}" fill="none" stroke="rgba(212,175,55,.18)" stroke-width="9" stroke-linecap="round" stroke-linejoin="round"/>
            <path d="${d}" fill="none" stroke="url(#rg${w}${h})" stroke-width="3.2" stroke-linecap="round" stroke-linejoin="round"/>
            <circle cx="${sx.toFixed(1)}" cy="${sy.toFixed(1)}" r="5" fill="#7FCB9B" stroke="#08080A" stroke-width="2"/>
            <circle cx="${ex.toFixed(1)}" cy="${ey.toFixed(1)}" r="5.5" fill="#D4AF37" stroke="#08080A" stroke-width="2"/>
        </svg>`;
    }

    function proofBadge(a) {
        if (a.status === "VERIFIED") {
            return a.proof === "GPS"
                ? `<span class="proof-badge ok"><i class="bi bi-geo-alt-fill"></i>GPS verified</span>`
                : `<span class="proof-badge ok"><i class="bi bi-camera-fill"></i>Photo verified</span>`;
        }
        if (a.status === "REJECTED") return `<span class="proof-badge bad"><i class="bi bi-flag-fill"></i>Removed</span>`;
        return `<span class="proof-badge"><i class="bi bi-dash-circle"></i>No proof</span>`;
    }

    /** One workout with its proof (route / photo), XP and actions. */
    function workoutTile(a, opts = {}) {
        const m = activityMeta(a.type);
        const when = a.startedAt ? new Date(a.startedAt).toLocaleString(undefined, { day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" }) : (a.date || "");
        const media = a.routeJson ? `<div class="wt-media">${routeSvg(a.routeJson, 320, 130)}</div>`
            : a.proofPhotoPath ? `<div class="wt-media"><img src="${esc(a.proofPhotoPath)}" alt="Workout proof photo" loading="lazy"></div>` : "";
        const canReport = opts.canReport && a.status === "VERIFIED";
        if (a.status === "VERIFIED") proofStore[a.id] = { a, owner: opts.ownerName || (currentUser() || {}).name || "" };
        return `<article class="workout-tile" id="act-${a.id}">
            <div class="d-flex align-items-center gap-3">
                <span class="lt-icon ${m.tint}"><i class="bi ${m.icon}"></i></span>
                <div class="flex-grow-1 min-w-0">
                    <div class="fw-bold">${esc(a.type)} ${proofBadge(a)}</div>
                    <div class="small text-muted">${a.distance ? a.distance + " km · " : ""}${a.duration} min · ${FJfmt(a.calories)} kcal${a.avgSpeedKmh ? " · " + a.avgSpeedKmh + " km/h" : ""}</div>
                </div>
                <div class="text-end">
                    <div class="fw-800 ${a.xp ? "text-gold" : "text-muted"}">+${a.xp || 0}</div>
                    <div class="small text-muted" style="font-size:.66rem">XP</div>
                </div>
            </div>
            ${media}
            <div class="d-flex justify-content-between align-items-center mt-2 small text-muted">
                <span>${esc(when)}${a.reportCount ? ` · <i class="bi bi-flag"></i> ${a.reportCount}` : ""}</span>
                <span>
                    ${a.status === "VERIFIED" ? `<button class="btn btn-link btn-sm p-0 text-decoration-none me-2 proof-share" data-proof-card="${a.id}"><i class="bi bi-share me-1"></i>Proof card</button>` : ""}
                    ${canReport ? `<button class="btn btn-link btn-sm p-0 text-muted text-decoration-none" data-report-activity="${a.id}" data-sound="tick"><i class="bi bi-flag me-1"></i>Report fake</button>` : ""}
                    ${opts.canDelete ? `<button class="btn btn-link btn-sm p-0 text-muted text-decoration-none ms-2" data-del-activity="${a.id}" aria-label="Delete workout"><i class="bi bi-trash3"></i></button>` : ""}
                </span>
            </div>
            ${a.verifyNote && opts.showNote !== false ? `<div class="wt-note">${esc(a.verifyNote)}</div>` : ""}
        </article>`;
    }

    function FJfmt(n) { return fmt(n); }

    // ------------------------------------------------------------------
    // Verified proof card: a 1080x1350 image of a verified workout to share
    // ------------------------------------------------------------------
    const proofStore = {};

    function currentUser() {
        try { return JSON.parse(localStorage.getItem("fitjantaUser") || "null"); } catch (e) { return null; }
    }

    async function proofCard(a, ownerName) {
        try { await document.fonts.load("800 80px Archivo"); await document.fonts.load("500 30px Archivo"); } catch (e) { /* fallback font */ }
        const W = 1080, H = 1350, c = document.createElement("canvas");
        c.width = W; c.height = H;
        const g = c.getContext("2d");
        const F = (w, px) => `${w} ${px}px Archivo, system-ui, sans-serif`;

        // Background: deep ambient colour, like the app
        g.fillStyle = "#060607"; g.fillRect(0, 0, W, H);
        const glow = (x, y, r, col) => { const gr = g.createRadialGradient(x, y, 0, x, y, r); gr.addColorStop(0, col); gr.addColorStop(1, "rgba(0,0,0,0)"); g.fillStyle = gr; g.fillRect(0, 0, W, H); };
        glow(120, 80, 720, "rgba(58,98,90,.55)"); glow(1040, 420, 640, "rgba(104,44,48,.45)"); glow(300, 1320, 760, "rgba(56,66,104,.45)");

        // Glass panel
        const panel = (x, y, w, h, r) => { g.beginPath(); g.roundRect(x, y, w, h, r); };
        panel(56, 56, W - 112, H - 112, 56); g.fillStyle = "rgba(255,255,255,.05)"; g.fill();
        g.strokeStyle = "rgba(255,255,255,.14)"; g.lineWidth = 2; g.stroke();

        // Header: wordmark + verified seal
        g.fillStyle = "#F2EEE8"; g.font = F(700, 34); g.textBaseline = "middle"; g.fillText("FitJanta", 112, 138);
        const seal = a.proof === "GPS" ? "GPS VERIFIED" : "PHOTO VERIFIED";
        g.font = F(700, 26); const sw = g.measureText(seal).width + 92;
        panel(W - 112 - sw, 108, sw, 60, 30); g.fillStyle = "rgba(156,181,159,.2)"; g.fill();
        g.strokeStyle = "rgba(156,181,159,.6)"; g.stroke();
        g.fillStyle = "#B5CDB7"; g.beginPath(); g.arc(W - 112 - sw + 36, 138, 11, 0, Math.PI * 2); g.fill();
        g.strokeStyle = "#060607"; g.lineWidth = 4; g.beginPath(); g.moveTo(W - 112 - sw + 30, 138); g.lineTo(W - 112 - sw + 35, 143); g.lineTo(W - 112 - sw + 43, 132); g.stroke();
        g.fillStyle = "#B5CDB7"; g.fillText(seal, W - 112 - sw + 58, 139);

        // Title
        g.fillStyle = "#F2EEE8"; g.font = F(800, 96); g.textBaseline = "alphabetic";
        g.fillText(String(a.type || "Workout"), 112, 300);
        const when = a.startedAt ? new Date(a.startedAt) : (a.date ? new Date(a.date) : new Date());
        g.fillStyle = "#9B968E"; g.font = F(500, 32);
        g.fillText(when.toLocaleDateString(undefined, { weekday: "long", day: "numeric", month: "long", year: "numeric" }), 112, 352);

        // Route (or a big number when there is no GPS)
        const box = { x: 112, y: 400, w: W - 224, h: 480 };
        panel(box.x, box.y, box.w, box.h, 36); g.fillStyle = "rgba(0,0,0,.28)"; g.fill();
        let pts = null;
        try { pts = a.routeJson ? (typeof a.routeJson === "string" ? JSON.parse(a.routeJson) : a.routeJson) : null; } catch (e) { pts = null; }
        if (pts && pts.length > 1) {
            const lats = pts.map(p => p[0]), lngs = pts.map(p => p[1]);
            const mnLa = Math.min(...lats), mxLa = Math.max(...lats), mnLo = Math.min(...lngs), mxLo = Math.max(...lngs);
            const kx = Math.cos(((mnLa + mxLa) / 2) * Math.PI / 180);
            const sx = Math.max((mxLo - mnLo) * kx, 1e-6), sy = Math.max(mxLa - mnLa, 1e-6), pad = 60;
            const k = Math.min((box.w - 2 * pad) / sx, (box.h - 2 * pad) / sy);
            const ox = box.x + (box.w - sx * k) / 2, oy = box.y + (box.h - sy * k) / 2;
            const xy = pts.map(p => [ox + (p[1] - mnLo) * kx * k, box.y + box.h - (oy - box.y + (p[0] - mnLa) * k)]);
            const line = (width, style) => { g.beginPath(); xy.forEach((p, i) => i ? g.lineTo(p[0], p[1]) : g.moveTo(p[0], p[1])); g.lineWidth = width; g.strokeStyle = style; g.lineCap = "round"; g.lineJoin = "round"; g.stroke(); };
            line(26, "rgba(217,199,168,.14)");
            const lg = g.createLinearGradient(box.x, 0, box.x + box.w, 0); lg.addColorStop(0, "#C9978F"); lg.addColorStop(1, "#E6D6B9");
            line(9, lg);
            const dot = (p, col) => { g.beginPath(); g.arc(p[0], p[1], 15, 0, Math.PI * 2); g.fillStyle = col; g.fill(); g.lineWidth = 6; g.strokeStyle = "#060607"; g.stroke(); };
            dot(xy[0], "#9CB59F"); dot(xy[xy.length - 1], "#E6D6B9");
        } else {
            g.textAlign = "center"; g.fillStyle = "#F2EEE8"; g.font = F(800, 200);
            g.fillText(String(a.duration || 0), W / 2, box.y + box.h / 2 + 50);
            g.fillStyle = "#9B968E"; g.font = F(500, 40); g.fillText("minutes, photo verified", W / 2, box.y + box.h / 2 + 120);
            g.textAlign = "left";
        }

        // Stats
        const stats = [];
        if (a.distance) stats.push([String(a.distance), "km"]);
        stats.push([String(a.duration || 0), "min"]);
        if (a.distance && a.duration) {
            const pace = a.duration / a.distance, m = Math.floor(pace), sec = Math.round((pace - m) * 60);
            stats.push([`${m}:${String(sec).padStart(2, "0")}`, "min/km"]);
        }
        stats.push([fmt(a.calories || 0), "kcal"]);
        stats.push(["+" + (a.xp || 0), "XP"]);
        const cols = Math.min(stats.length, 4), cw = (W - 224) / cols;
        stats.slice(0, 4).forEach(([v, l], i) => {
            const x = 112 + i * cw;
            g.fillStyle = "#F2EEE8"; g.font = F(800, 76); g.fillText(v, x, 1010);
            g.fillStyle = "#9B968E"; g.font = F(500, 30); g.fillText(l, x, 1056);
        });

        // Footer
        g.strokeStyle = "rgba(255,255,255,.1)"; g.lineWidth = 2; g.beginPath(); g.moveTo(112, 1120); g.lineTo(W - 112, 1120); g.stroke();
        g.fillStyle = "#F2EEE8"; g.font = F(700, 38); g.fillText(ownerName || "FitJanta athlete", 112, 1182);
        g.fillStyle = "#9B968E"; g.font = F(500, 26);
        g.fillText(a.proof === "GPS" ? "Route, speed and distance checked by FitJanta" : "Photo checked by FitJanta for this workout", 112, 1226);
        g.textAlign = "right"; g.fillStyle = "#D9C7A8"; g.font = F(600, 26);
        g.fillText("fitjanta.vercel.app", W - 112, 1182);
        g.fillStyle = "#625E58"; g.fillText("Proof #" + a.id, W - 112, 1226);
        g.textAlign = "left";

        const blob = await new Promise(res => c.toBlob(res, "image/png"));
        const file = new File([blob], `fitjanta-proof-${a.id}.png`, { type: "image/png" });
        if (navigator.canShare && navigator.canShare({ files: [file] })) {
            try { await navigator.share({ files: [file], title: "Verified on FitJanta", text: `${a.type} verified on FitJanta` }); return; }
            catch (e) { if (e && e.name === "AbortError") return; }
        }
        const url = URL.createObjectURL(blob), link = document.createElement("a");
        link.href = url; link.download = file.name; document.body.appendChild(link); link.click(); link.remove();
        setTimeout(() => URL.revokeObjectURL(url), 4000);
        toast("Proof card saved to your downloads.", "success");
    }

    document.addEventListener("click", e => {
        const b = e.target.closest("[data-proof-card]");
        if (!b) return;
        const item = proofStore[b.dataset.proofCard];
        if (!item) return;
        b.disabled = true;
        proofCard(item.a, item.owner).catch(() => toast("Couldn't make the proof card.", "error")).finally(() => { b.disabled = false; });
    });
    // ------------------------------------------------------------------
    // Themed dialogs (replace the browser's grey confirm / prompt boxes)
    // ------------------------------------------------------------------

    function dialogShell() {
        let el = document.getElementById("fjDialog");
        if (el) return el;
        document.body.insertAdjacentHTML("beforeend", `
        <div class="modal fade fj-dialog" id="fjDialog" tabindex="-1" aria-hidden="true">
            <div class="modal-dialog modal-dialog-centered"><form class="modal-content" id="fjDialogForm">
                <div class="modal-body">
                    <div class="fj-dialog-ico" id="fjDialogIco"></div>
                    <div class="fj-dialog-title" id="fjDialogTitle"></div>
                    <div class="fj-dialog-text" id="fjDialogText"></div>
                    <div id="fjDialogField"></div>
                </div>
                <div class="fj-dialog-actions">
                    <button type="button" class="btn btn-ghost" data-bs-dismiss="modal" id="fjDialogCancel">Cancel</button>
                    <button class="btn btn-grad" id="fjDialogOk">OK</button>
                </div>
            </form></div>
        </div>`);
        return document.getElementById("fjDialog");
    }

    // Verb at the start of a question decides the button and tone: "Delete this post?" -> red "Delete"
    const DANGER = /^(delete|remove|discard|release|leave|report|clear|log out|deactivate)/i;

    function openDialog({ title, text = "", okText, danger, field }) {
        const el = dialogShell();
        const modal = bootstrap.Modal.getOrCreateInstance(el);
        el.querySelector("#fjDialogTitle").textContent = title;
        el.querySelector("#fjDialogText").textContent = text;
        el.querySelector("#fjDialogText").style.display = text ? "" : "none";
        el.querySelector("#fjDialogIco").innerHTML = `<i class="bi ${danger ? "bi-trash3" : field ? "bi-pencil" : "bi-question-lg"}"></i>`;
        el.querySelector("#fjDialogIco").className = "fj-dialog-ico" + (danger ? " danger" : "");
        const ok = el.querySelector("#fjDialogOk");
        ok.textContent = okText;
        ok.className = "btn " + (danger ? "btn-danger-soft" : "btn-grad");
        el.querySelector("#fjDialogField").innerHTML = field
            ? `<textarea class="form-control mt-3" id="fjDialogInput" rows="5" maxlength="${field.max}"></textarea>
               <div class="small text-muted text-end mt-1"><span id="fjDialogCount">0</span>/${field.max}</div>` : "";
        const input = el.querySelector("#fjDialogInput");
        if (input) {
            input.value = field.value || "";
            el.querySelector("#fjDialogCount").textContent = input.value.length;
            input.oninput = () => el.querySelector("#fjDialogCount").textContent = input.value.length;
        }
        return new Promise(resolve => {
            let result = null;
            el.querySelector("#fjDialogForm").onsubmit = e => {
                e.preventDefault();
                result = input ? input.value : true;
                modal.hide();
            };
            el.addEventListener("shown.bs.modal", () => (input || ok).focus(), { once: true });
            el.addEventListener("hidden.bs.modal", () => resolve(result === null ? (input ? null : false) : result), { once: true });
            modal.show();
        });
    }

    /** await FJ.confirm("Delete this post?", "This can't be undone.") -> true / false */
    function confirmBox(question, detail = "", okText) {
        const danger = DANGER.test(question);
        const verb = (question.match(/^\w+(\s+out)?/) || ["OK"])[0];
        return openDialog({ title: question, text: detail, danger,
            okText: okText || (danger ? verb.charAt(0).toUpperCase() + verb.slice(1) : "Continue") });
    }

    /** await FJ.editText("Edit caption", current, 2200) -> new text, or null if cancelled */
    function editText(title, value, max = 2200) {
        return openDialog({ title, okText: "Save", field: { value, max } });
    }


    // ------------------------------------------------------------------
    // Posts: photo, video or text (shared by the feed and profiles)
    // ------------------------------------------------------------------

    const TEXT_STYLES = 6;

    /** The media part of a post card. */
    function postMedia(p, opts = {}) {
        const type = p.type || "PHOTO";
        if (type === "TEXT") {
            const longText = (p.caption || "").length > 160;
            return `<div class="post-media text-post ts-${p.textStyle || 0} ${longText ? "small-text" : ""}" data-like-dbl="${p.id}" style="aspect-ratio:auto">${formatCaption(p.caption)}</div>`;
        }
        if (type === "VIDEO") {
            return `<div class="post-media video" data-like-dbl="${p.id}">
                <video src="${esc(p.videoUrl)}" ${p.imageUrl ? `poster="${esc(p.imageUrl)}"` : ""} playsinline muted loop preload="metadata" data-autoplay></video>
                <span class="vid-badge"><i class="bi bi-play-fill"></i> Video</span>
                <button class="vid-sound" data-vid-sound aria-label="Sound on or off" data-sound="none"><i class="bi bi-volume-mute-fill"></i></button>
            </div>`;
        }
        return `<div class="post-media" data-like-dbl="${p.id}" style="position:relative">
                <img src="${esc(p.imageUrl)}" alt="Post by ${esc(p.userName || "")}" loading="lazy" onload="this.classList.add('loaded')">
            </div>`;
    }

    /** A square grid tile for profiles. */
    function postTile(p) {
        const type = p.type || "PHOTO";
        const inner = type === "TEXT"
            ? `<span class="tile-text ts-${p.textStyle || 0}">${esc((p.caption || "").slice(0, 90))}</span>`
            : p.imageUrl ? `<img src="${esc(p.imageUrl)}" alt="" loading="lazy">`
            : `<span class="tile-text" style="background:#000"><i class="bi bi-camera-video fs-3"></i></span>`;
        const badge = type === "VIDEO" ? `<i class="bi bi-play-btn-fill tile-badge"></i>` : type === "TEXT" ? `<i class="bi bi-chat-quote-fill tile-badge"></i>` : "";
        return inner + badge;
    }

    // Videos in view play muted (like Instagram); out of view they pause
    let videoObserver = null;
    function watchVideos(root = document) {
        if (!("IntersectionObserver" in window)) return;
        if (!videoObserver) {
            videoObserver = new IntersectionObserver(entries => entries.forEach(en => {
                const v = en.target;
                if (en.isIntersecting && en.intersectionRatio > 0.6) { v.play().catch(() => {}); }
                else { v.pause(); }
            }), { threshold: [0, 0.6, 1] });
        }
        root.querySelectorAll("video[data-autoplay]:not([data-watched])").forEach(v => {
            v.dataset.watched = "1";
            videoObserver.observe(v);
        });
    }
    document.addEventListener("click", e => {
        const b = e.target.closest("[data-vid-sound]");
        if (!b) return;
        e.stopPropagation();
        const v = b.parentElement.querySelector("video");
        if (!v) return;
        v.muted = !v.muted;
        if (!v.muted) document.querySelectorAll("video[data-autoplay]").forEach(o => { if (o !== v) o.muted = true; });
        document.querySelectorAll("[data-vid-sound] i").forEach(i => {
            const vv = i.closest(".post-media").querySelector("video");
            i.className = "bi " + (vv && !vv.muted ? "bi-volume-up-fill" : "bi-volume-mute-fill");
        });
        v.play().catch(() => {});
    });

    /** Grabs a cover frame from a video file (JPEG blob) for the post grid and poster. */
    async function videoCover(file) {
        const url = URL.createObjectURL(file);
        try {
            const v = document.createElement("video");
            v.muted = true; v.playsInline = true; v.preload = "auto"; v.src = url;
            await new Promise((res, rej) => { v.onloadeddata = res; v.onerror = () => rej(new Error("This video format isn't supported by your browser.")); });
            const duration = v.duration || 0;
            v.currentTime = Math.min(1, duration / 3);
            await new Promise(res => { v.onseeked = res; setTimeout(res, 1500); });
            const scale = Math.min(1, 1080 / Math.max(v.videoWidth, v.videoHeight));
            const c = document.createElement("canvas");
            c.width = Math.round(v.videoWidth * scale); c.height = Math.round(v.videoHeight * scale);
            c.getContext("2d").drawImage(v, 0, 0, c.width, c.height);
            const blob = await new Promise(res => c.toBlob(res, "image/jpeg", 0.82));
            return { blob, duration };
        } finally {
            URL.revokeObjectURL(url);
        }
    }

    // Greets a member who came back by logging in to a deactivated account
    try {
        if (sessionStorage.getItem("fjWelcomeBack")) {
            sessionStorage.removeItem("fjWelcomeBack");
            window.addEventListener("load", () => setTimeout(() => toast("Welcome back! Your account is active again.", "success"), 600));
        }
    } catch (e) { /* storage blocked */ }


    // Wake the server as soon as any page opens, so it is ready by the time
    // the user taps something (the free server sleeps when nobody uses it).
    try { fetch(API_BASE + "/api/auth/status", { cache: "no-store" }).catch(() => {}); } catch (e) { /* ignore */ }

    // Maker credit at the end of every page
    function addCredit() {
        if (document.querySelector(".made-by")) return;
        const host = document.querySelector("main.app-shell, main.auth-hero, main") || document.body;
        host.insertAdjacentHTML("beforeend",
            `<footer class="made-by"><span class="mb-text">Designed &amp; developed by <b>Tejas Gavhane</b></span></footer>`);
    }
    if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", addCredit);
    else addCredit();

    // ------------------------------------------------------------------
    // Opening intro: plays once each time the app is opened (per session)
    // ------------------------------------------------------------------
    function intro() {
        if (/\/(qr|offline|credits)\.html$/.test(location.pathname)) return;
        try {
            if (sessionStorage.getItem("fjIntro")) return;
            sessionStorage.setItem("fjIntro", "1");
        } catch (e) { /* storage blocked: still show it */ }

        const el = document.createElement("div");
        el.className = "fj-intro";
        el.setAttribute("role", "presentation");
        el.innerHTML = `<div class="fi-waves" aria-hidden="true"><span></span><span></span><span></span></div>
            <div class="fi-glow" aria-hidden="true"></div>
            <div class="fi-logo"></div>
            <div class="fi-bar" aria-hidden="true"><i></i></div>
            <div class="fi-credit">Designed &amp; developed by <b>Tejas Gavhane</b></div>`;
        document.documentElement.classList.add("fj-intro-on");
        document.body.appendChild(el);

        let done = false;
        const finish = () => {
            if (done) return;
            done = true;
            el.classList.add("out");
            document.documentElement.classList.remove("fj-intro-on");
            setTimeout(() => el.remove(), 800);
        };
        el.addEventListener("click", finish);           // tap to skip
        setTimeout(finish, 6000);                        // safety net

        fetch("img/logo-hero.svg")
            .then(r => r.text())
            .then(svg => {
                el.querySelector(".fi-logo").innerHTML = svg;
                requestAnimationFrame(() => {
                    el.classList.add("go");
                    setTimeout(() => { if (done) return; sound.play("success"); }, 1450);   // only audible if the browser allows it
                    setTimeout(finish, 3250);
                });
            })
            .catch(finish);
    }
    if (document.body) intro(); else document.addEventListener("DOMContentLoaded", intro);

    // Installable app (PWA): register the service worker on secure origins
    if ("serviceWorker" in navigator && (location.protocol === "https:" || location.hostname === "localhost")) {
        window.addEventListener("load", () => navigator.serviceWorker.register("sw.js").catch(() => { /* optional */ }));
    }

    return {
        user, setUser, logout, requireUser, refreshUser, api, API_BASE, withBase,
        esc, initials, avatar, avatarOf, profileHref, colorFor, distanceKm, fmtDistance, timeAgo, greeting, fmt, brand, nav, toast, haptic,
        countUp, celebrate, setLoading, compressImage, formatCaption, activityMeta, sound, goalLabel,
        routeSvg, workoutTile, proofBadge, proofCard, confirm: confirmBox, editText, postMedia, postTile, watchVideos, videoCover, TEXT_STYLES,
        GOALS
    };
})();
