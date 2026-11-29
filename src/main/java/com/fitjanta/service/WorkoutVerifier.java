package com.fitjanta.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Checks that a workout really happened before it can earn XP.
 *
 *  - GPS workouts (walk / run / ride): distance is measured from the GPS
 *    route, not typed in. Bad GPS fixes are dropped, jumps faster than a human
 *    can move are ignored, and the whole route must fit inside the live
 *    session the server timed. Vehicle-speed trips are rejected.
 *  - Photo workouts (gym, yoga, swim, treadmill): the server times the session
 *    and a photo taken at the gym is attached for everyone to see.
 */
@Service
public class WorkoutVerifier {

    /** One GPS fix: latitude, longitude, time (epoch ms), accuracy (m). */
    public record Point(double lat, double lng, long t, double acc) {
    }

    public record GpsResult(boolean ok, String note, double distanceKm, double avgSpeedKmh, double maxSpeedKmh,
                            String type, List<double[]> route) {
    }

    static final double MAX_ACCURACY_M = 40;
    static final int MIN_POINTS = 6;
    static final long MIN_SPAN_MS = 3 * 60_000;

    /** Top speed a person can hold for a few seconds, km/h. */
    static double burstLimit(String type) {
        return switch (norm(type)) {
            case "walking" -> 12;
            case "running" -> 28;
            case "cycling" -> 65;
            default -> 28;
        };
    }

    /** Highest believable average for a whole session, km/h. */
    static double averageLimit(String type) {
        return switch (norm(type)) {
            case "walking" -> 8.5;
            case "running" -> 22;
            case "cycling" -> 45;
            default -> 22;
        };
    }

    public static boolean usesGps(String type) {
        String t = norm(type);
        return t.equals("walking") || t.equals("running") || t.equals("cycling");
    }

    /**
     * @param sessionStartMs when the server started the session
     * @param nowMs          when the server received the finished workout
     */
    public GpsResult checkRoute(String type, List<Point> raw, long sessionStartMs, long nowMs) {
        String t = norm(type);
        List<Point> pts = new ArrayList<>();
        long last = Long.MIN_VALUE;
        for (Point p : raw) {
            if (p == null || Double.isNaN(p.lat()) || Double.isNaN(p.lng())) continue;
            if (Math.abs(p.lat()) > 90 || Math.abs(p.lng()) > 180) continue;
            if (p.acc() <= 0 || p.acc() > MAX_ACCURACY_M) continue;
            // Every fix must be inside the session the server timed
            if (p.t() < sessionStartMs - 60_000 || p.t() > nowMs + 60_000) continue;
            if (p.t() <= last) continue;
            last = p.t();
            pts.add(p);
        }
        if (pts.size() < MIN_POINTS) {
            return fail(type, "Not enough GPS signal. Keep the app open outdoors while you move.");
        }
        long span = pts.get(pts.size() - 1).t() - pts.get(0).t();
        if (span < MIN_SPAN_MS) {
            return fail(type, "The GPS route is shorter than 3 minutes.");
        }

        double burst = burstLimit(t);
        double total = 0, skipped = 0, maxSpeed = 0;
        List<double[]> route = new ArrayList<>();
        route.add(new double[]{round5(pts.get(0).lat()), round5(pts.get(0).lng())});
        for (int i = 1; i < pts.size(); i++) {
            Point a = pts.get(i - 1), b = pts.get(i);
            double km = haversineKm(a.lat(), a.lng(), b.lat(), b.lng());
            double hours = (b.t() - a.t()) / 3_600_000.0;
            if (hours <= 0) continue;
            double kmh = km / hours;
            // Ignore jitter: moves smaller than the GPS error
            double noiseKm = Math.max(a.acc(), b.acc()) / 2000.0;
            if (km < noiseKm) continue;
            if (kmh > burst) {          // teleport / vehicle jump
                skipped += km;
                continue;
            }
            total += km;
            maxSpeed = Math.max(maxSpeed, kmh);
            route.add(new double[]{round5(b.lat()), round5(b.lng())});
        }

        if (skipped > 0.15 * (total + skipped) && skipped > 0.3) {
            return fail(type, "Part of this route moved faster than a person can. It looks like a vehicle.");
        }
        double spanHours = span / 3_600_000.0;
        double avg = total / spanHours;
        if (avg > averageLimit(t)) {
            return fail(type, String.format(Locale.ROOT,
                    "Average speed %.1f km/h is too fast for %s.", avg, t));
        }
        if (total < 0.05) {
            return fail(type, "You didn't move far enough to count.");
        }

        // A "run" at walking pace is counted as a walk
        String finalType = type;
        String note = "GPS verified";
        if (t.equals("running") && avg < 6.0) {
            finalType = "Walking";
            note = "GPS verified. Pace was walking speed, so it's counted as a walk.";
        }
        return new GpsResult(true, note, round2(total), round1(avg), round1(maxSpeed), finalType, simplify(route, 300));
    }

    private static GpsResult fail(String type, String note) {
        return new GpsResult(false, note, 0, 0, 0, type, List.of());
    }

    /** Keeps at most max points, evenly spread, always keeping the last. */
    static List<double[]> simplify(List<double[]> route, int max) {
        if (route.size() <= max) return route;
        List<double[]> out = new ArrayList<>();
        double step = (route.size() - 1) / (double) (max - 1);
        for (int i = 0; i < max; i++) out.add(route.get((int) Math.round(i * step)));
        return out;
    }

    public static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1), dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 6371.0 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    /** XP for a verified workout. Capped so one session can't farm the leaderboard. */
    public static int xpFor(String type, double km, int minutes) {
        int xp = switch (norm(type)) {
            case "walking" -> (int) Math.round(km * 10);
            case "running" -> (int) Math.round(km * 15);
            case "cycling" -> (int) Math.round(km * 6);
            case "yoga" -> (int) Math.round(minutes * 1.5);
            default -> minutes * 2;     // workout, gym, swimming
        };
        return Math.max(0, Math.min(xp, 150));
    }

    /** Highest believable distance for a treadmill / indoor session with photo proof. */
    public static double maxIndoorKm(String type, int minutes) {
        double h = minutes / 60.0;
        return switch (norm(type)) {
            case "walking" -> h * 7;
            case "running" -> h * 16;
            case "cycling" -> h * 35;
            default -> 0;
        };
    }

    static String norm(String type) {
        return type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
    }

    private static double round1(double v) { return Math.round(v * 10) / 10.0; }
    private static double round2(double v) { return Math.round(v * 100) / 100.0; }
    private static double round5(double v) { return Math.round(v * 1e5) / 1e5; }
}
