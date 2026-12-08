/* FitJanta Learn library: daily science tips, guides and an exercise guide.
   Numbers follow published position stands and meta-analyses; each tip names its source.
   General education only, not medical advice. */
(function () {
    "use strict";

    // ---------- Daily science tips ----------
    // cat: training | nutrition | recovery | prep | supplements
    const TIPS = [
        { cat: "nutrition", title: "1.6 g of protein per kg covers most people", text: "Muscle gain from training levels off at about 1.6 g of protein per kg of body weight per day. Going up to 2.2 g/kg is a safe buffer if you want to be sure.", source: "Morton et al., 2018, British Journal of Sports Medicine (meta-analysis)" },
        { cat: "nutrition", title: "Spread protein over 3–4 meals", text: "About 0.4 g/kg per meal, eaten 3–4 times a day, keeps muscle building switched on better than one or two huge protein meals.", source: "Schoenfeld & Aragon, 2018, Journal of the ISSN" },
        { cat: "training", title: "10+ hard sets a week grows more muscle", text: "Muscles trained with 10 or more hard sets per week grew more than with fewer than 5. Build up slowly; more is only better if you can recover.", source: "Schoenfeld, Ogborn & Krieger, 2017, Journal of Sports Sciences (meta-analysis)" },
        { cat: "training", title: "Hit each muscle twice a week", text: "With the same weekly sets, training a muscle twice a week gave slightly more growth than once a week. Upper/lower or push/pull/legs splits do this easily.", source: "Schoenfeld, Ogborn & Krieger, 2016, Sports Medicine (meta-analysis)" },
        { cat: "training", title: "Light or heavy, effort is what counts", text: "Sets of about 30% to 85% of your max built similar muscle when taken close to failure. Heavy sets still win for raw strength.", source: "Schoenfeld et al., 2017, Journal of Strength & Conditioning Research (meta-analysis)" },
        { cat: "training", title: "Stop 0–3 reps short of failure", text: "Most growth comes from sets ending 0–3 reps before failure. Save true failure for the last set of isolation moves, not heavy squats.", source: "Refalo et al., 2023, Sports Medicine (meta-analysis)" },
        { cat: "training", title: "Rest 2–3 minutes on big lifts", text: "Lifters resting 3 minutes between compound sets grew more and got stronger than those resting 1 minute, because they kept more reps in each set.", source: "Schoenfeld et al., 2016, Journal of Strength & Conditioning Research" },
        { cat: "training", title: "Train the stretched position", text: "Overhead triceps extensions, where the muscle is stretched, grew the triceps more than pushdowns in the same people.", source: "Maeo et al., 2023, European Journal of Sport Science" },
        { cat: "training", title: "Full range of motion usually wins", text: "Lifting through a full range of motion gives equal or better muscle and strength gains than partial reps for most exercises.", source: "Schoenfeld & Grgic, 2020, SAGE Open Medicine (review)" },
        { cat: "training", title: "Think about the muscle on isolation work", text: "Lifters who focused on squeezing the biceps during curls grew their arms more than those who just moved the weight.", source: "Schoenfeld et al., 2018, European Journal of Sport Science" },
        { cat: "training", title: "Beginners can lose fat and gain muscle", text: "New lifters, people returning after a break and those with more body fat can build muscle while eating slightly below maintenance.", source: "Barakat et al., 2020, Strength & Conditioning Journal (review)" },
        { cat: "training", title: "Cardio barely hurts muscle gain", text: "Combining cardio with lifting mainly blunts explosive power. Running hurt more than cycling; keep cardio moderate and separate it from leg day when you can.", source: "Wilson et al., 2012, Journal of Strength & Conditioning Research (meta-analysis)" },
        { cat: "training", title: "Add weight or reps, week by week", text: "Progressive overload means slowly adding load, reps or sets. Log your lifts so you know what to beat next session.", source: "ACSM Position Stand: Progression Models in Resistance Training, 2009" },
        { cat: "nutrition", title: "The anabolic window is hours, not minutes", text: "Total daily protein matters far more than drinking a shake within 30 minutes. Eat a protein meal within a few hours either side of training.", source: "Schoenfeld, Aragon & Krieger, 2013, Journal of the ISSN (meta-analysis)" },
        { cat: "nutrition", title: "Eat carbs and protein 1–3 hours before", text: "A meal with carbs and protein 1–3 hours before training fuels hard sessions. Closer to the session, keep it small and low in fat and fibre.", source: "Kerksick et al., 2017, ISSN Position Stand: Nutrient Timing" },
        { cat: "nutrition", title: "Cut 0.5–1% of body weight per week", text: "Losing about 0.5–1% of body weight weekly protects muscle better than crash dieting. Slower is better the leaner you get.", source: "Helms, Aragon & Fitschen, 2014, Journal of the ISSN" },
        { cat: "nutrition", title: "Eat more protein when cutting", text: "During a cut, 2.3–3.1 g per kg of lean mass helps keep muscle, especially when you are already lean.", source: "Helms et al., 2014, IJSNEM (review)" },
        { cat: "nutrition", title: "Lean bulk: gain slowly", text: "Aim to gain about 0.25–0.5% of body weight per week in an off-season. Faster gain is mostly fat for anyone past the beginner stage.", source: "Iraki et al., 2019, Sports (off-season bodybuilding review)" },
        { cat: "nutrition", title: "Fibre: about 14 g per 1,000 kcal", text: "Fibre keeps you full on a cut and helps digestion on a bulk. Oats, dal, fruit, vegetables and whole grains get you there.", source: "Dietary Guidelines for Americans, 2020–2025" },
        { cat: "nutrition", title: "Alcohol slows recovery", text: "Drinking after training reduced muscle protein synthesis even when protein was eaten too. Keep it rare around hard sessions.", source: "Parr et al., 2014, PLOS ONE" },
        { cat: "nutrition", title: "Diet breaks can help fat loss", text: "Men who dieted in 2-week blocks with 2 weeks at maintenance between lost more fat than those who dieted straight through.", source: "Byrne et al., 2018, International Journal of Obesity (MATADOR trial)" },
        { cat: "nutrition", title: "Steps matter more than you think", text: "Everyday movement (NEAT) varies hugely between people and drops when you diet. Tracking daily steps keeps fat loss moving.", source: "Levine et al., 1999, Science" },
        { cat: "recovery", title: "Short sleep costs you muscle on a diet", text: "Dieters sleeping 5.5 hours lost far more muscle and less fat than when sleeping 8.5 hours on the same diet.", source: "Nedeltcheva et al., 2010, Annals of Internal Medicine" },
        { cat: "recovery", title: "Losing 2% body weight in sweat hurts performance", text: "Fluid losses above about 2% of body weight reduce endurance and focus. Weigh yourself before and after long sessions to learn your sweat rate.", source: "ACSM Position Stand: Exercise and Fluid Replacement, 2007" },
        { cat: "recovery", title: "Protein before bed works", text: "About 30–40 g of slow protein (casein, curd, paneer) before sleep raises overnight muscle building.", source: "Jäger et al., 2017, ISSN Position Stand: Protein and Exercise" },
        { cat: "supplements", title: "Creatine: 3–5 g a day, any time", text: "Creatine monohydrate is the most researched supplement for strength and muscle. Daily use matters; the time of day does not.", source: "Kreider et al., 2017, ISSN Position Stand: Creatine" },
        { cat: "supplements", title: "Caffeine: 3–6 mg per kg", text: "Caffeine about 60 minutes before training improves strength and endurance. Stop it 8+ hours before bed so it doesn't wreck sleep.", source: "Guest et al., 2021, ISSN Position Stand: Caffeine" },
        { cat: "supplements", title: "Beta-alanine helps 1–4 minute efforts", text: "4–6 g a day for at least 2–4 weeks helps high-rep sets and intervals. The tingling is harmless; split the dose to reduce it.", source: "Trexler et al., 2015, ISSN Position Stand: Beta-Alanine" },
        { cat: "prep", title: "Prep should start early", text: "Natural competitors are advised to diet slowly over a long prep, often 4–6 months, so they lose fat without flattening out.", source: "Helms, Aragon & Fitschen, 2014, Journal of the ISSN" },
        { cat: "prep", title: "Peak week: small changes only", text: "Research on peak week is limited. Big water and sodium cuts can make you look flat; most coaches now make small carb changes and keep water steady.", source: "Escalante et al., 2021, BMC Sports Science, Medicine & Rehabilitation (review)" },
        { cat: "prep", title: "Recovery after a show takes months", text: "Hormones, mood and hunger can take months to normalise after contest prep. Reverse diet calories up steadily rather than binge.", source: "Rossow et al., 2013, International Journal of Sports Physiology & Performance" }
    ];

    // ---------- Guides ----------
    // Each section: { h, p } or { h, list: [] }
    const GUIDES = [
        {
            id: "first-12-weeks", title: "Your first 12 weeks in the gym", level: "Beginner", minutes: 6, icon: "bi-signpost-split", goals: ["MAINTAIN", "BUILD_MUSCLE", "LOSE_FAT", "STRENGTH"],
            intro: "The first three months decide whether lifting becomes a habit. Keep it simple, learn the lifts and show up.",
            numbers: [["3", "sessions a week"], ["2–3", "sets per exercise"], ["1.6 g/kg", "protein daily"]],
            sections: [
                { h: "How to train", list: ["Train full body 3 times a week, with a rest day between sessions.", "Use 5–6 exercises: a squat, a hinge (deadlift or hip thrust), a push, a pull, an overhead press and some core work.", "Do 2–3 sets of 8–12 reps. Stop when 1–2 more reps would still be possible with clean form.", "Add a little weight once you hit the top of the rep range on all sets."] },
                { h: "Learn the movement first", p: "Start lighter than you think. Your nervous system is learning the lift, and most early strength gains come from better coordination, not bigger muscles. Film a set from the side to check your form." },
                { h: "What to eat", list: ["Hit roughly 1.6 g of protein per kg of body weight every day.", "Eat mostly whole foods: dal, eggs, chicken, paneer, curd, rice, roti, fruit and vegetables.", "Drink 2–3 litres of water a day, more on hot or long training days."] },
                { h: "Common beginner mistakes", list: ["Changing programmes every week. Stick to one for at least 8 weeks.", "Ego lifting with bad form. It slows progress and invites injury.", "Skipping legs. Lower body is half your muscle.", "Not sleeping enough. Aim for 7–9 hours."] },
                { h: "When to move on", p: "When you can't add weight or reps for 2–3 weeks in a row despite good sleep and food, move to an upper/lower or push/pull/legs split with more weekly sets." }
            ]
        },
        {
            id: "hypertrophy", title: "How muscle actually grows", level: "Intermediate", minutes: 7, icon: "bi-graph-up-arrow", goals: ["BUILD_MUSCLE"],
            intro: "Muscle grows from enough hard sets, near failure, over time, backed by protein and sleep. Everything else is detail.",
            numbers: [["10–20", "hard sets per muscle a week"], ["0–3", "reps in reserve"], ["2×", "per muscle a week"]],
            sections: [
                { h: "Volume", p: "Count hard sets per muscle per week. Most people grow well on 10–20. Start near the low end and add sets only when you have stopped progressing and are recovering well." },
                { h: "Effort", p: "A set only counts if it is hard. End most sets 0–3 reps before failure. Light weights work too, as long as you push close to failure." },
                { h: "Exercise choice", list: ["Pick lifts you can feel in the target muscle and load safely.", "Include movements that load the muscle in a stretched position: incline curls, overhead extensions, Romanian deadlifts, deep squats.", "Keep your main lifts the same for 6–12 weeks so you can track progress."] },
                { h: "Rest between sets", p: "Rest 2–3 minutes on compound lifts and 1–2 minutes on isolation moves. Short rest makes the next set worse, which means less total work." },
                { h: "Progression", p: "Write down weight and reps. Each week, try to beat last time by one rep or a small weight jump. If performance drops for two weeks, take a lighter deload week." },
                { h: "Food and sleep", list: ["1.6–2.2 g of protein per kg daily.", "A small calorie surplus speeds growth once you are past beginner gains.", "7–9 hours of sleep. Growth happens while you recover, not while you lift."] }
            ]
        },
        {
            id: "cutting", title: "Cutting without losing muscle", level: "All levels", minutes: 7, icon: "bi-scissors", goals: ["LOSE_FAT"],
            intro: "A good cut keeps your strength and muscle while the fat comes off. Go slow, keep lifting heavy and eat plenty of protein.",
            numbers: [["0.5–1%", "body weight lost a week"], ["2.3–3.1 g", "protein per kg lean mass"], ["8k–12k", "daily steps"]],
            sections: [
                { h: "Set your deficit", p: "Start about 300–500 kcal below maintenance. Aim to lose 0.5–1% of body weight per week, averaged over the week. Leaner people should stay near 0.5%." },
                { h: "Keep training heavy", p: "Lifting is the signal that tells your body to keep muscle. Keep your weights as high as you can; it's fine to drop a few sets as recovery gets harder late in the cut." },
                { h: "Protein and food choices", list: ["Eat high protein: lean meat, fish, eggs, paneer, curd, whey, soya chunks.", "Fill up on vegetables, fruit and high-fibre foods.", "Keep carbs around training to keep sessions strong."] },
                { h: "Cardio and steps", p: "Walk first. Daily steps burn calories without hurting recovery. Add 2–3 sessions of low-impact cardio if fat loss stalls." },
                { h: "Track the right things", list: ["Weigh in daily, same time, and use the weekly average.", "Take progress photos and waist measurements every 2 weeks.", "If the weekly average hasn't moved for 2 weeks, drop 100–200 kcal or add steps."] },
                { h: "Diet breaks", p: "Every 6–10 weeks, a week or two at maintenance can help hunger, mood and training. You lose no progress; you just pause the deficit." }
            ]
        },
        {
            id: "lean-bulk", title: "Lean bulking", level: "Intermediate", minutes: 5, icon: "bi-box-arrow-up", goals: ["BUILD_MUSCLE", "STRENGTH"],
            intro: "Gain muscle without piling on fat by eating a small surplus and training hard.",
            numbers: [["+200–300", "kcal over maintenance"], ["0.25–0.5%", "weight gain a week"], ["1.6–2.2 g/kg", "protein"]],
            sections: [
                { h: "Size of the surplus", p: "Start 200–300 kcal above maintenance. Beginners can gain a bit faster; experienced lifters should go slower because they build muscle slowly." },
                { h: "Check your rate", list: ["Aim for 0.25–0.5% of body weight per week.", "Gaining faster? Cut 100–150 kcal.", "Not moving for 2 weeks? Add 100–150 kcal."] },
                { h: "Training", p: "Push progressive overload on your main lifts and add sets gradually. The surplus only becomes muscle if your training asks for it." },
                { h: "Easy extra calories", list: ["Whole milk, curd, peanut butter, nuts, ghee in moderation, bananas, rice and oats.", "Add a liquid meal (milk, oats, banana, whey) if you struggle to eat enough."] },
                { h: "When to stop", p: "Most people bulk until they reach a body fat they don't like, then do a short cut. Long, slow bulks keep you leaner than repeated dirty bulks." }
            ]
        },
        {
            id: "recomp", title: "Body recomposition", level: "Beginner", minutes: 4, icon: "bi-arrow-left-right", goals: ["MAINTAIN", "LOSE_FAT"],
            intro: "Lose fat and gain muscle at the same time. It works best for beginners, people returning to training and those with more body fat.",
            numbers: [["−0 to −300", "kcal from maintenance"], ["2 g/kg", "protein"], ["3–4", "lifting days"]],
            sections: [
                { h: "Who it works for", p: "New lifters, people coming back after time off and people with higher body fat see the best results. Very lean, advanced lifters usually do better with a separate bulk and cut." },
                { h: "How to do it", list: ["Eat at maintenance or a small deficit.", "Keep protein high, around 2 g/kg.", "Lift 3–4 times a week with progressive overload.", "Sleep 7–9 hours."] },
                { h: "Measure it right", p: "The scale may barely move. Track waist size, photos and the weights you lift. If your waist shrinks while your lifts go up, it is working." }
            ]
        },
        {
            id: "contest-prep", title: "Contest prep: the long game", level: "Prep", minutes: 8, icon: "bi-trophy", goals: ["LOSE_FAT", "BUILD_MUSCLE"],
            intro: "Stage condition is a slow, planned descent in body fat while holding as much muscle as possible. Most natural athletes need 16–24 weeks or more.",
            numbers: [["16–24+", "weeks"], ["0.5–1%", "weekly loss"], ["2.3–3.1 g", "protein per kg lean mass"]],
            sections: [
                { h: "Start leaner, start earlier", p: "Begin prep in reasonable shape and give yourself more time than you think. Arriving early lets you rest, refine and walk on stage fuller." },
                { h: "Rate of loss", p: "Aim for 0.5–1% of body weight per week, slowing toward 0.5% in the last weeks. Faster drops in the final stages cost muscle." },
                { h: "Training through prep", list: ["Keep heavy work in the programme to keep muscle.", "Reduce volume slightly as recovery falls.", "Keep posing practice daily from 12+ weeks out; it is a skill and it is cardio."] },
                { h: "Cardio", p: "Increase steps first, then add low-intensity cardio. Add it gradually so you have room to increase later, rather than starting with hours a day." },
                { h: "Check-ins", list: ["Same-condition photos weekly.", "Morning weigh-ins averaged over the week.", "Notes on hunger, sleep, mood and training performance.", "A coach or training partner who can judge your look objectively."] },
                { h: "Health warning", p: "Very low body fat stresses hormones, mood and sleep. Get regular check-ups, and stop or slow down if your health suffers. No show is worth lasting harm." }
            ]
        },
        {
            id: "peak-week", title: "Peak week and show day", level: "Prep", minutes: 6, icon: "bi-stars", goals: ["LOSE_FAT"],
            intro: "Peak week fine-tunes how you look. It cannot fix being too fat, and dramatic tricks usually backfire.",
            numbers: [["7", "days out to start"], ["Small", "carb changes"], ["Steady", "water"]],
            sections: [
                { h: "What the evidence says", p: "Research on peak week is limited. Reviews suggest raising carbs moderately to fill out glycogen, while large water and sodium cuts often make athletes look flat and feel weak." },
                { h: "Common approach", list: ["Early in the week: train normally, keep diet steady.", "Mid-week: lighter pump training, gradual carb increase.", "Final 1–2 days: higher carbs from familiar foods, normal water, no new foods."] },
                { h: "Practise it first", p: "Run a mock peak 3–6 weeks out so you know how your body responds to more carbs. Take photos each morning and evening." },
                { h: "Show day", list: ["Eat small, familiar meals through the day.", "Pump up for 10–15 minutes backstage with light bands and push-ups.", "Bring water, rice cakes, jam or honey, a towel and your tan touch-up kit."] },
                { h: "Avoid", list: ["Diuretics or extreme water cutting. They are dangerous and can cause cramps, dizziness and heart rhythm problems.", "Trying anything for the first time in show week."] }
            ]
        },
        {
            id: "after-the-show", title: "Recovering after a show", level: "Prep", minutes: 4, icon: "bi-arrow-repeat", goals: ["LOSE_FAT", "MAINTAIN"],
            intro: "The weeks after a show matter as much as prep. Bring calories up with a plan so hunger and rebound don't take over.",
            numbers: [["+100–200", "kcal each week"], ["4–12", "weeks to recover"]],
            sections: [
                { h: "Reverse or recover", p: "Some athletes raise calories quickly to maintenance, others slowly week by week. Either way, have a plan written before the show." },
                { h: "Expect some regain", p: "Gaining a few kilos of water, glycogen and some fat is normal and healthy. Stage condition isn't meant to be kept." },
                { h: "Look after your head", p: "Low mood, food obsession and body image worries are common after prep. Talk to someone you trust, and seek professional help if they last." }
            ]
        },
        {
            id: "recovery", title: "Recovery: sleep, stress and deloads", level: "All levels", minutes: 5, icon: "bi-moon-stars", goals: ["MAINTAIN", "BUILD_MUSCLE", "LOSE_FAT", "STRENGTH"],
            intro: "You don't grow in the gym. You grow when you recover from it.",
            numbers: [["7–9 h", "sleep"], ["1 in 4–8", "weeks as a deload"], ["2–3 L", "water a day"]],
            sections: [
                { h: "Sleep", list: ["Aim for 7–9 hours with a fixed wake-up time.", "Keep the room dark and cool.", "Cut caffeine 8+ hours before bed and screens in the last hour."] },
                { h: "Deloads", p: "Every 4–8 weeks, or when performance drops for two weeks running, train with about half the sets and lighter weights for a week." },
                { h: "Signs you need more recovery", list: ["Lifts dropping for 2+ weeks.", "Poor sleep and a high resting heart rate.", "Aching joints and low motivation."] },
                { h: "Stress counts too", p: "Work and life stress use the same recovery budget as training. In stressful weeks, train a little less rather than skipping completely." }
            ]
        },
        {
            id: "supplements", title: "Supplements that actually work", level: "All levels", minutes: 5, icon: "bi-capsule", goals: ["MAINTAIN", "BUILD_MUSCLE", "LOSE_FAT", "STRENGTH"],
            intro: "Food, training and sleep do 95% of the work. A few supplements have good evidence for the last bit.",
            numbers: [["3–5 g", "creatine daily"], ["3–6 mg/kg", "caffeine"], ["20–40 g", "whey per serving"]],
            sections: [
                { h: "Good evidence", list: ["Creatine monohydrate: 3–5 g daily for strength and muscle.", "Caffeine: 3–6 mg per kg about an hour before training.", "Whey or plant protein: a convenient way to hit your protein target."] },
                { h: "Situational", list: ["Beta-alanine: 4–6 g daily for high-rep sets and intervals.", "Vitamin D: if a blood test shows you're low, especially with little sun.", "Electrolytes: for long, sweaty sessions."] },
                { h: "Skip these", list: ["BCAAs if you already eat enough protein.", "Fat burners. Mostly caffeine with a big markup.", "Anything promising hormone-level results."] },
                { h: "Buy safely", p: "Choose brands with third-party testing. Check with a doctor before starting supplements if you have a medical condition or take medicine." }
            ]
        }
    ];

    // ---------- Exercise guide ----------
    const MUSCLES = [
        { id: "chest", name: "Chest", icon: "bi-heart", exercises: [
            { name: "Barbell bench press", kind: "Compound", sets: "3–4 × 5–10", cues: ["Shoulder blades pinched and down", "Feet planted, slight arch", "Bar touches lower chest, elbows about 45° from the body"], mistakes: ["Bouncing the bar off the chest", "Elbows flared straight out"], tip: "Use a spotter or safety pins when you push near failure." },
            { name: "Incline dumbbell press", kind: "Compound", sets: "3 × 8–12", cues: ["Bench at 30°", "Lower until you feel a deep stretch", "Press up and slightly in"], mistakes: ["Bench too steep (turns into a shoulder press)", "Cutting the range short"], tip: "Great for the upper chest that many lifters lack." },
            { name: "Cable fly", kind: "Isolation", sets: "2–3 × 10–15", cues: ["Slight bend in the elbows, fixed", "Open wide for the stretch", "Squeeze hands together in front of the chest"], mistakes: ["Turning it into a press", "Going too heavy to control"], tip: "Set cables at shoulder height or lower for a strong stretch." }
        ] },
        { id: "back", name: "Back", icon: "bi-arrows-collapse", exercises: [
            { name: "Pull-up / lat pulldown", kind: "Compound", sets: "3–4 × 6–12", cues: ["Start from a full hang", "Drive elbows down to your sides", "Chest up toward the bar"], mistakes: ["Half reps at the top", "Swinging with the hips"], tip: "Use the pulldown until you can do 8 clean pull-ups." },
            { name: "Barbell or dumbbell row", kind: "Compound", sets: "3–4 × 8–12", cues: ["Hinge to about 45° with a flat back", "Pull toward the hip", "Pause briefly at the top"], mistakes: ["Standing up as you row", "Rounding the lower back"], tip: "A chest-supported row takes your lower back out of it." },
            { name: "Seated cable row", kind: "Compound", sets: "3 × 10–12", cues: ["Sit tall", "Let the shoulders reach forward for the stretch", "Pull elbows back past the torso"], mistakes: ["Rocking the torso back and forth", "Shrugging the shoulders up"], tip: "Try a wide grip for the upper back and a close grip for the lats." }
        ] },
        { id: "shoulders", name: "Shoulders", icon: "bi-triangle", exercises: [
            { name: "Overhead press", kind: "Compound", sets: "3–4 × 5–10", cues: ["Squeeze glutes and brace", "Bar starts at the collarbone", "Push your head through at the top"], mistakes: ["Leaning way back", "Pressing in front of the face"], tip: "Seated dumbbell presses work well if standing hurts your back." },
            { name: "Lateral raise", kind: "Isolation", sets: "3–4 × 12–20", cues: ["Slight lean forward", "Lead with the elbows", "Raise to shoulder height"], mistakes: ["Swinging the weight up", "Shrugging with the traps"], tip: "Cable lateral raises keep tension at the bottom." },
            { name: "Rear delt fly / face pull", kind: "Isolation", sets: "3 × 12–20", cues: ["Arms out wide", "Squeeze the back of the shoulders", "Control the return"], mistakes: ["Using the whole back to row it", "Going too heavy"], tip: "Healthy shoulders need rear delt work; do it often." }
        ] },
        { id: "biceps", name: "Biceps", icon: "bi-lightning", exercises: [
            { name: "Barbell curl", kind: "Isolation", sets: "3 × 8–12", cues: ["Elbows pinned to the sides", "Curl all the way up", "Lower slowly"], mistakes: ["Swinging the hips", "Elbows drifting forward"], tip: "An EZ bar is kinder to the wrists." },
            { name: "Incline dumbbell curl", kind: "Isolation", sets: "3 × 10–12", cues: ["Bench at about 45°", "Arms hang straight down for a big stretch", "Turn the palms up as you curl"], mistakes: ["Bringing the elbows forward", "Cutting the stretch short"], tip: "Training the stretched position helps growth." },
            { name: "Hammer curl", kind: "Isolation", sets: "2–3 × 10–15", cues: ["Palms face each other", "Curl across or straight up", "Keep the wrists neutral"], mistakes: ["Rushing the reps", "Swinging"], tip: "Builds the brachialis and forearms for thicker arms." }
        ] },
        { id: "triceps", name: "Triceps", icon: "bi-chevron-double-down", exercises: [
            { name: "Overhead cable / dumbbell extension", kind: "Isolation", sets: "3 × 10–15", cues: ["Elbows point forward and up", "Lower deep behind the head", "Lock out fully"], mistakes: ["Flaring the elbows wide", "Short range"], tip: "Shown in research to grow the triceps more than pushdowns." },
            { name: "Close-grip bench press", kind: "Compound", sets: "3 × 6–10", cues: ["Hands shoulder-width apart", "Elbows tucked", "Touch the lower chest"], mistakes: ["Grip too narrow (hurts wrists)", "Elbows flaring"], tip: "A heavy option that also builds your bench." },
            { name: "Rope pushdown", kind: "Isolation", sets: "2–3 × 12–15", cues: ["Elbows at your sides", "Split the rope at the bottom", "Control the way up"], mistakes: ["Leaning over the weight", "Letting elbows drift"], tip: "A good finisher once heavier work is done." }
        ] },
        { id: "quads", name: "Quads", icon: "bi-person-standing", exercises: [
            { name: "Back squat", kind: "Compound", sets: "3–4 × 5–10", cues: ["Brace hard before each rep", "Knees track over the toes", "Squat as deep as you can with a neutral back"], mistakes: ["Knees caving in", "Heels lifting"], tip: "Heel-elevated squats or a safety bar can help with mobility." },
            { name: "Leg press", kind: "Compound", sets: "3 × 10–15", cues: ["Feet mid-platform", "Lower until hips start to curl", "Push through the whole foot"], mistakes: ["Locking the knees hard", "Lower back peeling off the pad"], tip: "Lets you push the quads hard with less back fatigue." },
            { name: "Bulgarian split squat", kind: "Compound", sets: "3 × 8–12 each leg", cues: ["Back foot on a bench", "Drop straight down", "Front knee travels forward"], mistakes: ["Stance too short", "Pushing off the back leg"], tip: "Fixes left-right imbalances and builds balance." }
        ] },
        { id: "posterior", name: "Hamstrings & glutes", icon: "bi-arrow-down-up", exercises: [
            { name: "Romanian deadlift", kind: "Compound", sets: "3 × 6–10", cues: ["Soft knees, push the hips back", "Bar slides down the thighs", "Stop when the hamstrings are fully stretched"], mistakes: ["Rounding the back", "Turning it into a squat"], tip: "One of the best moves for the hamstrings in the stretched position." },
            { name: "Hip thrust", kind: "Compound", sets: "3 × 8–12", cues: ["Upper back on a bench", "Chin tucked, ribs down", "Squeeze glutes hard at the top"], mistakes: ["Arching the lower back at the top", "Feet too far out"], tip: "Use a pad on the bar; it's the glutes' main builder." },
            { name: "Seated leg curl", kind: "Isolation", sets: "3 × 10–15", cues: ["Lean forward slightly", "Curl fully", "Lower slowly"], mistakes: ["Lifting the hips off the seat", "Rushing the negative"], tip: "Seated curls tend to beat lying curls for growth because of the hip position." }
        ] },
        { id: "calves", name: "Calves", icon: "bi-arrow-up", exercises: [
            { name: "Standing calf raise", kind: "Isolation", sets: "3–4 × 8–15", cues: ["Full stretch at the bottom with a 1–2 second pause", "Rise onto the big toe", "Squeeze at the top"], mistakes: ["Bouncing", "Half reps"], tip: "Calves respond to the stretch; don't skip the pause." },
            { name: "Seated calf raise", kind: "Isolation", sets: "3 × 12–20", cues: ["Knees bent at 90°", "Deep stretch", "Slow and controlled"], mistakes: ["Using momentum", "Short range"], tip: "Targets the soleus under the main calf muscle." }
        ] },
        { id: "core", name: "Core", icon: "bi-circle", exercises: [
            { name: "Hanging leg raise", kind: "Isolation", sets: "3 × 8–15", cues: ["Tilt the pelvis up, not just the legs", "No swinging", "Lower slowly"], mistakes: ["Using hip flexors only", "Kipping"], tip: "Bend the knees to make it easier." },
            { name: "Cable crunch", kind: "Isolation", sets: "3 × 10–15", cues: ["Kneel facing the cable", "Curl the ribs toward the hips", "Keep the hips still"], mistakes: ["Pulling with the arms", "Sitting back on the heels"], tip: "Abs grow like any muscle; load them." },
            { name: "Plank / ab wheel", kind: "Stability", sets: "3 × 20–45 s / 6–12", cues: ["Ribs down, glutes tight", "Straight line from head to heels", "Breathe while bracing"], mistakes: ["Hips sagging", "Holding the breath"], tip: "Strong bracing protects your back on squats and deadlifts." }
        ] }
    ];

    const CAT_LABEL = { training: "Training", nutrition: "Nutrition", recovery: "Recovery", prep: "Contest prep", supplements: "Supplements" };
    const CAT_ICON = { training: "bi-lightning-charge", nutrition: "bi-egg-fried", recovery: "bi-moon-stars", prep: "bi-trophy", supplements: "bi-capsule" };

    const dayIndex = () => Math.floor((Date.now() - new Date().getTimezoneOffset() * 60000) / 86400000);

    // Today's tip; optionally from one category. Same tip all day.
    function tipOfDay(cat, offset = 0) {
        const pool = cat ? TIPS.filter(t => t.cat === cat) : TIPS;
        return pool[(dayIndex() + offset) % pool.length];
    }
    function exerciseOfDay() {
        const all = MUSCLES.flatMap(m => m.exercises.map(e => ({ ...e, muscle: m.name, muscleId: m.id })));
        return all[dayIndex() % all.length];
    }
    function guidesFor(goal) {
        return GUIDES.filter(g => !goal || g.goals.includes(goal));
    }
    function formLink(name) { return "https://www.youtube.com/results?search_query=" + encodeURIComponent(name + " proper form"); }

    window.FJ_LEARN = { TIPS, GUIDES, MUSCLES, CAT_LABEL, CAT_ICON, tipOfDay, exerciseOfDay, guidesFor, formLink };
})();
