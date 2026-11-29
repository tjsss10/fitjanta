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
            response = await fetch(path, init);
        } catch (e) {
            const err = new Error("Can't reach the FitJanta server. Check your Wi-Fi.");
            err.status = 0;
            throw err;
        }

        const text = await response.text();
        let data = null;
        try { data = text ? JSON.parse(text) : null; } catch (e) { data = text; }

        if (!response.ok) {
            const message = (data && data.message) || (typeof data === "string" && data) || "Something went wrong.";
            const err = new Error(message);
            err.status = response.status;
            throw err;
        }
        return data;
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
            ["post", "new-post.html", "bi-plus-lg", ""],
            ["feed", "feed.html", "bi-images", "Feed"],
            ["coach", "coach.html", "bi-trophy-fill", "Coach"]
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
        let ctx = null;
        const KEY = "fjSound";
        const enabled = () => { try { return localStorage.getItem(KEY) !== "off"; } catch (e) { return true; } };
        const setEnabled = on => { try { localStorage.setItem(KEY, on ? "on" : "off"); } catch (e) { /* ignore */ } };

        function ac() {
            if (!ctx) {
                const AC = window.AudioContext || window.webkitAudioContext;
                if (!AC) return null;
                ctx = new AC();
            }
            if (ctx.state === "suspended") ctx.resume();
            return ctx;
        }

        function tone(freq, start, dur, type = "sine", vol = 0.1, endFreq = null) {
            const c = ac(); if (!c) return;
            const t = c.currentTime + start;
            const o = c.createOscillator(), g = c.createGain();
            o.type = type;
            o.frequency.setValueAtTime(freq, t);
            if (endFreq) o.frequency.exponentialRampToValueAtTime(endFreq, t + dur);
            g.gain.setValueAtTime(0.0001, t);
            g.gain.exponentialRampToValueAtTime(vol, t + 0.006);
            g.gain.exponentialRampToValueAtTime(0.0001, t + dur);
            o.connect(g).connect(c.destination);
            o.start(t); o.stop(t + dur + 0.02);
        }

        function noise(start, dur, vol = 0.05, cutoff = 900) {
            const c = ac(); if (!c) return;
            const len = Math.floor(c.sampleRate * dur);
            const buf = c.createBuffer(1, len, c.sampleRate);
            const d = buf.getChannelData(0);
            for (let i = 0; i < len; i++) d[i] = (Math.random() * 2 - 1) * (1 - i / len);
            const src = c.createBufferSource(), f = c.createBiquadFilter(), g = c.createGain();
            f.type = "lowpass"; f.frequency.value = cutoff;
            g.gain.value = vol;
            src.buffer = buf;
            src.connect(f).connect(g).connect(c.destination);
            src.start(c.currentTime + start);
        }

        const SOUNDS = {
            // soft rubber-plate "thock"
            tap: () => { tone(170, 0, 0.07, "sine", 0.09, 95); noise(0, 0.03, 0.025, 1200); },
            // deeper press for main actions: like setting a dumbbell down
            press: () => { tone(120, 0, 0.12, "sine", 0.13, 65); tone(240, 0, 0.05, "triangle", 0.03); noise(0, 0.05, 0.04, 700); },
            // metallic plate clink for likes
            like: () => { [1320, 2210, 3370].forEach((f, i) => tone(f, 0, 0.32 - i * 0.07, "sine", 0.05 - i * 0.012)); tone(160, 0, 0.06, "sine", 0.05, 90); },
            // warm gold chime for achievements
            success: () => { tone(523.25, 0, 0.45, "triangle", 0.07); tone(659.25, 0.09, 0.5, "triangle", 0.06); tone(783.99, 0.18, 0.7, "triangle", 0.055); },
            // low double thud for errors
            error: () => { tone(110, 0, 0.12, "sine", 0.12, 80); tone(98, 0.14, 0.16, "sine", 0.12, 70); },
            // whisper-quiet tick for tabs & chips
            tick: () => tone(900, 0, 0.03, "sine", 0.025)
        };

        function play(name) {
            if (!enabled()) return;
            try { (SOUNDS[name] || SOUNDS.tap)(); } catch (e) { /* audio unavailable */ }
        }

        // One listener for the whole app: every button and link gets a sound
        document.addEventListener("click", e => {
            const el = e.target.closest("button, a, .chip, label[for], [data-sound]");
            if (!el || el.disabled) return;
            if (el.dataset.sound === "none") return;
            const name = el.dataset.sound
                || (el.classList.contains("btn-grad") || el.classList.contains("btn-lime") ? "press"
                    : el.classList.contains("chip") || el.matches("[data-bs-toggle='pill'], .nav-link") ? "tick" : "tap");
            play(name);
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

    // Installable app (PWA): register the service worker on secure origins
    if ("serviceWorker" in navigator && (location.protocol === "https:" || location.hostname === "localhost")) {
        window.addEventListener("load", () => navigator.serviceWorker.register("sw.js").catch(() => { /* optional */ }));
    }

    return {
        user, setUser, logout, requireUser, refreshUser, api,
        esc, initials, avatar, avatarOf, profileHref, colorFor, distanceKm, fmtDistance, timeAgo, greeting, fmt, brand, nav, toast, haptic,
        countUp, celebrate, setLoading, compressImage, formatCaption, activityMeta, sound, goalLabel,
        GOALS
    };
})();
