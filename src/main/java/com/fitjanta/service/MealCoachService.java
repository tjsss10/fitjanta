package com.fitjanta.service;

import com.fitjanta.model.User;
import com.fitjanta.service.NutritionAiService.FoodInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pre- and post-workout meal coach.
 *
 * Works fully offline: it reads the question (before/after training, how long until
 * the session, veg/egg/non-veg, workout type), works out carb and protein targets
 * from the member's body weight and goal, and builds real meals from the Food AI
 * database with exact portions and macros.
 *
 * The numbers follow the sports-nutrition consensus:
 *  - ISSN position stand on nutrient timing (Kerksick et al., 2017)
 *  - ISSN position stand on protein (Jäger et al., 2017): ~0.4 g/kg per meal, 20-40 g
 *  - ISSN position stand on caffeine (Guest et al., 2021): 3-6 mg/kg, 30-60 min before
 *  - ACSM/AND/DC joint position on nutrition and athletic performance (Thomas et al., 2016)
 *
 * Optional: when app.ai.key is set, an AI model rewrites the answer conversationally.
 * It is given the computed plan and told not to change the numbers. Without a key,
 * or if the AI call fails, the offline answer is used.
 */
@Service
public class MealCoachService {

    private static final Logger log = LoggerFactory.getLogger(MealCoachService.class);

    /** logAs = how to type this food into Food AI (its main alias). */
    public record MealItem(String food, double qty, String unit, int grams,
                           int kcal, double protein, double carbs, double fat, String logAs) {
    }

    public record MealIdea(String title, String diet, List<MealItem> items,
                           int kcal, int protein, int carbs, int fat, String why) {
    }

    public record Reply(String text, List<MealIdea> meals, List<String> tips, List<String> suggestions,
                        String when, Integer minutes, String diet, String source) {
    }

    private record Plan(String when, int minutes, int proteinG, int carbsG, int fatCapG, String headline) {
    }

    private record Template(String title, String diet, String protein, String carb, String extra, boolean quick) {
    }

    private final NutritionAiService foods;
    private final FitnessTargetsService targets;
    private final String aiKey;
    private final String aiModel;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();

    public MealCoachService(NutritionAiService foods, FitnessTargetsService targets,
                            @Value("${app.ai.key:}") String aiKey,
                            @Value("${app.ai.model:claude-haiku-5-5}") String aiModel) {
        this.foods = foods;
        this.targets = targets;
        this.aiKey = aiKey == null ? "" : aiKey.trim();
        this.aiModel = aiModel;
    }

    public boolean aiEnabled() {
        return !aiKey.isEmpty();
    }

    // ------------------------------------------------------------------
    // Understanding the question
    // ------------------------------------------------------------------

    private static final Pattern MINUTES = Pattern.compile(
            "(\\d+(?:\\.\\d+)?)\\s*(min|mins|minute|minutes|m\\b|hr|hrs|hour|hours|h\\b)");

    static Integer readMinutes(String t) {
        if (t.contains("half an hour") || t.contains("half hour")) return 30;
        if (t.contains("an hour and a half") || t.contains("hour and half")) return 90;
        Matcher m = MINUTES.matcher(t);
        if (m.find()) {
            double n = Double.parseDouble(m.group(1));
            return (int) Math.round(m.group(2).startsWith("h") ? n * 60 : n);
        }
        if (t.matches(".*\\b(an|one) hour\\b.*")) return 60;
        if (t.contains("right now") || t.contains("in a bit") || t.contains("soon")) return 30;
        return null;
    }

    static String readWhen(String t) {
        if (t.matches(".*\\b(post|after|finished|done with|just trained|just worked out|recovery)\\b.*")) return "POST";
        if (t.matches(".*\\b(pre|before|going to (the )?gym|heading to|about to train|fuel)\\b.*")) return "PRE";
        if (t.matches(".*\\b(gym|workout|training|train|session|lifting|match|run)\\s+(is\\s+)?in\\s+(\\d|an?\\b|half).*")) return "PRE";
        return null;
    }

    static String readDiet(String t) {
        if (t.contains("vegan") || t.contains("plant based") || t.contains("plant-based")) return "VEGAN";
        if (t.matches(".*\\b(non ?-?veg|nonveg|chicken|fish|meat|mutton)\\b.*")) return "NONVEG";
        if (t.matches(".*\\b(eggetarian|eggs?)\\b.*") && !t.contains("no egg")) return "EGG";
        if (t.matches(".*\\b(veg|vegetarian|jain|no egg)\\b.*")) return "VEG";
        return null;
    }

    static String readWorkout(String t) {
        if (t.matches(".*\\b(leg|legs|squat|deadlift|heavy|powerlifting|strength)\\b.*")) return "HEAVY";
        if (t.matches(".*\\b(run|running|cardio|cycling|swim|hiit|football|cricket|match|marathon)\\b.*")) return "ENDURANCE";
        if (t.matches(".*\\b(yoga|walk|mobility|light)\\b.*")) return "LIGHT";
        return "GYM";
    }

    // ------------------------------------------------------------------
    // Answering
    // ------------------------------------------------------------------

    public Reply answer(User u, String message, String whenHint, Integer minutesHint, String dietHint) {
        String t = message == null ? "" : message.toLowerCase(Locale.ROOT).trim();
        double kg = u.getWeightKg() == null ? 70 : u.getWeightKg();
        String goal = u.getGoal();

        String diet = dietHint != null ? dietHint : Optional.ofNullable(readDiet(t)).orElse(u.getDietType());
        String when = whenHint != null ? whenHint : readWhen(t);
        Integer minutes = minutesHint != null ? minutesHint : readMinutes(t);
        String workout = readWorkout(t);
        // "leg day in 45 min": a time ahead with no "after" means before training
        if (when == null && minutes != null && t.matches(".*\\bin\\s+(\\d|an?\\b|half).*")) when = "PRE";

        Reply topic = topicAnswer(t, u, kg, goal, diet);
        if (topic != null) return polish(u, message, topic);

        if (when == null) {
            // General "what should I eat" with no timing: ask, but still help
            return polish(u, message, new Reply(
                    "Happy to plan it. Is this before or after your workout? Tell me how long until you train, "
                            + "and whether you eat veg, eggs or non-veg, and I'll give exact portions.",
                    List.of(), List.of(dailyLine(u)),
                    List.of("Pre-workout in 2 hours", "Pre-workout in 45 min", "Post-workout meal", "I'm vegetarian"),
                    null, null, diet, "offline"));
        }

        Plan plan = "PRE".equals(when) ? prePlan(kg, goal, minutes == null ? 90 : minutes, workout)
                : postPlan(kg, goal, workout);
        List<MealIdea> meals = buildMeals(plan, diet);

        List<String> tips = new ArrayList<>();
        if ("PRE".equals(when)) {
            int m = plan.minutes();
            if (m < 60) tips.add("Keep fat, fibre and big salads for after training: they slow digestion and can cause cramps.");
            if (m <= 75 && !"LIGHT".equals(workout)) {
                int caffeine = (int) Math.min(200, Math.round(kg * 3 / 10.0) * 10);
                boolean late = LocalTime.now().getHour() >= 16;
                tips.add("Optional caffeine: about " + caffeine + " mg (≈3 mg/kg, a strong black coffee) 30-60 min before."
                        + (late ? " It's late in the day, so skip it if it hurts your sleep." : ""));
            }
            if ("ENDURANCE".equals(workout)) tips.add("Training over 60-90 min? Sip 30-60 g carbs per hour (sports drink, banana, dates) and add electrolytes when you sweat a lot.");
            tips.add("Drink 400-600 ml water in the 2 hours before you train.");
        } else {
            tips.add("Eat this within about 2 hours. If you trained fasted, eat sooner.");
            tips.add("Your total protein for the day matters more than the exact minute you eat it.");
            if ("LOSE_FAT".equals(goal)) tips.add("On a cut, keep the protein high and let carbs fit your daily calories.");
            if ("BUILD_MUSCLE".equals(goal)) tips.add("Bulking? This is a great place for most of the day's carbs: refuel and grow.");
        }
        tips.add(dailyLine(u));

        List<String> next = "PRE".equals(when)
                ? List.of("What about after the workout?", "Only 20 min left", "Should I take caffeine?", "Make it vegetarian")
                : List.of("What should I eat before training?", "Is whey necessary?", "Make it vegetarian", "High protein snack ideas");

        return polish(u, message, new Reply(plan.headline(), meals, tips, next, when, plan.minutes(), diet, "offline"));
    }

    private String dailyLine(User u) {
        FitnessTargetsService.Targets tg = targets.targetsFor(u);
        return "Your daily targets: " + tg.calories() + " kcal, " + tg.proteinG() + " g protein, "
                + tg.carbsG() + " g carbs, " + tg.fatG() + " g fat.";
    }

    // ---- Timing plans -------------------------------------------------

    private Plan prePlan(double kg, String goal, int minutes, String workout) {
        boolean cut = "LOSE_FAT".equals(goal);
        boolean grow = "BUILD_MUSCLE".equals(goal) || "STRENGTH".equals(goal) || "HEAVY".equals(workout);
        int protein, carbs, fat;
        String head;
        if (minutes >= 150) {
            protein = clamp(kg * 0.4, 25, 50);
            carbs = (int) Math.round(kg * (cut ? 0.7 : grow ? 1.3 : 1.0));
            fat = 20;
            head = "You have about " + hoursText(minutes) + ", so eat a full meal now: around " + carbs + " g carbs and "
                    + protein + " g protein, with moderate fat. It will be digested by the time you train.";
        } else if (minutes >= 60) {
            protein = clamp(kg * 0.3, 20, 35);
            carbs = (int) Math.round(kg * (cut ? 0.5 : grow ? 0.9 : 0.7));
            fat = 10;
            head = "With " + minutes + " min to go, have a light meal: about " + carbs + " g easy carbs and " + protein
                    + " g protein, low in fat and fibre so it digests fast.";
        } else if (minutes >= 30) {
            protein = cut ? 15 : 10;
            carbs = (int) Math.round(kg * (cut ? 0.3 : 0.45));
            fat = 5;
            head = "Only " + minutes + " min left: go for a small, fast-digesting snack, about " + carbs
                    + " g carbs and a little protein. Nothing heavy or oily.";
        } else {
            protein = 0;
            carbs = Math.max(15, Math.min(30, (int) Math.round(kg * 0.3)));
            fat = 3;
            head = "Training in under 30 min? Just a quick " + carbs + " g of simple carbs and some water. "
                    + "Save the real meal for after.";
        }
        return new Plan("PRE", minutes, protein, carbs, fat, head);
    }

    private Plan postPlan(double kg, String goal, String workout) {
        int protein = clamp(kg * 0.4, 25, 50);
        double perKg = switch (goal) {
            case "LOSE_FAT" -> 0.5;
            case "BUILD_MUSCLE", "STRENGTH" -> 1.0;
            default -> 0.8;
        };
        if ("ENDURANCE".equals(workout)) perKg += 0.3;
        int carbs = (int) Math.round(kg * perKg);
        String head = "Post-workout: aim for about " + protein + " g protein (≈0.4 g per kg of your " + Math.round(kg)
                + " kg) and " + carbs + " g carbs to refuel, within the next 2 hours.";
        return new Plan("POST", 0, protein, carbs, 25, head);
    }

    // ---- Building real meals from the food database --------------------

    private static final List<Template> FULL = List.of(
            new Template("Chicken, rice & veg", "NONVEG", "Grilled Chicken", "Steamed Rice", "Mixed Veg Sabzi", false),
            new Template("Fish & potatoes", "NONVEG", "Basa Fish", "Boiled Potato", "Green Salad", false),
            new Template("Chicken keema & roti", "NONVEG", "Chicken Keema", "Roti", null, false),
            new Template("Egg whites, eggs & toast", "EGG", "Egg White Omelette", "Brown Bread", "Boiled Egg", false),
            new Template("Eggs & oats bowl", "EGG", "Boiled Egg", "Oats", "Banana", false),
            new Template("Paneer & roti", "VEG", "Low-fat Paneer", "Roti", "Mixed Veg Sabzi", false),
            new Template("Soya rice bowl", "VEG", "Soya Chunks", "Steamed Rice", "Curd", false),
            new Template("Protein curd & oats", "VEG", "Skyr / High-protein Curd", "Oats", "Banana", false),
            new Template("Tofu rice bowl", "VEGAN", "Tofu", "Steamed Rice", "Mixed Veg Sabzi", false),
            new Template("Soya & roti", "VEGAN", "Soya Chunks", "Roti", null, false)
    );

    private static final List<Template> QUICK = List.of(
            new Template("Whey & banana", "VEG", "Whey Protein", "Banana", null, true),
            new Template("Curd, banana & honey", "VEG", "Curd", "Banana", "Honey", true),
            new Template("Egg whites & toast with honey", "EGG", "Egg White", "White Bread", "Honey", true),
            new Template("Plant shake & banana", "VEGAN", "Plant Protein", "Banana", null, true),
            new Template("Rice cakes & honey", "VEGAN", null, "Rice Cakes", "Honey", true),
            new Template("Dates & coconut water", "VEGAN", null, "Dates", "Coconut Water", true),
            new Template("Banana", "VEGAN", null, "Banana", null, true)
    );

    private List<MealIdea> buildMeals(Plan plan, String diet) {
        boolean quick = "PRE".equals(plan.when()) && plan.minutes() < 60;
        boolean tiny = "PRE".equals(plan.when()) && plan.minutes() < 30;
        List<Template> pool = new ArrayList<>(quick ? QUICK : FULL);
        if (!quick && "PRE".equals(plan.when()) && plan.minutes() < 150) {
            pool.addAll(QUICK.subList(0, 4));          // light meals can also be a shake + fruit
        }
        if (tiny) pool.removeIf(tp -> tp.protein() != null);

        List<MealIdea> out = new ArrayList<>();
        for (Template tp : pool) {
            if (!fits(tp.diet(), diet)) continue;
            MealIdea m = solve(tp, plan);
            if (m != null) out.add(m);
            if (out.size() >= 3) break;
        }
        if (diet == null && out.stream().noneMatch(m -> "VEG".equals(m.diet()) || "VEGAN".equals(m.diet()))) {
            // Unknown diet: make sure one vegetarian option is shown
            for (Template tp : pool) {
                if (!"VEG".equals(tp.diet()) && !"VEGAN".equals(tp.diet())) continue;
                MealIdea m = solve(tp, plan);
                if (m != null) { out.add(m); break; }
            }
        }
        return out;
    }

    /** Which meals a diet allows: vegans eat VEGAN; veg eats VEG+VEGAN; egg adds EGG; non-veg eats all. */
    private static boolean fits(String mealDiet, String diet) {
        if (diet == null || "NONVEG".equals(diet)) return true;
        return switch (diet) {
            case "VEGAN" -> "VEGAN".equals(mealDiet);
            case "VEG" -> "VEG".equals(mealDiet) || "VEGAN".equals(mealDiet);
            case "EGG" -> !"NONVEG".equals(mealDiet);
            default -> true;
        };
    }

    private MealIdea solve(Template tp, Plan plan) {
        FoodInfo p = tp.protein() == null ? null : foods.food(tp.protein()).orElse(null);
        FoodInfo c = foods.food(tp.carb()).orElse(null);
        FoodInfo e = tp.extra() == null ? null : foods.food(tp.extra()).orElse(null);
        if (c == null || (tp.protein() != null && p == null)) return null;

        double eServ = e == null ? 0 : 1;
        double eP = e == null ? 0 : e.protein() * eServ, eC = e == null ? 0 : e.carbs() * eServ;

        double cServ = Math.max(0.5, (plan.carbsG() - eC) / Math.max(1, c.carbs()));
        cServ = round(c, cServ);
        double pServ = 0;
        if (p != null && plan.proteinG() > 0) {
            pServ = Math.max(0.5, (plan.proteinG() - cServ * c.protein() - eP) / Math.max(1, p.protein()));
            pServ = round(p, pServ);
            if (tp.quick()) pServ = Math.min(pServ, 1);          // snacks stay small
            // Carbs inside the protein food (oats, sattu...) count too
            double cAgain = Math.max(0.5, (plan.carbsG() - eC - pServ * p.carbs()) / Math.max(1, c.carbs()));
            cServ = round(c, cAgain);
        }

        List<MealItem> items = new ArrayList<>();
        if (p != null && pServ > 0) items.add(item(p, pServ));
        items.add(item(c, cServ));
        if (e != null && eServ > 0) items.add(item(e, eServ));

        int kcal = items.stream().mapToInt(MealItem::kcal).sum();
        int prot = (int) Math.round(items.stream().mapToDouble(MealItem::protein).sum());
        int carb = (int) Math.round(items.stream().mapToDouble(MealItem::carbs).sum());
        int fat = (int) Math.round(items.stream().mapToDouble(MealItem::fat).sum());
        if (fat > plan.fatCapG() + 8) return null;               // too oily for this timing

        String why = "PRE".equals(plan.when())
                ? (plan.minutes() < 60 ? "Fast carbs for energy, almost no fat or fibre." : "Easy-to-digest carbs to fuel the session, protein to protect muscle.")
                : "Protein to repair muscle, carbs to refill glycogen.";
        return new MealIdea(tp.title(), tp.diet(), items, kcal, prot, carb, fat, why);
    }

    /** Whole pieces for countable foods (eggs, roti, bread, bananas), halves otherwise. */
    private static double round(FoodInfo f, double servings) {
        boolean countable = Set.of("piece", "slice", "egg").contains(f.unit());
        double r = countable ? Math.round(servings) : Math.round(servings * 2) / 2.0;
        double cap = countable ? 6 : 4;
        return Math.max(countable ? 1 : 0.5, Math.min(cap, r));
    }

    private static MealItem item(FoodInfo f, double serv) {
        return new MealItem(f.name(), serv, f.unit(), (int) Math.round(f.grams() * serv),
                (int) Math.round(f.kcal() * serv), r1(f.protein() * serv), r1(f.carbs() * serv), r1(f.fat() * serv),
                f.aliases().isEmpty() ? f.name().toLowerCase(Locale.ROOT) : f.aliases().get(0));
    }

    // ---- Common questions ------------------------------------------------

    private Reply topicAnswer(String t, User u, double kg, String goal, String diet) {
        int perMeal = clamp(kg * 0.4, 25, 50);
        int dailyProtein = targets.targetsFor(u).proteinG();
        if (t.matches(".*\\b(caffeine|coffee|pre ?-?workout supplement|preworkout|stimulant)\\b.*")) {
            int lo = (int) Math.round(kg * 3), hi = (int) Math.min(400, Math.round(kg * 6));
            return reply("Caffeine is one of the few supplements with strong evidence for performance. The research range is "
                            + "3-6 mg per kg, taken 30-60 min before training: for you that's about " + lo + "-" + hi
                            + " mg. Start at the low end (" + Math.min(lo, 200) + " mg ≈ one strong black coffee). More is not better.",
                    List.of("Avoid caffeine in the 6-8 hours before bed: poor sleep costs more than the caffeine gives.",
                            "Many pre-workout powders have 200-350 mg per scoop. Check the label and don't stack it with coffee.",
                            "Skip it if you have heart, blood-pressure or anxiety issues, and ask your doctor."),
                    List.of("Pre-workout meal in 1 hour", "Post-workout meal"), diet);
        }
        if (t.matches(".*\\bcreatine\\b.*")) {
            return reply("Creatine monohydrate is the best-researched supplement for strength and muscle: 3-5 g every day. "
                            + "Timing barely matters (before or after training both work). Take it daily, even on rest days.",
                    List.of("No need to 'load' or cycle it. A loading phase only saturates the muscles a little faster.",
                            "Expect 1-2 kg of water weight inside the muscle in the first weeks. That's normal, not fat.",
                            "Drink enough water. If you have kidney disease, check with your doctor first."),
                    List.of("Post-workout meal", "How much protein do I need?"), diet);
        }
        if (t.matches(".*\\b(how much protein|protein (per day|a day|daily|target)|protein intake)\\b.*")
                || t.matches(".*\\bprotein\\b.*\\b(need|enough)\\b.*")) {
            return reply("For building or keeping muscle, research supports about 1.6-2.2 g protein per kg body weight per day. "
                            + "Your target in FitJanta is " + dailyProtein + " g a day. Split it into 3-5 meals of about "
                            + perMeal + " g each (≈0.4 g/kg per meal).",
                    List.of("On a cut, aim for the higher end: it protects muscle and keeps you full.",
                            "Good Indian sources: chicken, eggs, fish, paneer, curd, soya chunks, dal + rice, whey."),
                    List.of("High protein snack ideas", "Post-workout meal", "Make it vegetarian"), diet);
        }
        if (t.matches(".*\\b(whey|protein shake|protein powder)\\b.*") && !t.matches(".*\\b(pre|post|before|after)\\b.*")) {
            return reply("Whey isn't necessary, it's just convenient food: one scoop gives about 24 g protein for 120 kcal. "
                            + "If you reach your " + dailyProtein + " g a day from food, you don't need it.",
                    List.of("Pick a brand with third-party lab testing (label claims are often wrong in India).",
                            "Lactose-sensitive? Try whey isolate, or plant protein."),
                    List.of("Post-workout meal", "High protein snack ideas"), diet);
        }
        if (t.matches(".*\\b(snack|snacks)\\b.*")) {
            List<MealIdea> ideas = new ArrayList<>();
            for (String[] s : new String[][]{{"Roasted Chana", "1", "VEGAN"}, {"Greek Yogurt", "2", "VEG"},
                    {"Boiled Egg", "3", "EGG"}, {"Sprouts", "1", "VEGAN"}, {"Grilled Chicken", "1", "NONVEG"},
                    {"Whey Protein", "1", "VEG"}, {"Makhana", "1", "VEGAN"}}) {
                if (!fits(s[2], diet)) continue;
                foods.food(s[0]).ifPresent(f -> {
                    MealItem it = item(f, Double.parseDouble(s[1]));
                    ideas.add(new MealIdea(f.name(), s[2], List.of(it), it.kcal(), (int) Math.round(it.protein()),
                            (int) Math.round(it.carbs()), (int) Math.round(it.fat()), "High protein for few calories."));
                });
                if (ideas.size() >= 4) break;
            }
            return new Reply("High-protein snacks that fit any goal:", ideas,
                    List.of("Pair a snack with fruit if you need carbs before training."),
                    List.of("Pre-workout meal in 1 hour", "Post-workout meal"), null, null, diet, "offline");
        }
        if (t.matches(".*\\b(fasted|empty stomach)\\b.*")) {
            return reply("Training fasted is fine for light cardio and some people prefer it. For heavy lifting or long sessions "
                            + "most people perform better with some carbs first. If you train fasted, eat your post-workout meal soon after.",
                    List.of("Feeling dizzy or weak fasted? Have a banana or a glass of milk 30 min before."),
                    List.of("Only 20 min left", "Post-workout meal"), diet);
        }
        if (t.matches(".*\\b(before bed|night|bedtime|sleep)\\b.*")) {
            return reply("A protein-rich meal 1-2 hours before bed (about " + perMeal + " g) can support overnight muscle repair. "
                            + "Slow proteins work well: paneer, curd, milk, casein, eggs.",
                    List.of("Keep it light and not too spicy so it doesn't disturb sleep."),
                    List.of("High protein snack ideas", "How much protein do I need?"), diet);
        }
        if (t.matches(".*\\b(cramp|cramps|bloat|bloating|stomach|acidity|nausea)\\b.*")) {
            return reply("Stomach trouble during training usually comes from eating too much, too close to the session, "
                            + "or from fat, fibre and spicy food. Move big meals to 2-3 hours before, and eat only simple carbs in the last hour.",
                    List.of("Sip water through the session instead of gulping a lot at once.",
                            "Cramps that keep coming back with sweating: add salt or an electrolyte drink."),
                    List.of("Pre-workout in 45 min", "Pre-workout in 2 hours"), diet);
        }
        if (t.matches(".*\\b(peak week|carb load|carb loading|water load|show day|stage)\\b.*")) {
            return reply("Peak week should be planned with your coach, because it depends on how you respond. "
                            + "The evidence-based approach is simple: keep training lighter, raise carbs over the last 1-3 days "
                            + "(often 6-10 g/kg), and keep water and salt steady. Extreme water or sodium cutting is risky and "
                            + "often makes you look flatter, not drier.",
                    List.of("Never use diuretics without medical supervision: they can be dangerous.",
                            "Practise a 'mock peak' a few weeks out so the real one isn't a guess.",
                            "Join the Prep Room to talk with others in prep."),
                    List.of("Post-workout meal", "How much protein do I need?"), diet);
        }
        return null;
    }

    private Reply reply(String text, List<String> tips, List<String> next, String diet) {
        return new Reply(text, List.of(), tips, next, null, null, diet, "offline");
    }

    // ---- Optional AI wording ---------------------------------------------------

    /** Rewrites the offline answer more conversationally with an AI model, keeping every number. */
    private Reply polish(User u, String question, Reply offline) {
        if (!aiEnabled() || question == null || question.isBlank()) return offline;
        try {
            FitnessTargetsService.Targets tg = targets.targetsFor(u);
            String system = "You are FitJanta's sports-nutrition coach for gym members in India. "
                    + "Answer in 2-5 short sentences, friendly and direct, no markdown headings. "
                    + "Use ONLY the numbers in the plan below; never invent doses, calories or medical claims. "
                    + "If the question is medical, say to see a doctor. Member: goal " + u.getGoal()
                    + ", weight " + (u.getWeightKg() == null ? "unknown" : u.getWeightKg() + " kg")
                    + ", daily targets " + tg.calories() + " kcal / " + tg.proteinG() + " g protein.";
            String plan = SimpleJson.write(Map.of("answer", offline.text(), "meals", offline.meals(), "tips", offline.tips()));
            String body = "{\"model\":" + SimpleJson.quote(aiModel) + ",\"max_tokens\":400,"
                    + "\"system\":" + SimpleJson.quote(system) + ","
                    + "\"messages\":[{\"role\":\"user\",\"content\":" + SimpleJson.quote(
                    "Question: " + question + "\n\nPlan (keep these numbers):\n" + plan) + "}]}";
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.anthropic.com/v1/messages"))
                    .timeout(Duration.ofSeconds(20))
                    .header("x-api-key", aiKey)
                    .header("anthropic-version", "2023-06-01")
                    .header("content-type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 != 2) {
                log.warn("Meal coach AI returned {}", res.statusCode());
                return offline;
            }
            String text = SimpleJson.findString(res.body(), "text");
            if (text == null || text.isBlank()) return offline;
            return new Reply(text.trim(), offline.meals(), offline.tips(), offline.suggestions(),
                    offline.when(), offline.minutes(), offline.diet(), "ai");
        } catch (Exception e) {
            log.warn("Meal coach AI failed, using offline answer: {}", e.getMessage());
            return offline;
        }
    }

    // ---------------------------------------------------------------------

    private static int clamp(double v, int lo, int hi) {
        return (int) Math.max(lo, Math.min(hi, Math.round(v)));
    }

    private static double r1(double v) {
        return Math.round(v * 10) / 10.0;
    }

    private static String hoursText(int minutes) {
        double h = minutes / 60.0;
        return h == Math.floor(h) ? (int) h + " hours" : String.format(Locale.ROOT, "%.1f hours", h);
    }
}
