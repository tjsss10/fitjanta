package com.fitjanta.controller;

import com.fitjanta.model.PrepCheckin;
import com.fitjanta.model.PrepPlan;
import com.fitjanta.model.User;
import com.fitjanta.repository.PrepCheckinRepository;
import com.fitjanta.repository.PrepPlanRepository;
import com.fitjanta.repository.UserRepository;
import com.fitjanta.service.ImageStorageService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Prep mode for contest athletes: a show date, daily check-ins (weight, waist,
 * sleep, hunger, energy, steps, optional physique photo) and a read-out of where
 * the athlete is: weeks out, phase, and whether the rate of loss is on track.
 *
 * Rate guidance follows Helms, Aragon & Fitschen (2014): about 0.5-1% of body
 * weight per week, slower the closer to the show.
 */
@RestController
@RequestMapping("/api/prep")
public class PrepController {

    private final PrepPlanRepository plans;
    private final PrepCheckinRepository checkins;
    private final UserRepository users;
    private final ImageStorageService images;

    public PrepController(PrepPlanRepository plans, PrepCheckinRepository checkins,
                          UserRepository users, ImageStorageService images) {
        this.plans = plans;
        this.checkins = checkins;
        this.users = users;
        this.images = images;
    }

    public record PlanRequest(Long userId, String showName, String division, String showDate,
                              String startDate, Double startWeight, Double goalWeight) {
    }

    public record Stats(Long daysOut, Long weeksOut, String phase, String phaseLabel, Integer weekOfPrep,
                        Double latestWeight, Double avgThisWeek, Double avgLastWeek, Double weeklyChangeKg,
                        Double weeklyChangePct, String rateStatus, String advice,
                        Double lostSoFar, Double toGoal, Integer checkinsThisWeek, Integer streakDays) {
    }

    // ------------------------------------------------------------------

    @GetMapping("/{userId}")
    public ResponseEntity<?> get(@PathVariable Long userId) {
        if (user(userId).isEmpty()) return error("Please log in again.");
        PrepPlan plan = plans.findByUserId(userId).orElse(null);
        List<PrepCheckin> list = checkins.findByUserIdOrderByDayAsc(userId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("plan", plan);
        out.put("checkins", list);
        out.put("stats", stats(plan, list, LocalDate.now()));
        return ResponseEntity.ok(out);
    }

    @PutMapping("/{userId}/plan")
    public ResponseEntity<?> savePlan(@PathVariable Long userId, @RequestBody PlanRequest req) {
        if (req == null || !Objects.equals(req.userId(), userId) || user(userId).isEmpty()) return error("Please log in again.");
        LocalDate show = date(req.showDate());
        if (show == null) return error("Pick your show date.");
        LocalDate today = LocalDate.now();
        if (show.isBefore(today.minusDays(120)) || show.isAfter(today.plusDays(730))) {
            return error("Pick a show date within the next two years.");
        }
        LocalDate start = date(req.startDate());
        if (start == null) start = today;
        if (start.isAfter(show)) return error("Prep has to start before the show.");
        if (!weightOk(req.startWeight()) || (req.goalWeight() != null && !weightOk(req.goalWeight()))) {
            return error("Enter weights between 30 and 250 kg.");
        }
        PrepPlan p = plans.findByUserId(userId).orElseGet(PrepPlan::new);
        p.setUserId(userId);
        p.setShowName(clip(req.showName(), 120, "My show"));
        p.setDivision(clip(req.division(), 60, null));
        p.setShowDate(show);
        p.setStartDate(start);
        p.setStartWeight(r1(req.startWeight()));
        p.setGoalWeight(req.goalWeight() == null ? null : r1(req.goalWeight()));
        plans.save(p);
        return get(userId);
    }

    @DeleteMapping("/{userId}/plan")
    public ResponseEntity<?> endPlan(@PathVariable Long userId) {
        plans.findByUserId(userId).ifPresent(plans::delete);
        return ResponseEntity.ok(Map.of("ok", true));
    }

    /** Save today's (or another day's) check-in. Same day again = update. */
    @PostMapping(value = "/{userId}/checkins", consumes = "multipart/form-data")
    public ResponseEntity<?> checkin(@PathVariable Long userId,
                                     @RequestParam(required = false) String day,
                                     @RequestParam(required = false) Double weight,
                                     @RequestParam(required = false) Double waist,
                                     @RequestParam(required = false) Double sleepHours,
                                     @RequestParam(required = false) Integer hunger,
                                     @RequestParam(required = false) Integer energy,
                                     @RequestParam(required = false) Integer steps,
                                     @RequestParam(required = false) String notes,
                                     @RequestParam(required = false) MultipartFile photo) {
        if (user(userId).isEmpty()) return error("Please log in again.");
        LocalDate d = day == null || day.isBlank() ? LocalDate.now() : date(day);
        if (d == null || d.isAfter(LocalDate.now().plusDays(1)) || d.isBefore(LocalDate.now().minusDays(60))) {
            return error("Check-ins can be for today or the last 60 days.");
        }
        if (weight == null && waist == null && photo == null && (notes == null || notes.isBlank())) {
            return error("Add at least your weight, waist or a photo.");
        }
        if (weight != null && !weightOk(weight)) return error("Enter a weight between 30 and 250 kg.");
        if (waist != null && (waist < 40 || waist > 200)) return error("Enter your waist in cm (40-200).");
        if (sleepHours != null && (sleepHours < 0 || sleepHours > 16)) return error("Sleep should be 0-16 hours.");
        if (steps != null && (steps < 0 || steps > 100000)) return error("Steps look off. Check the number.");

        PrepCheckin c = checkins.findByUserIdAndDay(userId, d).orElseGet(PrepCheckin::new);
        c.setUserId(userId);
        c.setDay(d);
        if (weight != null) c.setWeight(r1(weight));
        if (waist != null) c.setWaist(r1(waist));
        if (sleepHours != null) c.setSleepHours(r1(sleepHours));
        if (hunger != null) c.setHunger(Math.max(1, Math.min(5, hunger)));
        if (energy != null) c.setEnergy(Math.max(1, Math.min(5, energy)));
        if (steps != null) c.setSteps(steps);
        if (notes != null) c.setNotes(clip(notes, 300, null));
        if (photo != null && !photo.isEmpty()) {
            try {
                String old = c.getPhotoPath();
                c.setPhotoPath(images.save(photo, "prep"));
                if (old != null) images.delete(old);
            } catch (IllegalArgumentException e) {
                return error(e.getMessage());
            } catch (Exception e) {
                return error("Couldn't save the photo. Try again.");
            }
        }
        checkins.save(c);
        return get(userId);
    }

    @DeleteMapping("/{userId}/checkins/{id}")
    public ResponseEntity<?> deleteCheckin(@PathVariable Long userId, @PathVariable Long id) {
        Optional<PrepCheckin> c = checkins.findById(id).filter(x -> x.getUserId().equals(userId));
        if (c.isEmpty()) return ResponseEntity.status(404).body(Map.of("message", "Check-in not found."));
        if (c.get().getPhotoPath() != null) images.delete(c.get().getPhotoPath());
        checkins.delete(c.get());
        return get(userId);
    }

    // ------------------------------------------------------------------
    // Read-out
    // ------------------------------------------------------------------

    static Stats stats(PrepPlan plan, List<PrepCheckin> list, LocalDate today) {
        Long daysOut = null, weeksOut = null;
        Integer weekOfPrep = null;
        String phase = "NONE", phaseLabel = "No show set";
        if (plan != null && plan.getShowDate() != null) {
            daysOut = ChronoUnit.DAYS.between(today, plan.getShowDate());
            weeksOut = (long) Math.ceil(daysOut / 7.0);
            if (plan.getStartDate() != null) {
                weekOfPrep = (int) (ChronoUnit.DAYS.between(plan.getStartDate(), today) / 7) + 1;
            }
            if (daysOut < -90) { phase = "DONE"; phaseLabel = "Prep finished"; }
            else if (daysOut < 0) { phase = "POST_SHOW"; phaseLabel = "Post-show recovery"; }
            else if (daysOut == 0) { phase = "SHOW_DAY"; phaseLabel = "Show day"; }
            else if (daysOut <= 7) { phase = "PEAK_WEEK"; phaseLabel = "Peak week"; }
            else if (daysOut <= 56) { phase = "FINAL"; phaseLabel = "Final 8 weeks"; }
            else { phase = "PREP"; phaseLabel = "Prep"; }
        }

        List<PrepCheckin> weighed = list.stream().filter(c -> c.getWeight() != null).toList();
        Double latest = weighed.isEmpty() ? null : weighed.get(weighed.size() - 1).getWeight();
        Double thisWeek = avg(weighed, today.minusDays(6), today);
        Double lastWeek = avg(weighed, today.minusDays(13), today.minusDays(7));
        Double changeKg = null, changePct = null;
        String rate = "NO_DATA";
        String advice = "Weigh in each morning after the bathroom, before food. Two weeks of check-ins give you a reliable trend.";
        if (thisWeek != null && lastWeek != null) {
            changeKg = r2(thisWeek - lastWeek);
            changePct = r2((thisWeek - lastWeek) / lastWeek * 100);
            boolean late = "FINAL".equals(phase) || "PEAK_WEEK".equals(phase);
            double fastest = late ? -0.9 : -1.2;
            if ("POST_SHOW".equals(phase)) {
                rate = "RECOVERY";
                advice = changePct > 1.5
                        ? "Weight is climbing quickly. That's normal for a week or two; keep meals regular and bring calories up step by step rather than bingeing."
                        : "Recovery is steady. Keep raising calories 100-200 kcal a week and keep training.";
            } else if (changePct > -0.25) {
                rate = "SLOW";
                advice = "Loss has stalled. Hold for one more week if hunger and energy are fine; if it's still flat, drop 100-200 kcal or add 2,000 daily steps.";
            } else if (changePct < fastest) {
                rate = "FAST";
                advice = "You're losing faster than " + Math.abs(fastest) + "% a week, which risks muscle. Add 100-200 kcal back, mostly carbs around training.";
            } else {
                rate = "ON_TRACK";
                advice = "Right on pace. Keep food, steps and training steady; don't change what's working.";
            }
        }
        Double lost = plan != null && plan.getStartWeight() != null && thisWeek != null ? r1(plan.getStartWeight() - thisWeek) : null;
        Double toGoal = plan != null && plan.getGoalWeight() != null && thisWeek != null ? r1(thisWeek - plan.getGoalWeight()) : null;
        int thisWeekCount = (int) list.stream().filter(c -> !c.getDay().isBefore(today.minusDays(6)) && !c.getDay().isAfter(today)).count();

        int streak = 0;
        Set<LocalDate> days = new HashSet<>();
        list.forEach(c -> days.add(c.getDay()));
        LocalDate d = days.contains(today) ? today : today.minusDays(1);
        while (days.contains(d)) { streak++; d = d.minusDays(1); }

        return new Stats(daysOut, weeksOut, phase, phaseLabel, weekOfPrep, latest, r2n(thisWeek), r2n(lastWeek),
                changeKg, changePct, rate, advice, lost, toGoal, thisWeekCount, streak);
    }

    private static Double avg(List<PrepCheckin> list, LocalDate from, LocalDate to) {
        OptionalDouble a = list.stream().filter(c -> !c.getDay().isBefore(from) && !c.getDay().isAfter(to))
                .mapToDouble(PrepCheckin::getWeight).average();
        return a.isPresent() ? a.getAsDouble() : null;
    }

    // ------------------------------------------------------------------

    private Optional<User> user(Long id) {
        return id == null ? Optional.empty() : users.findById(id).filter(u -> !u.isDeactivated());
    }

    private static LocalDate date(String s) {
        try { return s == null || s.isBlank() ? null : LocalDate.parse(s.trim()); } catch (Exception e) { return null; }
    }

    private static boolean weightOk(Double w) { return w != null && w >= 30 && w <= 250; }

    private static String clip(String s, int max, String fallback) {
        if (s == null || s.isBlank()) return fallback;
        s = s.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static Double r1(Double v) { return v == null ? null : Math.round(v * 10) / 10.0; }
    private static double r2(double v) { return Math.round(v * 100) / 100.0; }
    private static Double r2n(Double v) { return v == null ? null : r2(v); }

    private static ResponseEntity<?> error(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
