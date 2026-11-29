package com.fitjanta;

import com.fitjanta.service.WorkoutVerifier;
import com.fitjanta.service.WorkoutVerifier.Point;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WorkoutVerifierTest {

    private final WorkoutVerifier v = new WorkoutVerifier();
    private static final long START = 1_800_000_000_000L;

    /** A straight route north at a steady speed, one fix every 5 s. */
    private static List<Point> route(double kmh, int minutes, double acc) {
        List<Point> pts = new ArrayList<>();
        double degPerKm = 1 / 111.2;
        for (int s = 0; s <= minutes * 60; s += 5) {
            double km = kmh * s / 3600.0;
            pts.add(new Point(18.5 + km * degPerKm, 73.85, START + s * 1000L, acc));
        }
        return pts;
    }

    private long end(int minutes) {
        return START + minutes * 60_000L + 1000;
    }

    @Test
    void realRunIsVerifiedWithMeasuredDistance() {
        var r = v.checkRoute("Running", route(10, 30, 8), START, end(30));
        assertTrue(r.ok(), r.note());
        assertEquals(5.0, r.distanceKm(), 0.1);
        assertEquals(10.0, r.avgSpeedKmh(), 0.3);
        assertEquals("Running", r.type());
    }

    @Test
    void carTripIsRejected() {
        var r = v.checkRoute("Running", route(50, 20, 8), START, end(20));
        assertFalse(r.ok());
    }

    @Test
    void walkingPaceRunCountsAsWalk() {
        var r = v.checkRoute("Running", route(4.8, 30, 8), START, end(30));
        assertTrue(r.ok(), r.note());
        assertEquals("Walking", r.type());
    }

    @Test
    void routeOutsideTheSessionIsIgnored() {
        // Points recorded yesterday can't be replayed into today's session
        var r = v.checkRoute("Walking", route(5, 30, 8), START + 86_400_000L, START + 86_400_000L + 1_800_000L);
        assertFalse(r.ok());
    }

    @Test
    void inaccurateGpsIsNotTrusted() {
        var r = v.checkRoute("Walking", route(5, 30, 150), START, end(30));
        assertFalse(r.ok());
    }

    @Test
    void teleportJumpsAreRejected() {
        List<Point> pts = new ArrayList<>(route(9, 20, 8));
        // jump 5 km in 5 seconds in the middle
        Point mid = pts.get(pts.size() / 2);
        for (int i = pts.size() / 2; i < pts.size(); i++) {
            Point p = pts.get(i);
            pts.set(i, new Point(p.lat() + 5 / 111.2, p.lng(), p.t(), p.acc()));
        }
        assertNotNull(mid);
        var r = v.checkRoute("Running", pts, START, end(20));
        assertFalse(r.ok());
    }

    @Test
    void xpIsCapped() {
        assertEquals(75, WorkoutVerifier.xpFor("Running", 5, 30));
        assertEquals(150, WorkoutVerifier.xpFor("Running", 42, 240));
        assertEquals(60, WorkoutVerifier.xpFor("Workout", 0, 30));
    }
}
