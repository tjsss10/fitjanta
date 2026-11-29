/* =====================================================================
   FitJanta Coach content
   - Every video is an official upload, verified to exist and to allow
     embedding (YouTube oEmbed check). Videos play from YouTube.
   - Tips are evidence-based guidance. Where a tip relates to Chris
     Bumstead (CBUM), it summarises what he shows in the linked video;
     nothing here is a quote attributed to him.
   ===================================================================== */

const FJ_COACH = (() => {

    const CBUM = "Chris Bumstead";
    const NIPPARD = "Jeff Nippard";
    const ETHIER = "Jeremy Ethier";

    // Short vertical clips from CBUM's official channel
    const CBUM_CLIPS = [
        { id: "PEuzKfTBA4A", title: "You are capable of more than you think", by: CBUM, short: true },
        { id: "r487wgmr8EQ", title: "The beauty of low rep training", by: CBUM, short: true },
        { id: "RIBveROT-1s", title: "One of the things I love about training", by: CBUM, short: true },
        { id: "F32elI3SOEI", title: "Big bench gains", by: CBUM, short: true },
        { id: "0msw7uHix6w", title: "Big upper body superset", by: CBUM, short: true },
        { id: "xo9pg_47ezM", title: "One of the best shoulder warm-ups", by: CBUM, short: true },
        { id: "sxkTESGh5jI", title: "Pull-ups always get to me", by: CBUM, short: true },
        { id: "fWFps2UE7qI", title: "Being lean = more cookies", by: CBUM, short: true }
    ];

    // CBUM nutrition: how a 6x Classic Physique Olympia champion eats
    const CBUM_NUTRITION = [
        { id: "11vfttahxAU", title: "The ULTIMATE Guide to Bulking", by: CBUM },
        { id: "tMxXl9yEa3E", title: "The ULTIMATE Guide to Cutting", by: CBUM },
        { id: "1ztlY12YmwE", title: "This Diet Plan Won Me 6 Olympias", by: CBUM },
        { id: "WIDf_m8TtkE", title: "Full Day of Eating | Bulking Edition", by: CBUM },
        { id: "ewsGFMna37g", title: "Everything I Eat To Get Lean In 4 Weeks", by: CBUM },
        { id: "I1kWtv3aPdE", title: "Full Day of Eating | New Norms", by: CBUM },
        { id: "iRyON4K6qH0", title: "My current daily supplement stack", by: CBUM, short: true }
    ];

    const CBUM_TRAINING = [
        { id: "lIXIwgv3l6o", title: "Classic Bodybuilding Leg Day", by: CBUM },
        { id: "3GoRtoZcUvc", title: "Leg Workout Combining Strength and Volume", by: CBUM },
        { id: "JI9V8ZftzFA", title: "Brutal High Volume Leg Workout", by: CBUM }
    ];

    // CBUM clean-form exercise videos (official channel), by muscle
    const CBUM_FORM = [
        { id: "x7RcUWS7p58", title: "Perfect Bench Press Form", by: CBUM, muscle: "Chest" },
        { id: "ynbS3UZT2O8", title: "This Chest Workout Won Me 6 Olympias", by: CBUM, muscle: "Chest" },
        { id: "ZQPVYJc1cpM", title: "This Back Workout Won Me 6 Olympias", by: CBUM, muscle: "Back" },
        { id: "rRd-lDTANO4", title: "Training Shoulders with Hany Rambod", by: CBUM, muscle: "Shoulders" },
        { id: "30owVlZZEf8", title: "My Favourite 3 Exercises for Massive Triceps", by: CBUM, muscle: "Arms" },
        { id: "iF_WM501fDE", title: "Get Huge Arms", by: CBUM, muscle: "Arms" },
        { id: "SDAVyMuPah0", title: "Killer Leg Day: Full Workout", by: CBUM, muscle: "Legs" },
        { id: "JRaK8SZ3Ut8", title: "Understanding Progressive Overload", by: CBUM, muscle: "Basics" },
        { id: "9id-WOwoZl0", title: "Training Tips for the Young Guys", by: CBUM, muscle: "Basics" }
    ];

    // Science-based coaching, per goal
    const GOAL_VIDEOS = {
        BUILD_MUSCLE: [
            { id: "lu_BObG6dj8", title: "How To Build Muscle (Explained In 5 Levels)", by: NIPPARD },
            { id: "71op1DQ2gyo", title: "How To Train For Pure Muscle Growth", by: NIPPARD },
            { id: "Pok0Jg2JAkE", title: "The Smartest Way To Use Protein To Build Muscle", by: NIPPARD },
            { id: "OqRvmJ2eyBA", title: "How To Bulk Like A Pro (Using Science)", by: NIPPARD }
        ],
        LOSE_FAT: [
            { id: "roHQ3F7d9YQ", title: "How To Get Lean & STAY Lean Forever", by: NIPPARD },
            { id: "d8V9ZaSq9Oc", title: "The Smartest Way To Get Lean", by: NIPPARD },
            { id: "vcfBVl0UEdQ", title: "Easiest Way to Lose Fat 2x Faster", by: ETHIER },
            { id: "_nR1juKxIRM", title: "The #1 Diet to Lose Fat (For Good!)", by: ETHIER },
            { id: "crPb62o-z_E", title: "The Worst Cardio Mistakes For Fat Loss", by: NIPPARD }
        ],
        STRENGTH: [
            { id: "OPEDjl88P-4", title: "How To Get Bigger & Stronger At The Same Time", by: NIPPARD },
            { id: "TN9i9Ni0Xr4", title: "Training Basics & Theory: The Fundamentals", by: NIPPARD },
            { id: "vyiQw-qiv80", title: "The Best Exercises for Muscle and Strength", by: NIPPARD },
            { id: "emxEhfwori4", title: "7 Things I Wish I Knew When I Started Lifting", by: NIPPARD }
        ],
        MAINTAIN: [
            { id: "M4K0s792wAU", title: "Build Muscle And Lose Fat At The Same Time", by: NIPPARD },
            { id: "g9QGQJ1ypp0", title: "How To Increase Your Metabolism", by: NIPPARD },
            { id: "vCbn05pda_4", title: "The 5 Worst Diet Mistakes (Avoid These)", by: NIPPARD },
            { id: "emxEhfwori4", title: "7 Things I Wish I Knew When I Started Lifting", by: NIPPARD }
        ]
    };

    // Classic-physique muscle-building nutrition, as CBUM lays out in his
    // bulking & full-day-of-eating videos (summarised, linked to the source)
    const CBUM_DIET_PRINCIPLES = [
        { icon: "bi-egg-fried", title: "Protein at every meal",
          text: "Spread protein across 5-6 meals (lean meat, eggs, fish, whey) instead of one huge serving. Around 1.6-2.2 g per kg body weight per day is the evidence-based range for growth.",
          video: "WIDf_m8TtkE" },
        { icon: "bi-graph-up-arrow", title: "Bulk slowly and on purpose",
          text: "A lean bulk is a small, planned surplus (~5-10% above maintenance). Gaining weight too fast mostly adds fat. Track weekly averages, not single weigh-ins.",
          video: "11vfttahxAU" },
        { icon: "bi-lightning-charge-fill", title: "Carbs around training",
          text: "Put most of your carbs (rice, oats, potatoes, fruit) before and after training to fuel heavy sessions and refill glycogen.",
          video: "1ztlY12YmwE" },
        { icon: "bi-basket2-fill", title: "Whole foods first",
          text: "Build meals from simple, repeatable whole foods: rice, chicken, eggs, oats, potatoes, vegetables, fruit. Consistency beats perfect variety.",
          video: "I1kWtv3aPdE" },
        { icon: "bi-scissors", title: "Cut gradually",
          text: "When cutting, take calories down in small steps and keep protein high so you lose fat, not muscle. Aim for roughly 0.5-1% body weight per week.",
          video: "tMxXl9yEa3E" },
        { icon: "bi-capsule", title: "Supplements are the last 5%",
          text: "Whey and creatine monohydrate (3-5 g/day) are the best-researched basics. They support a good diet; they don't replace it.",
          video: "iRyON4K6qH0" }
    ];

    // Evidence-based tips for each goal
    const GOAL_TIPS = {
        BUILD_MUSCLE: [
            { icon: "bi-arrow-up-right-circle-fill", title: "Progressive overload", text: "Add a rep or a little weight each week on your main lifts. Track it so every session has a target to beat." },
            { icon: "bi-stopwatch-fill", title: "10-20 hard sets per muscle / week", text: "Train each muscle about twice a week, taking most sets within 0-3 reps of failure." },
            { icon: "bi-egg-fried", title: "1.6-2.2 g protein per kg", text: "Hit your daily protein target in 4-5 meals of 30-50 g. FitJanta's Food AI tracks it for you." },
            { icon: "bi-moon-stars-fill", title: "Sleep 7-9 hours", text: "Muscle is built while you recover. Short sleep lowers strength and muscle gain." }
        ],
        LOSE_FAT: [
            { icon: "bi-fire", title: "A moderate deficit", text: "About 20% below maintenance loses fat steadily while protecting muscle and energy." },
            { icon: "bi-egg-fried", title: "Keep protein high", text: "2.0-2.4 g per kg body weight keeps you full and preserves muscle while dieting." },
            { icon: "bi-person-walking", title: "Steps beat crazy cardio", text: "8,000-12,000 steps a day burns more over a week than a few hard sessions, without hurting recovery." },
            { icon: "bi-shield-fill-check", title: "Keep lifting heavy", text: "Lifting tells your body to keep muscle in a deficit. Don't switch to light 'toning' weights." }
        ],
        STRENGTH: [
            { icon: "bi-bullseye", title: "Master the big lifts", text: "Squat, bench press, deadlift and overhead press with strict technique. Strength is a skill." },
            { icon: "bi-123", title: "Low reps, long rests", text: "Work mostly in the 3-6 rep range and rest 2-4 minutes between heavy sets." },
            { icon: "bi-calendar-week", title: "Plan deloads", text: "Every 4-8 weeks, reduce weight or volume for a week to recover and keep progressing." },
            { icon: "bi-lightning-charge-fill", title: "Fuel heavy days", text: "Eat 40-60 g of carbs 1-3 hours before training to power through your top sets." }
        ],
        MAINTAIN: [
            { icon: "bi-calendar-check", title: "Train 3-4 days a week", text: "A full-body or upper/lower split covers everything and fits a busy life." },
            { icon: "bi-heart-pulse-fill", title: "Mix strength and cardio", text: "Two cardio sessions plus strength training keeps your heart and muscles healthy." },
            { icon: "bi-cup-hot-fill", title: "The 80/20 plate", text: "Eat whole foods 80% of the time and enjoy treats in the other 20%. It's sustainable." },
            { icon: "bi-droplet-fill", title: "Hydrate", text: "About 35 ml of water per kg of body weight daily, more on training days." }
        ]
    };

    function thumb(id, short) {
        return `https://i.ytimg.com/vi/${id}/${short ? "oardefault" : "hqdefault"}.jpg`;
    }

    function find(id) {
        const all = [...CBUM_CLIPS, ...CBUM_NUTRITION, ...CBUM_TRAINING, ...CBUM_FORM, ...Object.values(GOAL_VIDEOS).flat()];
        return all.find(v => v.id === id);
    }

    return { CBUM_CLIPS, CBUM_NUTRITION, CBUM_TRAINING, CBUM_FORM, GOAL_VIDEOS, CBUM_DIET_PRINCIPLES, GOAL_TIPS, thumb, find };
})();

/* Shared video player (YouTube privacy-enhanced embed in a modal) */
const FJ_VIDEO = (() => {
    let modal, el;

    function ensure() {
        if (el) return;
        el = document.createElement("div");
        el.className = "modal fade video-modal";
        el.tabIndex = -1;
        el.innerHTML = `<div class="modal-dialog modal-dialog-centered modal-lg">
            <div class="modal-content">
                <div class="d-flex align-items-center gap-2 px-3 py-2">
                    <div class="flex-grow-1 min-w-0"><div class="fw-bold small text-truncate" id="fjVideoTitle"></div>
                    <div class="small text-gold fw-semibold" id="fjVideoBy"></div></div>
                    <button type="button" class="btn-close btn-close-white" data-bs-dismiss="modal" aria-label="Close"></button>
                </div>
                <div class="ratio ratio-16x9" id="fjVideoFrame"></div>
            </div></div>`;
        document.body.appendChild(el);
        modal = new bootstrap.Modal(el);
        el.addEventListener("hidden.bs.modal", () => { document.getElementById("fjVideoFrame").innerHTML = ""; });
    }

    function open(v) {
        ensure();
        el.classList.toggle("short-mode", !!v.short);
        const frame = document.getElementById("fjVideoFrame");
        frame.className = "ratio " + (v.short ? "ratio-9x16" : "ratio-16x9");
        frame.innerHTML = `<iframe src="https://www.youtube-nocookie.com/embed/${v.id}?autoplay=1&rel=0&modestbranding=1&playsinline=1"
            title="${FJ.esc(v.title)}" allow="autoplay; encrypted-media; picture-in-picture; fullscreen" allowfullscreen></iframe>`;
        document.getElementById("fjVideoTitle").textContent = v.title;
        document.getElementById("fjVideoBy").textContent = v.by + " · YouTube";
        modal.show();
    }

    function card(v) {
        return `<button type="button" class="video-card ${v.short ? "short" : ""}" data-video="${v.id}" aria-label="Play ${FJ.esc(v.title)}">
            <div class="vthumb">
                <img src="${FJ_COACH.thumb(v.id, v.short)}" alt="" loading="lazy"
                     onerror="this.onerror=null;this.src='https://i.ytimg.com/vi/${v.id}/hqdefault.jpg'">
                <span class="vplay"><i class="bi bi-play-fill"></i></span>
                ${v.short ? `<span class="vcap">${FJ.esc(v.title)}</span>` : ""}
            </div>
            ${v.short ? "" : `<div class="vmeta"><div class="vtitle">${FJ.esc(v.title)}</div><div class="vby">${FJ.esc(v.by)}</div></div>`}
        </button>`;
    }

    // Any element with data-video plays that video
    document.addEventListener("click", e => {
        const b = e.target.closest("[data-video]");
        if (!b) return;
        const v = FJ_COACH.find(b.dataset.video);
        if (v) open(v);
    });

    return { open, card };
})();
