package com.fitjanta.controller;

import com.fitjanta.model.Gym;
import com.fitjanta.model.GymCheckin;
import com.fitjanta.model.User;
import com.fitjanta.repository.GymCheckinRepository;
import com.fitjanta.repository.GymRepository;
import com.fitjanta.repository.UserRepository;
import com.fitjanta.service.GeoService;
import com.fitjanta.service.XpService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Gyms and verified gym visits.
 *
 * Every gym has a QR poster that opens gym.html?code=XXXX. Checking in needs the
 * phone's GPS to be inside the gym (its radius plus a small allowance for GPS
 * accuracy), and only one visit per member per day counts. Visits at approved
 * gyms earn {@link #VISIT_XP} XP and count towards gym leaderboards.
 */
@RestController
@RequestMapping("/api/gyms")
public class GymController {

    public static final int VISIT_XP = XpService.GYM_VISIT_XP;
    private static final int MAX_ACCURACY_M = 100;
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final GymRepository gyms;
    private final GymCheckinRepository visits;
    private final UserRepository users;
    private final GeoService geo;
    private final XpService xp;
    private final Set<String> adminEmails;

    public GymController(GymRepository gyms, GymCheckinRepository visits, UserRepository users, GeoService geo,
                         XpService xp, @Value("${app.admin-emails:tgavhane340@gmail.com}") String admins) {
        this.gyms = gyms;
        this.visits = visits;
        this.users = users;
        this.geo = geo;
        this.xp = xp;
        this.adminEmails = Arrays.stream(admins.split(",")).map(String::trim).map(String::toLowerCase)
                .filter(s -> !s.isEmpty()).collect(Collectors.toSet());
    }

    public record GymView(Long id, String code, String name, String area, String city, double latitude, double longitude,
                          int radiusM, boolean approved, long monthVisits, long members, Double distanceKm, boolean mine) {
    }

    public record MemberRank(Long userId, String name, String avatarUrl, int level, long visits) {
    }

    public record CreateRequest(Long userId, String name, String area, String city, Double latitude, Double longitude) {
    }

    public record CheckinRequest(Long userId, Double latitude, Double longitude, Double accuracy) {
    }

    public record UserRequest(Long userId) {
    }

    // ------------------------------------------------------------------

    /** Nearby gyms (approved, plus the ones you added), your home gym and this month's numbers. */
    @GetMapping
    public ResponseEntity<?> list(@RequestParam Long userId, @RequestParam(required = false) Double lat,
                                  @RequestParam(required = false) Double lng) {
        Optional<User> me = activeUser(userId);
        if (me.isEmpty()) return error("Please log in again.");
        String monthStart = LocalDate.now().withDayOfMonth(1).toString();
        List<GymCheckin> month = visits.findByDayGreaterThanEqual(monthStart);
        Map<Long, List<GymCheckin>> byGym = month.stream().collect(Collectors.groupingBy(GymCheckin::getGymId));

        boolean admin = isAdmin(me.get());
        List<GymView> list = gyms.findAll().stream()
                .filter(g -> g.isApproved() || admin || Objects.equals(g.getCreatedBy(), userId))
                .map(g -> view(g, byGym.getOrDefault(g.getId(), List.of()), lat, lng, userId))
                .sorted(Comparator.comparing((GymView g) -> g.distanceKm() == null ? Double.MAX_VALUE : g.distanceKm())
                        .thenComparing(g -> -g.monthVisits()))
                .limit(60).toList();

        List<GymCheckin> mine = visits.findByUserId(userId);
        Map<Long, Long> myCounts = mine.stream().filter(v -> v.getDay().compareTo(LocalDate.now().minusDays(60).toString()) >= 0)
                .collect(Collectors.groupingBy(GymCheckin::getGymId, Collectors.counting()));
        Long homeId = myCounts.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey).orElse(null);
        Gym home = homeId == null ? null : gyms.findById(homeId).orElse(null);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("gyms", list);
        out.put("homeGym", home == null ? null : view(home, byGym.getOrDefault(home.getId(), List.of()), lat, lng, userId));
        out.put("checkedInToday", visits.findByUserIdAndDay(userId, LocalDate.now().toString()).isPresent());
        out.put("myMonthVisits", mine.stream().filter(v -> v.getDay().compareTo(monthStart) >= 0).count());
        out.put("myTotalVisits", mine.size());
        out.put("weekStreak", weekStreak(mine));
        out.put("visitXp", VISIT_XP);
        out.put("admin", admin);
        return ResponseEntity.ok(out);
    }

    /** One gym: its numbers and this month's most consistent members. */
    @GetMapping("/{code}")
    public ResponseEntity<?> one(@PathVariable String code, @RequestParam Long userId,
                                 @RequestParam(required = false) Double lat, @RequestParam(required = false) Double lng) {
        Optional<User> me = activeUser(userId);
        if (me.isEmpty()) return error("Please log in again.");
        Optional<Gym> g = gyms.findByCode(code.trim().toUpperCase(Locale.ROOT));
        if (g.isEmpty()) return ResponseEntity.status(404).body(Map.of("message", "No gym with that code."));
        Gym gym = g.get();
        String monthStart = LocalDate.now().withDayOfMonth(1).toString();
        List<GymCheckin> month = visits.findByGymIdAndDayGreaterThanEqual(gym.getId(), monthStart);
        Map<Long, Long> counts = month.stream().collect(Collectors.groupingBy(GymCheckin::getUserId, Collectors.counting()));
        Map<Long, User> byId = users.findAllById(counts.keySet()).stream().filter(u -> !u.isDeactivated())
                .collect(Collectors.toMap(User::getId, Function.identity()));
        List<MemberRank> top = counts.entrySet().stream().filter(e -> byId.containsKey(e.getKey()))
                .sorted(Map.Entry.<Long, Long>comparingByValue().reversed()).limit(20)
                .map(e -> { User u = byId.get(e.getKey());
                    return new MemberRank(u.getId(), u.getName(), u.getAvatarUrl(), Math.max(1, u.getLevel()), e.getValue()); })
                .toList();
        String today = LocalDate.now().toString();
        Optional<GymCheckin> mineToday = visits.findByUserIdAndDay(userId, today);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("gym", view(gym, month, lat, lng, userId));
        out.put("top", top);
        out.put("todayCount", month.stream().filter(v -> v.getDay().equals(today)).count());
        out.put("myMonthVisits", counts.getOrDefault(userId, 0L));
        out.put("checkedInToday", mineToday.isPresent());
        out.put("checkedInHereToday", mineToday.filter(v -> v.getGymId().equals(gym.getId())).isPresent());
        out.put("canApprove", isAdmin(me.get()) && !gym.isApproved());
        out.put("visitXp", VISIT_XP);
        return ResponseEntity.ok(out);
    }

    /** Add a gym where you're standing. Admins' gyms are live at once; others wait for approval. */
    @PostMapping
    public ResponseEntity<?> create(@RequestBody CreateRequest req) {
        if (req == null) return error("Please log in again.");
        Optional<User> me = activeUser(req.userId());
        if (me.isEmpty()) return error("Please log in again.");
        if (!GeoService.validCoordinates(req.latitude(), req.longitude())) {
            return error("Turn on location and stand inside the gym to add it.");
        }
        String name = req.name() == null ? "" : req.name().trim();
        if (name.length() < 3 || name.length() > 80) return error("Give the gym a name (3-80 characters).");
        boolean admin = isAdmin(me.get());
        if (!admin && gyms.findByCreatedByAndApproved(req.userId(), false).size() >= 3) {
            return error("You already have 3 gyms waiting for approval.");
        }
        for (Gym other : gyms.findAll()) {
            if (geo.distanceKm(other.getLatitude(), other.getLongitude(), req.latitude(), req.longitude()) < 0.08) {
                return error(other.getName() + " is already registered here. Scan its QR code to check in.");
            }
        }
        Gym g = new Gym();
        g.setCode(newCode());
        g.setName(name);
        g.setArea(clip(req.area(), 80));
        g.setCity(clip(req.city() == null || req.city().isBlank() ? me.get().getCity() : req.city(), 60));
        g.setLatitude(req.latitude());
        g.setLongitude(req.longitude());
        g.setRadiusM(150);
        g.setCreatedBy(req.userId());
        g.setApproved(admin);
        gyms.save(g);
        return ResponseEntity.ok(Map.of("gym", view(g, List.of(), req.latitude(), req.longitude(), req.userId()),
                "message", admin ? "Gym added and live." : "Gym added. Visits earn XP once an admin approves it."));
    }

    /** Check in: GPS must put you inside the gym. One visit per day. */
    @PostMapping("/{code}/checkin")
    public ResponseEntity<?> checkin(@PathVariable String code, @RequestBody CheckinRequest req) {
        if (req == null) return error("Please log in again.");
        Optional<User> me = activeUser(req.userId());
        if (me.isEmpty()) return error("Please log in again.");
        Optional<Gym> g = gyms.findByCode(code.trim().toUpperCase(Locale.ROOT));
        if (g.isEmpty()) return ResponseEntity.status(404).body(Map.of("message", "No gym with that code."));
        Gym gym = g.get();
        if (!GeoService.validCoordinates(req.latitude(), req.longitude())) {
            return error("Turn on location so FitJanta can confirm you're at " + gym.getName() + ".");
        }
        int accuracy = req.accuracy() == null ? MAX_ACCURACY_M : (int) Math.round(req.accuracy());
        if (accuracy > MAX_ACCURACY_M * 2) {
            return error("Your GPS signal is weak (±" + accuracy + " m). Step near a window or the entrance and try again.");
        }
        int distanceM = (int) Math.round(geo.distanceKm(gym.getLatitude(), gym.getLongitude(), req.latitude(), req.longitude()) * 1000);
        int allowed = gym.getRadiusM() + Math.min(accuracy, MAX_ACCURACY_M);
        if (distanceM > allowed) {
            return error("You're " + distanceM + " m from " + gym.getName() + ". Check in from inside the gym.");
        }
        String today = LocalDate.now().toString();
        Optional<GymCheckin> existing = visits.findByUserIdAndDay(req.userId(), today);
        if (existing.isPresent()) {
            String where = existing.get().getGymId().equals(gym.getId()) ? "here" : "at another gym";
            return error("You've already checked in " + where + " today. Come back tomorrow.");
        }
        GymCheckin v = new GymCheckin();
        v.setGymId(gym.getId());
        v.setUserId(req.userId());
        v.setDay(today);
        v.setDistanceM(distanceM);
        v.setAccuracyM(accuracy);
        visits.save(v);
        User u = xp.recalculate(me.get());

        List<GymCheckin> mine = visits.findByUserId(req.userId());
        String monthStart = LocalDate.now().withDayOfMonth(1).toString();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("xpEarned", gym.isApproved() ? VISIT_XP : 0);
        out.put("message", gym.isApproved() ? "Checked in at " + gym.getName() + "." : "Visit saved. XP starts once this gym is approved.");
        out.put("monthVisits", mine.stream().filter(x -> x.getDay().compareTo(monthStart) >= 0).count());
        out.put("weekStreak", weekStreak(mine));
        out.put("xp", u.getXp());
        out.put("level", u.getLevel());
        return ResponseEntity.ok(out);
    }

    @PostMapping("/{code}/approve")
    public ResponseEntity<?> approve(@PathVariable String code, @RequestBody UserRequest req) {
        if (req == null || activeUser(req.userId()).filter(this::isAdmin).isEmpty()) {
            return ResponseEntity.status(403).body(Map.of("message", "Only FitJanta admins can approve gyms."));
        }
        Optional<Gym> g = gyms.findByCode(code.trim().toUpperCase(Locale.ROOT));
        if (g.isEmpty()) return ResponseEntity.status(404).body(Map.of("message", "No gym with that code."));
        g.get().setApproved(true);
        gyms.save(g.get());
        // members who already visited get their XP now
        visits.findByGymIdAndDayGreaterThanEqual(g.get().getId(), "2000-01-01").stream().map(GymCheckin::getUserId)
                .distinct().forEach(id -> users.findById(id).ifPresent(xp::recalculate));
        return ResponseEntity.ok(Map.of("approved", true));
    }

    /** Gyms ranked by verified visits this month, optionally in one city. */
    @GetMapping("/leaderboard")
    public List<Map<String, Object>> leaderboard(@RequestParam(required = false) String city) {
        String monthStart = LocalDate.now().withDayOfMonth(1).toString();
        Map<Long, List<GymCheckin>> byGym = visits.findByDayGreaterThanEqual(monthStart).stream()
                .collect(Collectors.groupingBy(GymCheckin::getGymId));
        return gyms.findAll().stream().filter(Gym::isApproved)
                .filter(g -> city == null || city.isBlank() || city.trim().equalsIgnoreCase(g.getCity()))
                .map(g -> {
                    List<GymCheckin> v = byGym.getOrDefault(g.getId(), List.of());
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("code", g.getCode());
                    m.put("name", g.getName());
                    m.put("area", g.getArea());
                    m.put("city", g.getCity());
                    m.put("monthVisits", v.size());
                    m.put("members", v.stream().map(GymCheckin::getUserId).distinct().count());
                    return m;
                })
                .sorted(Comparator.comparing((Map<String, Object> m) -> -((Number) m.get("monthVisits")).longValue()))
                .limit(30).toList();
    }

    // ------------------------------------------------------------------

    private GymView view(Gym g, List<GymCheckin> month, Double lat, Double lng, Long userId) {
        Double dist = GeoService.validCoordinates(lat, lng)
                ? Math.round(geo.distanceKm(lat, lng, g.getLatitude(), g.getLongitude()) * 10) / 10.0 : null;
        return new GymView(g.getId(), g.getCode(), g.getName(), g.getArea(), g.getCity(), g.getLatitude(), g.getLongitude(),
                g.getRadiusM(), g.isApproved(), month.size(), month.stream().map(GymCheckin::getUserId).distinct().count(),
                dist, Objects.equals(g.getCreatedBy(), userId));
    }

    /** Weeks in a row (ending this week or last) with at least 3 gym visits. */
    static int weekStreak(List<GymCheckin> mine) {
        Map<LocalDate, Long> perWeek = mine.stream().collect(Collectors.groupingBy(
                v -> LocalDate.parse(v.getDay()).with(java.time.DayOfWeek.MONDAY), Collectors.counting()));
        LocalDate week = LocalDate.now().with(java.time.DayOfWeek.MONDAY);
        if (perWeek.getOrDefault(week, 0L) < 3) week = week.minusWeeks(1);
        int streak = 0;
        while (perWeek.getOrDefault(week, 0L) >= 3) { streak++; week = week.minusWeeks(1); }
        return streak;
    }

    private String newCode() {
        for (int tries = 0; tries < 20; tries++) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 6; i++) sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
            if (gyms.findByCode(sb.toString()).isEmpty()) return sb.toString();
        }
        throw new IllegalStateException("Could not create a gym code");
    }

    private Optional<User> activeUser(Long id) {
        return id == null ? Optional.empty() : users.findById(id).filter(u -> !u.isDeactivated());
    }

    private boolean isAdmin(User u) {
        return u.getEmail() != null && adminEmails.contains(u.getEmail().toLowerCase(Locale.ROOT));
    }

    private static String clip(String s, int max) {
        if (s == null || s.isBlank()) return null;
        s = s.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }

    private static ResponseEntity<?> error(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
