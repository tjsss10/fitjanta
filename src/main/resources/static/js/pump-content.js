/* =====================================================================
   FitJanta PUMP: motivation + science reels for the gym floor
   ---------------------------------------------------------------------
   Every "id" below is a YouTube video from the creator's own channel (or
   a channel they appear on), checked on 8 Dec 2026 with YouTube's oEmbed
   service, which only answers for videos that exist and allow embedding.
   Videos play from YouTube and belong to their creators.

   Items with "search" instead of "id" are classic films and speeches with
   no official upload we could verify. They open a YouTube search instead
   of embedding a re-upload, so FitJanta never plays pirated footage.

   "line" is FitJanta's own short hype text, not a quote from the creator.

   Lanes:  HYPE (lift heavy) · COACH (CBUM & Hany Rambod) · LEARN (science)
           · PREP (contest prep) · OLD (old-school legends)
   Levels: BEGINNER · LIFTER · PREP (picks which lanes lead the feed)
   ===================================================================== */

const FJ_PUMP = (() => {

    const CBUM = "Chris Bumstead";
    const HANY = "Hany Rambod";
    const NIPPARD = "Jeff Nippard";

    const ITEMS = [
        // ---------------- HYPE: watch before your first set ----------------
        { lane: "HYPE", id: "PEuzKfTBA4A", short: true, by: CBUM, title: "You are capable of more than you think",
          line: "Your last rep is where the growth lives." },
        { lane: "HYPE", id: "r487wgmr8EQ", short: true, by: CBUM, title: "The beauty of low rep training",
          line: "Heavy. Controlled. Honest reps only." },
        { lane: "HYPE", id: "RIBveROT-1s", short: true, by: CBUM, title: "One of the things I love about training",
          line: "Fall in love with the process, not the mirror." },
        { lane: "HYPE", id: "F32elI3SOEI", short: true, by: CBUM, title: "Big bench gains",
          line: "Chest day. Leave nothing on the bench." },
        { lane: "HYPE", id: "0msw7uHix6w", short: true, by: CBUM, title: "Big upper body superset",
          line: "Two exercises. Zero excuses." },
        { lane: "HYPE", id: "sxkTESGh5jI", short: true, by: CBUM, title: "Pull-ups always get to me",
          line: "Build the back they see when you walk away." },
        { lane: "HYPE", id: "580XwXxl3YQ", by: CBUM, title: "My new coach | The hardest chest workout",
          line: "Even champions get coached. Stay a student." },
        { lane: "HYPE", id: "wBNYccFR2MM", by: CBUM, title: "Heavy Chest Day",
          line: "Today the weight moves because you decided it would." },
        { lane: "HYPE", id: "JVSI3NKFVig", by: "Ramon Dino", title: "Training with CBUM in Brazil",
          line: "Rivals on stage. Brothers in the gym." },
        { lane: "HYPE", id: "Pd_JPku3toI", by: "Jesse James West", title: "Training with 8x Mr. Olympia Ronnie Coleman",
          line: "Light weight. Every single day." },

        // ---------------- COACH: CBUM with Hany Rambod (FST-7) ----------------
        { lane: "COACH", id: "KdX2kh4m5Tk", by: HANY, title: "CBUM Olympia prep begins | Leg day",
          line: "Slow, full range, then forced reps. That's how hamstrings grow." },
        { lane: "COACH", id: "u-KPcn7Hr2U", by: HANY, title: "CBUM vs Hadi Choopan | Full back workout",
          line: "Machines for stability. Squeeze every rep." },
        { lane: "COACH", id: "rRd-lDTANO4", by: CBUM, title: "Training shoulders with Hany Rambod",
          line: "3D delts are built with angles, not ego." },
        { lane: "COACH", id: "VO2cpvsPSWE", by: HANY, title: "Olympia-winning coach rates CBUM's Open debut",
          line: "Learn to see a physique like a judge." },
        { lane: "COACH", id: "ZQPVYJc1cpM", by: CBUM, title: "This back workout won me 6 Olympias",
          line: "Width wins shows." },
        { lane: "COACH", id: "ynbS3UZT2O8", by: CBUM, title: "This chest workout won me 6 Olympias",
          line: "The same basics, done better than anyone." },
        { lane: "COACH", id: "x7RcUWS7p58", by: CBUM, title: "Perfect bench press form",
          line: "Form first. Weight follows." },
        { lane: "COACH", id: "Ekr0zsoXT74", by: CBUM, title: "Upper body day | Raw developments",
          line: "Retired from the stage. Never from the gym." },

        // ---------------- LEARN: science-based training ----------------
        { lane: "LEARN", id: "emxEhfwori4", by: NIPPARD, title: "7 things I wish I knew when I started lifting", level: "BEGINNER",
          line: "Start here if you're new. It saves you years." },
        { lane: "LEARN", id: "TN9i9Ni0Xr4", by: NIPPARD, title: "Training basics & theory: the fundamentals", level: "BEGINNER",
          line: "Effort + progressive overload = muscle." },
        { lane: "LEARN", id: "JRaK8SZ3Ut8", by: CBUM, title: "Understanding progressive overload", level: "BEGINNER",
          line: "Beat last week's logbook. That's the whole game." },
        { lane: "LEARN", id: "BjyDaxYpW8o", by: NIPPARD, title: "How hard should you train to build muscle?",
          line: "Most sets: 0-3 reps from failure." },
        { lane: "LEARN", id: "xc4OtzAnVMI", by: NIPPARD, title: "How to train like a minimalist",
          line: "Less time, more gains, when every set counts." },
        { lane: "LEARN", id: "ftpH4-xFGQI", by: NIPPARD, title: "The world's smartest muscle-building technique",
          line: "The stretched position builds more muscle." },
        { lane: "LEARN", id: "Ykreq4u_Egw", by: NIPPARD, title: "Exercise scientists critique influencer workouts",
          line: "Old-school grit meets modern science." },
        { lane: "LEARN", id: "x_WAo24MwcY", by: "Hypertrophy Coach", title: "Reviewing Dorian Yates' Blood & Guts workout",
          line: "Why 1 all-out set worked for a 6x Mr. Olympia." },
        { lane: "LEARN", id: "Pok0Jg2JAkE", by: NIPPARD, title: "The smartest way to use protein to build muscle",
          line: "Protein at every meal. Every day." },

        // ---------------- PREP: contest prep & dieting ----------------
        { lane: "PREP", id: "tMxXl9yEa3E", by: CBUM, title: "The ultimate guide to cutting", level: "PREP",
          line: "Lose fat slowly. Keep the muscle you worked for." },
        { lane: "PREP", id: "ewsGFMna37g", by: CBUM, title: "Everything I eat to get lean in 4 weeks", level: "PREP",
          line: "Prep is won in the kitchen." },
        { lane: "PREP", id: "1ztlY12YmwE", by: CBUM, title: "This diet plan won me 6 Olympias", level: "PREP",
          line: "Boring food. Championship results." },
        { lane: "PREP", id: "KdX2kh4m5Tk", by: HANY, title: "Olympia prep begins (Hany Rambod)", level: "PREP",
          line: "Day one of prep: show up like it's show day." },
        { lane: "PREP", search: "Eric Helms natural bodybuilding contest prep", by: "Dr. Eric Helms (3DMJ)", title: "Natural contest prep, explained by a scientist", level: "PREP",
          line: "Evidence-based prep from a natural pro and researcher." },
        { lane: "PREP", search: "peak week explained science natural bodybuilding", by: "Search on YouTube", title: "Peak week, explained", level: "PREP",
          line: "No extreme water cuts. Plan it with your coach." },

        // ---------------- OLD SCHOOL: the legends ----------------
        { lane: "OLD", search: "Dorian Yates Blood and Guts training", by: "Dorian Yates", title: "Blood & Guts (1996)",
          line: "One all-out set. Then one more rep." },
        { lane: "OLD", search: "Ronnie Coleman The Unbelievable training", by: "Ronnie Coleman", title: "Ronnie Coleman: The Unbelievable (2000)",
          line: "Yeah buddy. Light weight." },
        { lane: "OLD", search: "Tom Platz 525 squat 23 reps Fred Hatfield", by: "Tom Platz", title: "The Great American Squat-Off (1992)",
          line: "23 reps with 525 lb. Your legs can do one more." },
        { lane: "OLD", search: "Pumping Iron Arnold Gold's Gym training", by: "Arnold Schwarzenegger", title: "Pumping Iron: Gold's Gym, 1975",
          line: "The golden era started with a pump." },
        { lane: "OLD", search: "Arnold Schwarzenegger 6 rules of success speech", by: "Arnold Schwarzenegger", title: "6 rules of success (speech)",
          line: "Trust yourself. Break some rules. Work like hell." },
        { lane: "OLD", id: "Pd_JPku3toI", by: "Jesse James West", title: "A day training with Ronnie Coleman",
          line: "The King still shows up." }
    ];

    const LANES = [
        { key: "ALL", label: "For you" },
        { key: "HYPE", label: "🔥 Hype" },
        { key: "COACH", label: "CBUM × Hany" },
        { key: "LEARN", label: "🧠 Science" },
        { key: "PREP", label: "🏆 Prep" },
        { key: "OLD", label: "Old school" }
    ];

    const LEVELS = [
        { key: "BEGINNER", label: "New to the gym" },
        { key: "LIFTER", label: "Lifting a while" },
        { key: "PREP", label: "In / after prep" }
    ];

    // Lane order per level for the "For you" mix
    const MIX = {
        BEGINNER: ["HYPE", "LEARN", "COACH", "OLD", "PREP"],
        LIFTER: ["HYPE", "COACH", "LEARN", "OLD", "PREP"],
        PREP: ["PREP", "COACH", "HYPE", "LEARN", "OLD"]
    };

    /** The reel list for a lane and level: "For you" interleaves lanes so motivation and science alternate. */
    function feed(lane, level) {
        if (lane !== "ALL") return ITEMS.filter(i => i.lane === lane);
        const order = MIX[level] || MIX.LIFTER;
        const pools = order.map(l => ITEMS.filter(i => i.lane === l
            && !(level !== "PREP" && i.level === "PREP")
            && !(level === "PREP" && i.level === "BEGINNER")));
        const out = [], seen = new Set();
        let added = true;
        while (added) {
            added = false;
            pools.forEach((p, n) => {
                const take = n === 0 ? 2 : 1;              // the level's main lane comes up most
                for (let k = 0; k < take && p.length; k++) {
                    const it = p.shift();
                    const key = it.id || it.search;
                    if (seen.has(key)) continue;
                    seen.add(key); out.push(it); added = true;
                }
            });
        }
        return out;
    }

    function thumb(it) {
        return it.id ? `https://i.ytimg.com/vi/${it.id}/${it.short ? "oardefault" : "hqdefault"}.jpg` : null;
    }

    return { ITEMS, LANES, LEVELS, feed, thumb };
})();
