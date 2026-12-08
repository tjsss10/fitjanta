/* =====================================================================
   FitJanta profile view (Instagram-style), shared by profile.html (you)
   and user.html (other members).

   Header: avatar · posts / followers / following
   Highlights: level, streak, rank, verified workouts, distance
   Tabs: Posts grid · Workouts (with proof) · Badges (verified achievements)
         · Meals (Food AI) · Saved (you only)
   ===================================================================== */
const FJ_PROFILE = (() => {
    const esc = s => FJ.esc(s);
    let state = null;   // { id, me, self, profile, counts, posts, acts, meals, saved, tab }

    // ---------------- Shared modals (created once) ----------------
    function ensureModals() {
        if (document.getElementById("pvModal")) return;
        document.body.insertAdjacentHTML("beforeend", `
        <div class="modal fade post-viewer" id="pvModal" tabindex="-1" aria-hidden="true">
            <div class="modal-dialog modal-dialog-centered"><div class="modal-content" id="pvBody"></div></div>
        </div>
        <div class="offcanvas offcanvas-bottom sheet" tabindex="-1" id="memberSheet" style="height:72vh">
            <div class="offcanvas-header pb-2"><div class="sheet-grabber"></div>
                <h5 class="offcanvas-title fw-800 w-100 text-center" id="memberTitle">Followers</h5></div>
            <div class="offcanvas-body pt-0" id="memberList"></div>
        </div>`);
        // Stop a playing video when the post viewer closes
        document.getElementById("pvModal").addEventListener("hidden.bs.modal", () =>
            document.querySelectorAll("#pvBody video").forEach(v => v.pause()));
    }

    // ---------------- Rendering ----------------
    function header() {
        const { profile: p, counts: c, self } = state;
        const g = FJ.GOALS[p.goal] || null;
        const joined = p.joinedAt ? new Date(p.joinedAt).toLocaleDateString(undefined, { month: "short", year: "numeric" }) : "";
        const followBtn = c.followedByViewer
            ? `<button class="btn btn-follow following" id="followBtn" data-sound="none"><i class="bi bi-person-check me-1"></i>Following</button>`
            : `<button class="btn btn-follow" id="followBtn" data-sound="none"><i class="bi bi-person-plus me-1"></i>${c.followsViewer ? "Follow back" : "Follow"}</button>`;
        return `
        <section class="reveal d1">
            <div class="ig-head">
                <div class="ig-avatar">${self ? `<a href="avatar.html" aria-label="Edit avatar">${FJ.avatarOf(p, 86)}</a>` : FJ.avatarOf(p, 86)}</div>
                <div class="ig-stats">
                    <button data-scroll-tab="posts"><b>${FJ.fmt(c.posts)}</b><span>posts</span></button>
                    <button data-members="followers"><b id="followersCount">${FJ.fmt(c.followers)}</b><span>followers</span></button>
                    <button data-members="following"><b>${FJ.fmt(c.following)}</b><span>following</span></button>
                </div>
            </div>
            <div class="ig-name">${esc(p.name)} ${p.verifiedWorkouts ? `<i class="bi bi-patch-check-fill verified-tick" title="Has verified workouts"></i>` : ""}</div>
            ${(p.verifiedWorkouts || 0) >= 5 ? `<div class="verified-athlete" title="${p.verifiedWorkouts} workouts proven with GPS or photo"><i class="bi bi-shield-fill-check"></i>Verified athlete · ${p.verifiedWorkouts} proven workouts</div>` : ""}
            ${g ? `<div class="ig-meta text-gold"><i class="bi ${g.icon} me-1"></i>${esc(g.label)}</div>` : ""}
            ${p.bio ? `<div class="ig-bio">${esc(p.bio)}</div>` : self ? `<div class="ig-bio text-muted">Add a bio so your crew knows what you're training for.</div>` : ""}
            <div class="ig-meta">${p.city ? `<i class="bi bi-geo-alt"></i> ${esc(p.city)} · ` : ""}${joined ? `Joined ${joined}` : ""}${!self && c.followsViewer ? ` · <span class="text-gold">Follows you</span>` : ""}</div>
            <div class="ig-actions">
                ${self
                    ? `<button class="btn btn-ghost" data-bs-toggle="modal" data-bs-target="#editModal">Edit profile</button>
                       <button class="btn btn-ghost" id="shareBtn">Share profile</button>
                       <a class="btn btn-ghost" href="avatar.html" aria-label="Create avatar"><i class="bi bi-person-bounding-box"></i></a>`
                    : `${followBtn}
                       <button class="btn btn-ghost" id="shareBtn">Share profile</button>
                       <a class="btn btn-ghost" href="map.html" aria-label="See on map"><i class="bi bi-geo-alt"></i></a>`}
            </div>
            <div class="ig-highlights">
                ${hl(`<b>${p.level}</b>`, "Level")}
                ${hl(`<b>${p.streak}</b>`, "Streak")}
                ${hl(`<b>#${p.rank}</b>`, "Rank")}
                ${hl(`<b>${p.verifiedWorkouts || 0}</b>`, "Verified")}
                ${hl(`<b>${p.totalDistanceKm}</b>`, "km")}
                ${self ? `<a class="ig-hl text-decoration-none" href="#" data-open-plan>${'<div class="ring"><i class="bi bi-bullseye"></i></div>'}Targets</a>` : ""}
            </div>
        </section>
        <nav class="ig-tabs" role="tablist">
            ${tabBtn("posts", "bi-grid-3x3", "Posts")}
            ${tabBtn("workouts", "bi-patch-check", "Workouts")}
            ${tabBtn("badges", "bi-award", "Badges")}
            ${tabBtn("meals", "bi-egg-fried", "Meals")}
            ${self ? tabBtn("saved", "bi-bookmark", "Saved") : ""}
        </nav>
        <div class="ig-pane" id="igPane"></div>`;
    }

    const hl = (inner, label) => `<div class="ig-hl"><div class="ring">${inner}</div>${label}</div>`;
    const tabBtn = (id, icon, label) => `<button role="tab" class="${state.tab === id ? "active" : ""}" data-tab="${id}" aria-label="${label}"><i class="bi ${icon}"></i><span>${label}</span></button>`;

    function grid(posts, emptyHtml) {
        if (!posts.length) return emptyHtml;
        return `<div class="ig-grid">${posts.map(p => `
            <button class="tile" data-view-post="${p.id}" aria-label="Open post">
                ${FJ.postTile(p)}
                <span class="ov"><span><i class="bi bi-heart-fill me-1"></i>${p.likeCount}</span><span><i class="bi bi-chat-fill me-1"></i>${p.commentCount}</span></span>
            </button>`).join("")}</div>`;
    }

    function mealsPane() {
        const m = state.meals;
        if (!m) return loader();
        if (m.hidden) return empty("bi-lock", "Meals are private", `${esc(state.profile.name.split(" ")[0])} keeps their food diary private.`);
        if (!m.meals.length) return empty("bi-egg-fried", "No meals yet", state.self ? `Log a meal with <a href="food.html" class="text-gold">Food AI</a> and it shows up here.` : "No Food AI meals logged yet.");
        const byDay = {};
        m.meals.forEach(x => (byDay[x.logDate] = byDay[x.logDate] || []).push(x));
        const ICON = { Breakfast: "bi-cup-hot-fill", Lunch: "bi-egg-fried", Snack: "bi-apple", Dinner: "bi-moon-stars-fill" };
        const dayLabel = d => {
            const today = new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 10);
            const y = new Date(Date.now() - 86400000 - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 10);
            return d === today ? "Today" : d === y ? "Yesterday" : new Date(d).toLocaleDateString(undefined, { weekday: "short", day: "numeric", month: "short" });
        };
        return (state.self ? `<div class="small text-muted mb-2 d-flex justify-content-between"><span><i class="bi bi-eye me-1"></i>${state.profile.shareMeals === false ? "Only you can see your meals" : "Your followers and other members can see this"}</span></div>` : "")
            + Object.entries(byDay).map(([day, list]) => {
                const kcal = list.reduce((s, x) => s + x.calories, 0), prot = list.reduce((s, x) => s + x.protein, 0);
                return `<div class="meal-day"><div class="md-head"><span>${dayLabel(day)}</span><span><b>${FJ.fmt(kcal)}</b> kcal · ${Math.round(prot)} g protein</span></div>
                ${list.map(x => {
                    const sc = x.healthScore >= 8 ? "hi" : x.healthScore >= 5 ? "mid" : "lo";
                    return `<div class="meal-card"><div class="mc-icon"><i class="bi ${ICON[x.mealType] || "bi-egg-fried"}"></i></div>
                        <div class="flex-grow-1 min-w-0">
                            <div class="d-flex justify-content-between gap-2"><b class="small">${esc(x.mealType || "Meal")}</b><span class="fw-800 text-gold small">${FJ.fmt(x.calories)} kcal</span></div>
                            <div class="mc-desc">${esc(x.description)}</div>
                            <div class="mc-macros"><span>P ${x.protein} g</span><span>C ${x.carbs} g</span><span>F ${x.fat} g</span>
                                ${x.healthScore ? `<span class="score-pill ${sc}">Score ${x.healthScore}/10</span>` : ""}</div>
                        </div></div>`;
                }).join("")}</div>`;
            }).join("");
    }

    function workoutsPane() {
        const a = state.acts;
        if (!a) return loader();
        if (!a.length) return empty("bi-stopwatch", "No workouts yet", state.self ? `<a href="activity.html" class="btn btn-grad btn-sm mt-2 px-3">Start a verified workout</a>` : "");
        const ver = a.filter(x => x.status === "VERIFIED");
        return `<div class="small text-muted mb-2"><i class="bi bi-shield-check text-gold me-1"></i>${ver.length} verified · only verified workouts earn XP${state.self ? "" : ". Spot a fake? Report it."}</div>`
            + a.slice(0, 30).map(x => FJ.workoutTile(x, { canReport: !state.self, canDelete: state.self, showNote: state.self, ownerName: state.profile.name })).join("");
    }

    function renderPane() {
        const pane = document.getElementById("igPane");
        if (!pane) return;
        const t = state.tab;
        if (t === "posts") {
            pane.innerHTML = state.posts ? grid(state.posts, empty("bi-camera", state.self ? "Share your first photo" : "No posts yet",
                state.self ? `<a href="new-post.html" class="btn btn-grad btn-sm mt-2 px-3"><i class="bi bi-camera-fill me-1"></i>New post</a>` : "")) : loader();
        } else if (t === "workouts") pane.innerHTML = workoutsPane();
        else if (t === "meals") pane.innerHTML = mealsPane();
        else if (t === "badges") pane.innerHTML = badgesPane();
        else if (t === "saved") pane.innerHTML = state.saved ? grid(state.saved, empty("bi-bookmark", "Nothing saved", "Tap the bookmark on any post to save it here. Only you can see saved posts.")) : loader();
        document.querySelectorAll(".ig-tabs [data-tab]").forEach(b => b.classList.toggle("active", b.dataset.tab === t));
    }

    // Achievements: worked out on the server from verified data only
    function badgesPane() {
        const b = state.badges;
        if (!b) return loader();
        return `<div class="ach-summary">
                <span class="room-ico" style="width:46px;height:46px;flex-basis:46px;font-size:1.2rem"><i class="bi bi-award-fill"></i></span>
                <div><div class="fw-800">${b.earned} of ${b.total} badges</div>
                <div class="small text-muted"><i class="bi bi-shield-check text-gold me-1"></i>Earned only from verified workouts, proven challenges and real data. Can't be claimed by hand.</div></div>
            </div>
            <div class="ach-grid">${b.achievements.map(a => `
                <div class="ach ${a.earned ? "earned " + a.tier : ""}">
                    ${a.earned ? `<i class="bi bi-patch-check-fill ach-check" title="Verified"></i>` : ""}
                    <span class="ach-ico"><i class="bi ${a.icon}"></i></span>
                    <div class="ach-title">${esc(a.title)}</div>
                    <div class="ach-desc">${esc(a.description)}</div>
                    ${a.earned ? "" : `<div class="ach-bar"><i style="width:${Math.round(100 * a.progress / a.goal)}%"></i></div><div class="small text-muted mt-1" style="font-size:.68rem">${a.progress} / ${a.goal}</div>`}
                    ${state.self || a.earned ? `<div class="ach-proof">${esc(a.proof)}</div>` : ""}
                </div>`).join("")}</div>`;
    }

    const loader = () => `<div class="text-center py-4"><span class="plate-spinner"></span></div>`;
    const empty = (icon, title, sub = "") => `<div class="empty-state py-4"><i class="bi ${icon}"></i><div class="fw-bold text-white">${title}</div><div class="small">${sub}</div></div>`;

    // ---------------- Data ----------------
    async function loadTab(tab) {
        const { id, me } = state;
        try {
            if (tab === "workouts" && !state.acts) state.acts = await FJ.api(`/api/activities/user/${id}`);
            if (tab === "meals" && !state.meals) state.meals = await FJ.api(`/api/social/${id}/meals?viewerId=${me.id}`);
            if (tab === "saved" && !state.saved) state.saved = await FJ.api(`/api/posts/saved/${id}`);
            if (tab === "badges" && !state.badges) state.badges = await FJ.api(`/api/users/${id}/achievements`);
        } catch (e) { FJ.toast(e.message, "error"); }
        if (state.tab === tab) renderPane();
    }

    async function render(container, userId, opts = {}) {
        ensureModals();
        const me = FJ.user();
        const self = userId === me.id;
        state = { id: userId, me, self, tab: opts.tab || "posts", container };
        container.innerHTML = `<div class="text-center py-5"><span class="plate-spinner"></span></div>`;

        const [profile, counts, posts, acts] = await Promise.all([
            FJ.api(`/api/users/${userId}/public`),
            FJ.api(`/api/social/${userId}/counts?viewerId=${me.id}`),
            FJ.api(`/api/posts/user/${userId}?viewerId=${me.id}`),
            FJ.api(`/api/activities/user/${userId}`).catch(() => [])
        ]);
        if (self) {
            const u = FJ.user();
            profile.goal = u.goal; profile.shareMeals = u.shareMeals;
        } else {
            profile.goal = profile.goal || null;
        }
        profile.verifiedWorkouts = acts.filter(a => a.status === "VERIFIED").length;
        Object.assign(state, { profile, counts, posts, acts });
        container.innerHTML = header();
        renderPane();
        if (state.tab !== "posts") loadTab(state.tab);
        if (opts.onRendered) opts.onRendered(state);
        return state;
    }

    // ---------------- Interactions ----------------
    async function openMembers(kind) {
        const title = kind === "followers" ? "Followers" : "Following";
        document.getElementById("memberTitle").textContent = title;
        const list = document.getElementById("memberList");
        list.innerHTML = loader();
        bootstrap.Offcanvas.getOrCreateInstance(document.getElementById("memberSheet")).show();
        try {
            const rows = await FJ.api(`/api/social/${state.id}/${kind}?viewerId=${state.me.id}`);
            list.innerHTML = rows.length ? rows.map(memberRow).join("")
                : empty("bi-people", kind === "followers" ? "No followers yet" : "Not following anyone yet",
                    state.self && kind === "following" ? "Find athletes on the leaderboard or the map." : "");
        } catch (e) { list.innerHTML = `<div class="alert alert-danger small">${esc(e.message)}</div>`; }
    }

    function memberRow(m) {
        return `<div class="member-row">
            <a href="${FJ.profileHref(m.id)}">${FJ.avatarOf(m, 46)}</a>
            <a href="${FJ.profileHref(m.id)}" class="flex-grow-1 min-w-0 text-decoration-none text-reset">
                <div class="fw-bold text-truncate">${esc(m.name)}</div>
                <div class="small text-muted">Lv ${m.level}${m.city ? " · " + esc(m.city) : ""}</div></a>
            ${m.isViewer ? "" : `<button class="btn ${m.followedByViewer ? "btn-follow following" : "btn-follow"}" data-follow-member="${m.id}" data-sound="none">${m.followedByViewer ? "Following" : "Follow"}</button>`}
        </div>`;
    }

    async function toggleFollow(userId, btn) {
        btn.disabled = true;
        try {
            const r = await FJ.api(`/api/social/${userId}/follow`, { method: "POST", body: { followerId: state.me.id } });
            FJ.sound.play(r.following ? "follow" : "tap");
            FJ.haptic();
            return r;
        } catch (e) { FJ.toast(e.message, "error"); return null; }
        finally { btn.disabled = false; }
    }

    async function openPost(postId) {
        const all = [...(state.posts || []), ...(state.saved || [])];
        let p = all.find(x => x.id === postId);
        if (!p) return;
        const body = document.getElementById("pvBody");
        const draw = () => {
            body.innerHTML = `
            <div class="d-flex align-items-center gap-2 p-3 pb-2">
                <a href="${FJ.profileHref(p.userId)}">${FJ.avatar(p.userName, 34, true, p.userAvatar)}</a>
                <div class="flex-grow-1"><a class="fw-bold text-decoration-none text-reset" href="${FJ.profileHref(p.userId)}">${esc(p.userName)}</a>
                    <div class="small text-muted">${FJ.timeAgo(p.createdAt)}</div></div>
                ${p.userId === state.me.id ? `<div class="dropdown">
                    <button class="more-btn" data-bs-toggle="dropdown" aria-label="Post options"><i class="bi bi-three-dots"></i></button>
                    <ul class="dropdown-menu dropdown-menu-end">
                        <li><button class="dropdown-item" data-pv-edit><i class="bi bi-pencil me-2"></i>${p.type === "TEXT" ? "Edit text" : "Edit caption"}</button></li>
                        <li><button class="dropdown-item text-danger" data-pv-delete><i class="bi bi-trash3 me-2"></i>Delete post</button></li>
                    </ul></div>` : ""}
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="pv-media" data-pv-dbl="${p.id}">${p.type === "VIDEO"
                ? `<video src="${esc(p.videoUrl)}" ${p.imageUrl ? `poster="${esc(p.imageUrl)}"` : ""} playsinline controls autoplay loop></video>`
                : p.type === "TEXT" ? `<div class="text-post ts-${p.textStyle || 0} ${(p.caption || "").length > 160 ? "small-text" : ""}">${FJ.formatCaption(p.caption)}</div>`
                : `<img class="pv-img" src="${esc(p.imageUrl)}" alt="Post photo">`}</div>
            <div class="pv-actions post-actions">
                <button class="pa-btn like-btn ${p.likedByMe ? "liked" : ""}" data-pv-like data-sound="none" aria-label="Like"><i class="bi ${p.likedByMe ? "bi-heart-fill" : "bi-heart"}"></i></button>
                <a class="pa-btn" href="feed.html#post-${p.id}" aria-label="Comments"><i class="bi bi-chat"></i></a>
                <button class="pa-btn ms-auto save-btn ${p.savedByMe ? "saved" : ""}" data-pv-save data-sound="none" aria-label="Save"><i class="bi ${p.savedByMe ? "bi-bookmark-fill" : "bi-bookmark"}"></i></button>
            </div>
            <div class="px-3 pb-3 small">
                <div class="fw-bold">${FJ.fmt(p.likeCount)} like${p.likeCount === 1 ? "" : "s"}</div>
                ${p.caption && p.type !== "TEXT" ? `<div class="mt-1"><b class="me-1">${esc(p.userName.split(" ")[0])}</b>${FJ.formatCaption(p.caption)}${p.editedAt ? ` <span class="edited-tag">· edited</span>` : ""}</div>` : ""}
                ${p.commentCount ? `<a href="feed.html#post-${p.id}" class="text-muted text-decoration-none d-block mt-1">View all ${p.commentCount} comments</a>` : ""}
            </div>`;
        };
        draw();
        bootstrap.Modal.getOrCreateInstance(document.getElementById("pvModal")).show();

        body.onclick = async e => {
            if (e.target.closest("[data-pv-edit]")) {
                const max = p.type === "TEXT" ? 500 : 2200;
                const text = await FJ.editText(p.type === "TEXT" ? "Edit your post" : "Edit caption", p.caption || "", max);
                if (text === null) return;
                try {
                    const updated = await FJ.api(`/api/posts/${p.id}`, { method: "PUT", body: { userId: state.me.id, caption: text.slice(0, max) } });
                    Object.assign(p, updated);
                    FJ.toast("Post updated", "success");
                    draw(); refreshGrids();
                } catch (err) { FJ.toast(err.message, "error"); }
                return;
            }
            if (e.target.closest("[data-pv-delete]")) {
                if (!(await FJ.confirm("Delete this post?", "This can't be undone."))) return;
                try {
                    await FJ.api(`/api/posts/${p.id}?userId=${state.me.id}`, { method: "DELETE" });
                    state.posts = (state.posts || []).filter(x => x.id !== p.id);
                    if (state.saved) state.saved = state.saved.filter(x => x.id !== p.id);
                    state.counts.posts = Math.max(0, (state.counts.posts || 1) - 1);
                    bootstrap.Modal.getOrCreateInstance(document.getElementById("pvModal")).hide();
                    FJ.toast("Post deleted", "success");
                    refreshGrids();
                } catch (err) { FJ.toast(err.message, "error"); }
                return;
            }
            if (e.target.closest("[data-pv-like]")) {
                const r = await FJ.api(`/api/posts/${p.id}/like`, { method: "POST", body: { userId: state.me.id } }).catch(err => FJ.toast(err.message, "error"));
                if (!r) return;
                p.likedByMe = r.liked; p.likeCount = r.likeCount;
                if (r.liked) FJ.sound.play("like");
                draw(); refreshGrids();
            }
            if (e.target.closest("[data-pv-save]")) {
                const r = await FJ.api(`/api/posts/${p.id}/save`, { method: "POST", body: { userId: state.me.id } }).catch(err => FJ.toast(err.message, "error"));
                if (!r) return;
                p.savedByMe = r.saved;
                FJ.sound.play("save");
                FJ.toast(r.saved ? "Saved to your collection" : "Removed from saved", "success");
                if (state.self) state.saved = null;
                draw();
            }
        };
        body.ondblclick = async e => {
            if (!e.target.closest("[data-pv-dbl]") || p.likedByMe) return;
            const r = await FJ.api(`/api/posts/${p.id}/like`, { method: "POST", body: { userId: state.me.id } }).catch(() => null);
            if (r) { p.likedByMe = r.liked; p.likeCount = r.likeCount; FJ.sound.play("like"); draw(); refreshGrids(); }
        };
    }

    function refreshGrids() { if (state.tab === "posts" || state.tab === "saved") renderPane(); }

    document.addEventListener("click", async e => {
        if (!state) return;
        const tab = e.target.closest(".ig-tabs [data-tab]");
        if (tab) { state.tab = tab.dataset.tab; renderPane(); loadTab(state.tab); return; }
        const st = e.target.closest("[data-scroll-tab]");
        if (st) { state.tab = st.dataset.scrollTab; renderPane(); document.querySelector(".ig-tabs").scrollIntoView({ behavior: "smooth" }); return; }
        const mem = e.target.closest("[data-members]");
        if (mem) { openMembers(mem.dataset.members); return; }
        const vp = e.target.closest("[data-view-post]");
        if (vp) { openPost(Number(vp.dataset.viewPost)); return; }

        const fb = e.target.closest("#followBtn");
        if (fb) {
            const r = await toggleFollow(state.id, fb);
            if (!r) return;
            state.counts.followedByViewer = r.following;
            state.counts.followers = r.followers;
            fb.classList.toggle("following", r.following);
            fb.innerHTML = r.following ? `<i class="bi bi-person-check me-1"></i>Following` : `<i class="bi bi-person-plus me-1"></i>Follow`;
            fb.classList.add("pop-in"); setTimeout(() => fb.classList.remove("pop-in"), 400);
            document.getElementById("followersCount").textContent = FJ.fmt(r.followers);
            return;
        }
        const fm = e.target.closest("[data-follow-member]");
        if (fm) {
            const r = await toggleFollow(Number(fm.dataset.followMember), fm);
            if (!r) return;
            fm.classList.toggle("following", r.following);
            fm.textContent = r.following ? "Following" : "Follow";
            return;
        }
        if (e.target.closest("#shareBtn")) {
            const url = location.origin + "/user.html?id=" + state.id;
            const data = { title: state.profile.name + " on FitJanta", text: "Train with " + state.profile.name + " on FitJanta", url };
            try {
                if (navigator.share) await navigator.share(data);
                else { await navigator.clipboard.writeText(url); FJ.toast("Profile link copied", "success"); }
            } catch (err) { /* cancelled */ }
            return;
        }
        const rep = e.target.closest("[data-report-activity]");
        if (rep) {
            if (!(await FJ.confirm("Report this workout as fake?", "After 3 reports it loses its XP.", "Report"))) return;
            try {
                const r = await FJ.api(`/api/activities/${rep.dataset.reportActivity}/report`, { method: "POST", body: { userId: state.me.id } });
                FJ.toast(r.rejected ? "Workout removed after reports" : "Reported. Thanks for keeping FitJanta fair", "success");
                state.acts = null; loadTab("workouts");
            } catch (err) { FJ.toast(err.message, "error"); }
        }
    });

    return { render, state: () => state, reloadTab: tab => { if (state) { state[tab === "workouts" ? "acts" : tab] = null; loadTab(tab); } } };
})();
