package com.fitjanta.controller;

import com.fitjanta.model.Activity;
import com.fitjanta.model.ActivityReport;
import com.fitjanta.model.User;
import com.fitjanta.model.WorkoutSession;
import com.fitjanta.repository.ActivityReportRepository;
import com.fitjanta.repository.ActivityRepository;
import com.fitjanta.repository.UserRepository;
import com.fitjanta.repository.WorkoutSessionRepository;
import com.fitjanta.service.FitnessTargetsService;
import com.fitjanta.service.ImageStorageService;
import com.fitjanta.service.WorkoutVerifier;
import com.fitjanta.service.WorkoutVerifier.Point;
import com.fitjanta.service.XpService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

/**
 * Workouts with proof.
 *
 * XP is only given to workouts that are proven:
 *   1. POST /start      the server starts the clock (duration can't be typed in)
 *   2. POST /finish     with a GPS route (walk/run/ride) or a gym photo (indoor)
 * Workouts logged by hand (POST /api/activities) are kept for calories but earn no XP.
 * Members can report a fake workout; 3 reports remove its XP.
 */
@RestController
@RequestMapping("/api/activities")
public class ActivityController {

    static final int MIN_MINUTES_FOR_XP = 5;
    static final int MAX_SESSION_MINUTES = 300;
    static final int REPORTS_TO_REJECT = 3;

    private final ActivityRepository activityRepository;
    private final UserRepository userRepository;
    private final FitnessTargetsService targets;
    private final WorkoutSessionRepository sessions;
    private final ActivityReportRepository reports;
    private final WorkoutVerifier verifier;
    private final XpService xpService;
    private final ImageStorageService images;

    public ActivityController(ActivityRepository activityRepository, UserRepository userRepository,
                              FitnessTargetsService targets, WorkoutSessionRepository sessions,
                              ActivityReportRepository reports, WorkoutVerifier verifier,
                              XpService xpService, ImageStorageService images) {
        this.activityRepository = activityRepository;
        this.userRepository = userRepository;
        this.targets = targets;
        this.sessions = sessions;
        this.reports = reports;
        this.verifier = verifier;
        this.xpService = xpService;
        this.images = images;
    }

    // Live preview for the app (same formulas as saving)
    @GetMapping("/estimate")
    public Map<String, Object> estimate(@RequestParam Long userId, @RequestParam String type,
                                        @RequestParam(defaultValue = "0") double distance,
                                        @RequestParam(defaultValue = "0") int duration) {
        Double kg = userRepository.findById(userId).map(User::getWeightKg).orElse(null);
        return Map.of("calories", targets.caloriesBurned(type, distance, duration, kg),
                "xp", duration >= MIN_MINUTES_FOR_XP ? WorkoutVerifier.xpFor(type, distance, duration) : 0,
                "weightKg", kg == null ? 70 : kg, "weightKnown", kg != null,
                "usesGps", WorkoutVerifier.usesGps(type));
    }

    // ------------------------------------------------------------------
    // Live sessions
    // ------------------------------------------------------------------

    public record StartRequest(Long userId, String type) {
    }

    @PostMapping("/start")
    public ResponseEntity<?> start(@RequestBody StartRequest req) {
        if (req == null || req.userId() == null || !userRepository.existsById(req.userId())) {
            return error("Please log in again.");
        }
        String type = cleanType(req.type());
        // Only one live workout at a time: an old unfinished one is closed
        sessions.findFirstByUserIdAndFinishedFalseOrderByIdDesc(req.userId()).ifPresent(s -> {
            s.setFinished(true);
            sessions.save(s);
        });
        WorkoutSession s = new WorkoutSession();
        s.setUserId(req.userId());
        s.setType(type);
        s.setStartedAt(LocalDateTime.now());
        s = sessions.save(s);
        return ResponseEntity.ok(sessionView(s));
    }

    @GetMapping("/session/{userId}")
    public ResponseEntity<?> current(@PathVariable Long userId) {
        return sessions.findFirstByUserIdAndFinishedFalseOrderByIdDesc(userId)
                .filter(s -> minutesSince(s.getStartedAt()) <= MAX_SESSION_MINUTES)
                .<ResponseEntity<?>>map(s -> ResponseEntity.ok(sessionView(s)))
                .orElse(ResponseEntity.ok(Map.of("active", false)));
    }

    @PostMapping("/session/{sessionId}/cancel")
    public ResponseEntity<?> cancel(@PathVariable Long sessionId, @RequestParam Long userId) {
        sessions.findById(sessionId).filter(s -> Objects.equals(s.getUserId(), userId)).ifPresent(s -> {
            s.setFinished(true);
            sessions.save(s);
        });
        return ResponseEntity.ok(Map.of("cancelled", sessionId));
    }

    /**
     * Finish a live workout.
     * points: "lat,lng,timeMs,accuracy;lat,lng,timeMs,accuracy;..." from the phone's GPS
     * photo:  a photo taken during the workout (required for indoor workouts)
     * distance: only used for indoor treadmill / bike sessions, capped to a believable pace
     */
    @PostMapping(value = "/finish", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> finish(@RequestParam Long userId, @RequestParam Long sessionId,
                                    @RequestParam(required = false) String points,
                                    @RequestParam(required = false) Double distance,
                                    @RequestParam(required = false) MultipartFile photo) throws IOException {
        Optional<User> found = userRepository.findById(userId);
        if (found.isEmpty()) return error("Please log in again.");
        Optional<WorkoutSession> os = sessions.findById(sessionId);
        if (os.isEmpty() || !Objects.equals(os.get().getUserId(), userId) || os.get().isFinished()) {
            return error("This workout session has ended. Start a new one.");
        }
        WorkoutSession session = os.get();
        User user = found.get();
        LocalDateTime now = LocalDateTime.now();
        int minutes = (int) Math.min(MAX_SESSION_MINUTES, minutesSince(session.getStartedAt()));
        String type = session.getType();

        Activity a = new Activity();
        a.setUserId(userId);
        a.setType(type);
        a.setDate(LocalDate.now().toString());
        a.setStartedAt(session.getStartedAt());
        a.setEndedAt(now);
        a.setDuration(Math.max(1, minutes));

        boolean verified = false;
        String note;
        double km = 0;

        // 1) GPS route
        List<Point> route = parsePoints(points);
        WorkoutVerifier.GpsResult gps = null;
        if (WorkoutVerifier.usesGps(type) && !route.isEmpty()) {
            long startMs = session.getStartedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            gps = verifier.checkRoute(type, route, startMs, System.currentTimeMillis());
        }

        // 2) Photo
        String photoPath = null;
        if (photo != null && !photo.isEmpty()) {
            byte[] bytes = photo.getBytes();
            String hash = sha256(bytes);
            if (activityRepository.existsByPhotoHash(hash)) {
                return error("This photo was already used for another workout. Take a new one.");
            }
            try {
                photoPath = images.save(photo, "proofs");
            } catch (IllegalArgumentException e) {
                return error(e.getMessage());
            }
            a.setPhotoHash(hash);
            a.setProofPhotoPath(photoPath);
        }

        if (gps != null && gps.ok()) {
            verified = true;
            km = gps.distanceKm();
            a.setType(gps.type());
            a.setProof("GPS");
            a.setAvgSpeedKmh(gps.avgSpeedKmh());
            a.setMaxSpeedKmh(gps.maxSpeedKmh());
            a.setRouteJson(routeJson(gps.route()));
            note = gps.note();
        } else if (photoPath != null) {
            verified = true;
            a.setProof("PHOTO");
            if (WorkoutVerifier.usesGps(type)) {      // treadmill / indoor bike
                double claimed = distance == null ? 0 : Math.max(0, distance);
                km = Math.min(claimed, WorkoutVerifier.maxIndoorKm(type, minutes));
                note = claimed > km ? "Photo verified. Distance capped to a believable pace." : "Photo verified (indoor).";
            } else {
                note = "Photo verified. Session timed by FitJanta.";
            }
            if (gps != null && !gps.ok()) note += " GPS: " + gps.note();
        } else {
            a.setProof("NONE");
            note = gps != null ? gps.note() : WorkoutVerifier.usesGps(type)
                    ? "No GPS route was recorded. Add a photo to verify an indoor session."
                    : "Add a photo from your workout to verify it.";
            km = distance == null ? 0 : Math.max(0, distance);
        }

        if (verified && minutes < MIN_MINUTES_FOR_XP) {
            verified = false;
            note = "Workouts shorter than " + MIN_MINUTES_FOR_XP + " minutes don't earn XP.";
        }

        a.setDistance(Math.round(km * 100) / 100.0);
        a.setCalories(targets.caloriesBurned(a.getType(), a.getDistance(), a.getDuration(), user.getWeightKg()));

        int xp = 0;
        if (verified) {
            int left = Math.max(0, XpService.DAILY_WORKOUT_XP_CAP - xpService.workoutXpOn(userId, a.getDate()));
            xp = Math.min(WorkoutVerifier.xpFor(a.getType(), a.getDistance(), a.getDuration()), left);
            if (left == 0) note += " Daily XP limit reached, so this one earns no extra XP.";
        }
        a.setStatus(verified ? Activity.VERIFIED : Activity.UNVERIFIED);
        a.setXp(xp);
        a.setVerifyNote(note.length() > 300 ? note.substring(0, 300) : note);
        Activity saved = activityRepository.save(a);

        session.setFinished(true);
        sessions.save(session);

        return ResponseEntity.ok(afterSave(user, saved, verified));
    }

    // Log by hand: kept for calories and history, but earns no XP (no proof)
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> saveManual(@RequestBody Activity activity) {
        if (activity.getUserId() == null) return error("Please log in again.");
        Optional<User> found = userRepository.findById(activity.getUserId());
        if (found.isEmpty()) return error("Please log in again.");
        if (activity.getDuration() <= 0 && activity.getDistance() <= 0) {
            return error("Enter a duration or distance.");
        }
        if (activity.getDuration() > MAX_SESSION_MINUTES || activity.getDistance() > 200) {
            return error("That's longer than one session. Split it into separate workouts.");
        }
        Activity a = new Activity();
        a.setUserId(activity.getUserId());
        a.setType(cleanType(activity.getType()));
        a.setDuration(Math.max(0, activity.getDuration()));
        a.setDistance(Math.max(0, Math.round(activity.getDistance() * 100) / 100.0));
        a.setDate(LocalDate.now().toString());
        a.setCalories(targets.caloriesBurned(a.getType(), a.getDistance(), a.getDuration(), found.get().getWeightKg()));
        a.setStatus(Activity.UNVERIFIED);
        a.setProof("NONE");
        a.setXp(0);
        a.setVerifyNote("Logged by hand. Start a live workout with GPS or a photo to earn XP.");
        Activity saved = activityRepository.save(a);
        return ResponseEntity.ok(afterSave(found.get(), saved, false));
    }

    // Activities for a user, newest first
    @GetMapping("/user/{userId}")
    public List<Activity> getUserActivities(@PathVariable Long userId) {
        return activityRepository.findByUserIdOrderByIdDesc(userId);
    }

    public record ReportRequest(Long userId) {
    }

    // Report a fake workout. 3 reports from different members remove its XP.
    @PostMapping("/{id}/report")
    public ResponseEntity<?> report(@PathVariable Long id, @RequestBody ReportRequest req) {
        if (req == null || req.userId() == null || !userRepository.existsById(req.userId())) {
            return error("Please log in again.");
        }
        Optional<Activity> oa = activityRepository.findById(id);
        if (oa.isEmpty()) return ResponseEntity.status(404).body(Map.of("message", "Workout not found."));
        Activity a = oa.get();
        if (Objects.equals(a.getUserId(), req.userId())) return error("You can't report your own workout.");
        if (!a.isVerified()) return error("This workout doesn't earn XP, so there's nothing to report.");
        if (reports.existsByActivityIdAndUserId(id, req.userId())) return error("You already reported this workout.");

        ActivityReport r = new ActivityReport();
        r.setActivityId(id);
        r.setUserId(req.userId());
        reports.save(r);
        int count = (int) reports.countByActivityId(id);
        a.setReportCount(count);
        boolean rejected = count >= REPORTS_TO_REJECT;
        if (rejected) {
            a.setStatus(Activity.REJECTED);
            a.setVerifyNote("Removed after " + count + " members reported it as fake.");
        }
        activityRepository.save(a);
        if (rejected) userRepository.findById(a.getUserId()).ifPresent(xpService::recalculate);
        return ResponseEntity.ok(Map.of("reported", true, "reportCount", count, "rejected", rejected));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id, @RequestParam Long userId) {
        Optional<Activity> a = activityRepository.findById(id);
        if (a.isEmpty() || !Objects.equals(a.get().getUserId(), userId)) {
            return ResponseEntity.status(404).body(Map.of("message", "Activity not found."));
        }
        activityRepository.deleteById(id);
        userRepository.findById(userId).ifPresent(xpService::recalculate);
        return ResponseEntity.ok(Map.of("deleted", id));
    }

    // ------------------------------------------------------------------

    private Map<String, Object> afterSave(User user, Activity saved, boolean verified) {
        int oldLevel = Math.max(1, user.getLevel());
        if (verified) {
            // Streak only grows with proven workouts
            String today = LocalDate.now().toString();
            String last = user.getLastActivityDate();
            String yesterday = LocalDate.now().minusDays(1).toString();
            if (last == null || (!last.equals(today) && !last.equals(yesterday))) {
                user.setStreak(1);
            } else if (last.equals(yesterday)) {
                user.setStreak(user.getStreak() + 1);
            } else if (user.getStreak() == 0) {
                user.setStreak(1);
            }
            user.setLastActivityDate(today);
        }
        user = xpService.recalculate(user);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("activity", saved);
        result.put("verified", verified);
        result.put("xpEarned", saved.getXp());
        result.put("note", saved.getVerifyNote());
        result.put("levelUp", user.getLevel() > oldLevel);
        result.put("user", user);
        return result;
    }

    private static Map<String, Object> sessionView(WorkoutSession s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("active", true);
        m.put("sessionId", s.getId());
        m.put("type", s.getType());
        m.put("startedAt", s.getStartedAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli());
        m.put("serverNow", System.currentTimeMillis());
        return m;
    }

    private static long minutesSince(LocalDateTime t) {
        return Duration.between(t, LocalDateTime.now()).toMinutes();
    }

    static List<Point> parsePoints(String raw) {
        List<Point> out = new ArrayList<>();
        if (raw == null || raw.isBlank()) return out;
        String[] parts = raw.split(";");
        for (int i = 0; i < parts.length && out.size() < 20_000; i++) {
            String[] f = parts[i].split(",");
            if (f.length < 4) continue;
            try {
                out.add(new Point(Double.parseDouble(f[0]), Double.parseDouble(f[1]),
                        Long.parseLong(f[2].trim()), Double.parseDouble(f[3])));
            } catch (NumberFormatException ignored) {
                // skip a broken fix
            }
        }
        return out;
    }

    private static String routeJson(List<double[]> route) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < route.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append('[').append(route.get(i)[0]).append(',').append(route.get(i)[1]).append(']');
        }
        return sb.append(']').toString();
    }

    private static String cleanType(String type) {
        String t = type == null ? "" : type.trim();
        return switch (t.toLowerCase(Locale.ROOT)) {
            case "walking", "running", "cycling", "swimming", "yoga" ->
                    Character.toUpperCase(t.charAt(0)) + t.substring(1).toLowerCase(Locale.ROOT);
            default -> "Workout";
        };
    }

    private static String sha256(byte[] bytes) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return UUID.randomUUID().toString();
        }
    }

    private static ResponseEntity<Map<String, String>> error(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
