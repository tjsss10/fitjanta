package com.fitjanta.controller;

import com.fitjanta.model.*;
import com.fitjanta.repository.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Crews: groups of athletes who hold map zones together and battle other crews in their city.
 * Joining needs the crew's invite code, so a crew only lets in people its members invite.
 *
 * Weekly crew score (only verified data counts):
 *   10 per zone the crew holds + 1 per verified km in the last 7 days + 2 per gym visit in the last 7 days
 */
@RestController
@RequestMapping("/api/crews")
public class CrewController {

    public static final List<String> COLORS = List.of("#D9C7A8", "#9CB59F", "#C9978F", "#8FA2BC", "#A493BE", "#D7794A", "#7FB8B0", "#C4B06A");
    private static final int MAX_MEMBERS = 30;
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final CrewRepository crews;
    private final CrewMemberRepository members;
    private final UserRepository users;
    private final TerritoryRepository territories;
    private final ActivityRepository activities;
    private final GymCheckinRepository gymVisits;

    public CrewController(CrewRepository crews, CrewMemberRepository members, UserRepository users,
                          TerritoryRepository territories, ActivityRepository activities, GymCheckinRepository gymVisits) {
        this.crews = crews;
        this.members = members;
        this.users = users;
        this.territories = territories;
        this.activities = activities;
        this.gymVisits = gymVisits;
    }

    public record Standing(Long id, String name, String tag, String color, String city, int members,
                           int zones, int zonesThisWeek, double weekKm, int weekGymVisits, int score, int rank, int cityRank) {
    }

    public record MemberView(Long userId, String name, String avatarUrl, int level, String role,
                             int zones, double weekKm, int weekGymVisits, boolean me) {
    }

    public record CreateRequest(Long userId, String name, String tag, String color) {
    }

    public record JoinRequest(Long userId, String code) {
    }

    public record UserRequest(Long userId) {
    }

    public record RemoveRequest(Long userId, Long memberUserId) {
    }

    // ------------------------------------------------------------------

    @GetMapping
    public ResponseEntity<?> overview(@RequestParam Long userId) {
        Optional<User> me = activeUser(userId);
        if (me.isEmpty()) return error("Please log in again.");
        Board board = board();
        Optional<CrewMember> mine = members.findByUserId(userId);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("colors", COLORS);
        out.put("standings", board.standings);
        String city = me.get().getCity();
        out.put("city", city);
        out.put("cityStandings", city == null ? List.of() : board.standings.stream()
                .filter(s -> city.equalsIgnoreCase(s.city())).toList());
        if (mine.isEmpty()) {
            out.put("crew", null);
            return ResponseEntity.ok(out);
        }
        Crew crew = crews.findById(mine.get().getCrewId()).orElse(null);
        if (crew == null) {
            members.delete(mine.get());
            out.put("crew", null);
            return ResponseEntity.ok(out);
        }
        ensureOwner(crew);
        Standing st = board.standings.stream().filter(s -> s.id().equals(crew.getId())).findFirst().orElse(null);
        List<MemberView> roster = board.roster.getOrDefault(crew.getId(), List.of()).stream()
                .map(m -> new MemberView(m.userId(), m.name(), m.avatarUrl(), m.level(), m.role(), m.zones(), m.weekKm(),
                        m.weekGymVisits(), m.userId().equals(userId)))
                .toList();
        boolean owner = Objects.equals(crew.getOwnerId(), userId);
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("id", crew.getId());
        c.put("name", crew.getName());
        c.put("tag", crew.getTag());
        c.put("color", crew.getColor());
        c.put("city", crew.getCity());
        c.put("owner", owner);
        c.put("inviteCode", crew.getInviteCode());
        c.put("standing", st);
        c.put("members", roster);
        c.put("recap", recap(crew, st, board));
        out.put("crew", c);
        return ResponseEntity.ok(out);
    }

    @PostMapping
    public ResponseEntity<?> create(@RequestBody CreateRequest req) {
        if (req == null) return error("Please log in again.");
        Optional<User> me = activeUser(req.userId());
        if (me.isEmpty()) return error("Please log in again.");
        if (members.findByUserId(req.userId()).isPresent()) return error("Leave your current crew first.");
        String name = req.name() == null ? "" : req.name().trim().replaceAll("\\s+", " ");
        if (name.length() < 3 || name.length() > 40) return error("Crew names are 3-40 characters.");
        if (crews.existsByNameIgnoreCase(name)) return error("That crew name is taken.");
        String tag = req.tag() == null ? "" : req.tag().trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        if (tag.length() < 2 || tag.length() > 4) return error("Pick a 2-4 letter tag, like PNQ or IRON.");
        String color = COLORS.contains(req.color()) ? req.color() : COLORS.get(RANDOM.nextInt(COLORS.size()));

        Crew c = new Crew();
        c.setName(name);
        c.setTag(tag);
        c.setColor(color);
        c.setCity(me.get().getCity());
        c.setOwnerId(req.userId());
        c.setInviteCode(newCode());
        crews.save(c);
        CrewMember m = new CrewMember();
        m.setCrewId(c.getId());
        m.setUserId(req.userId());
        m.setRole(CrewMember.OWNER);
        members.save(m);
        return overview(req.userId());
    }

    @PostMapping("/join")
    public ResponseEntity<?> join(@RequestBody JoinRequest req) {
        if (req == null || activeUser(req.userId()).isEmpty()) return error("Please log in again.");
        if (members.findByUserId(req.userId()).isPresent()) return error("Leave your current crew first.");
        String code = req.code() == null ? "" : req.code().trim().toUpperCase(Locale.ROOT);
        Optional<Crew> crew = crews.findByInviteCode(code);
        if (crew.isEmpty()) return error("That invite code doesn't match any crew.");
        if (members.countByCrewId(crew.get().getId()) >= MAX_MEMBERS) return error("This crew is full (" + MAX_MEMBERS + " members).");
        CrewMember m = new CrewMember();
        m.setCrewId(crew.get().getId());
        m.setUserId(req.userId());
        m.setRole(CrewMember.MEMBER);
        members.save(m);
        return overview(req.userId());
    }

    @PostMapping("/leave")
    public ResponseEntity<?> leave(@RequestBody UserRequest req) {
        if (req == null || req.userId() == null) return error("Please log in again.");
        Optional<CrewMember> m = members.findByUserId(req.userId());
        if (m.isEmpty()) return overview(req.userId());
        Long crewId = m.get().getCrewId();
        members.delete(m.get());
        List<CrewMember> rest = members.findByCrewIdOrderByJoinedAtAsc(crewId);
        crews.findById(crewId).ifPresent(c -> {
            if (rest.isEmpty()) crews.delete(c);
            else if (Objects.equals(c.getOwnerId(), req.userId())) ensureOwner(c);
        });
        return overview(req.userId());
    }

    @PostMapping("/remove")
    public ResponseEntity<?> remove(@RequestBody RemoveRequest req) {
        if (req == null || req.userId() == null) return error("Please log in again.");
        Optional<CrewMember> owner = members.findByUserId(req.userId()).filter(CrewMember::isOwner);
        if (owner.isEmpty()) return ResponseEntity.status(403).body(Map.of("message", "Only the crew owner can remove members."));
        Optional<CrewMember> target = members.findByUserId(req.memberUserId())
                .filter(t -> t.getCrewId().equals(owner.get().getCrewId()) && !t.isOwner());
        if (target.isEmpty()) return error("That athlete isn't in your crew.");
        members.delete(target.get());
        return overview(req.userId());
    }

    /** New invite code (the old one stops working). */
    @PostMapping("/invite")
    public ResponseEntity<?> newInvite(@RequestBody UserRequest req) {
        if (req == null || req.userId() == null) return error("Please log in again.");
        Optional<CrewMember> owner = members.findByUserId(req.userId()).filter(CrewMember::isOwner);
        if (owner.isEmpty()) return ResponseEntity.status(403).body(Map.of("message", "Only the crew owner can change the invite code."));
        crews.findById(owner.get().getCrewId()).ifPresent(c -> { c.setInviteCode(newCode()); crews.save(c); });
        return overview(req.userId());
    }

    /** Crew tag and colour for every member, for the map. */
    public Map<Long, Crew> crewByUser() {
        Map<Long, Crew> byId = crews.findAll().stream().collect(Collectors.toMap(Crew::getId, Function.identity()));
        Map<Long, Crew> out = new HashMap<>();
        for (CrewMember m : members.findAll()) {
            Crew c = byId.get(m.getCrewId());
            if (c != null) out.put(m.getUserId(), c);
        }
        return out;
    }

    // ------------------------------------------------------------------
    // Scoring
    // ------------------------------------------------------------------

    private record Row(Long userId, String name, String avatarUrl, int level, String role, int zones, int zonesThisWeek,
                       double weekKm, int weekGymVisits) {
    }

    private record Board(List<Standing> standings, Map<Long, List<Row>> roster) {
    }

    private Board board() {
        LocalDateTime weekAgo = LocalDateTime.now().minusDays(7);
        String weekStart = LocalDate.now().minusDays(6).toString();
        List<CrewMember> all = members.findAll();
        Map<Long, User> people = users.findAllById(all.stream().map(CrewMember::getUserId).toList()).stream()
                .filter(u -> !u.isDeactivated()).collect(Collectors.toMap(User::getId, Function.identity()));
        Map<Long, Long> gymWeek = gymVisits.findByDayGreaterThanEqual(weekStart).stream()
                .collect(Collectors.groupingBy(GymCheckin::getUserId, Collectors.counting()));

        Map<Long, List<Row>> roster = new HashMap<>();
        for (CrewMember m : all) {
            User u = people.get(m.getUserId());
            if (u == null) continue;
            List<Territory> held = territories.findByUserId(u.getId());
            int thisWeek = (int) held.stream().filter(t -> t.getClaimedAt() != null && t.getClaimedAt().isAfter(weekAgo)).count();
            double km = activities.findByUserId(u.getId()).stream()
                    .filter(a -> a.isVerified() && a.getDate() != null && a.getDate().compareTo(weekStart) >= 0)
                    .mapToDouble(Activity::getDistance).sum();
            roster.computeIfAbsent(m.getCrewId(), k -> new ArrayList<>()).add(new Row(u.getId(), u.getName(), u.getAvatarUrl(),
                    Math.max(1, u.getLevel()), m.getRole(), held.size(), thisWeek, Math.round(km * 10) / 10.0,
                    gymWeek.getOrDefault(u.getId(), 0L).intValue()));
        }
        roster.values().forEach(l -> l.sort(Comparator.comparing((Row r) -> -(r.zones() * 10 + r.weekKm() + r.weekGymVisits() * 2))));

        List<Standing> raw = new ArrayList<>();
        for (Crew c : crews.findAll()) {
            List<Row> rows = roster.getOrDefault(c.getId(), List.of());
            if (rows.isEmpty()) continue;
            int zones = rows.stream().mapToInt(Row::zones).sum();
            int zonesWeek = rows.stream().mapToInt(Row::zonesThisWeek).sum();
            double km = Math.round(rows.stream().mapToDouble(Row::weekKm).sum() * 10) / 10.0;
            int gym = rows.stream().mapToInt(Row::weekGymVisits).sum();
            int score = (int) Math.round(zones * 10 + km + gym * 2);
            raw.add(new Standing(c.getId(), c.getName(), c.getTag(), c.getColor(), c.getCity(), rows.size(),
                    zones, zonesWeek, km, gym, score, 0, 0));
        }
        raw.sort(Comparator.comparing((Standing s) -> -s.score()).thenComparing(Standing::name));
        Map<String, Integer> cityCounter = new HashMap<>();
        List<Standing> ranked = new ArrayList<>();
        for (int i = 0; i < raw.size(); i++) {
            Standing s = raw.get(i);
            String key = s.city() == null ? "" : s.city().toLowerCase(Locale.ROOT);
            int cityRank = cityCounter.merge(key, 1, Integer::sum);
            ranked.add(new Standing(s.id(), s.name(), s.tag(), s.color(), s.city(), s.members(), s.zones(), s.zonesThisWeek(),
                    s.weekKm(), s.weekGymVisits(), s.score(), i + 1, cityRank));
        }
        return new Board(ranked, roster);
    }

    private Map<String, Object> recap(Crew crew, Standing st, Board board) {
        Map<String, Object> r = new LinkedHashMap<>();
        if (st == null) return r;
        List<Standing> city = board.standings.stream()
                .filter(s -> s.city() != null && s.city().equalsIgnoreCase(crew.getCity())).toList();
        String headline;
        if (st.zones() == 0) headline = "Your crew holds no zones yet. Claim one on the map to get on the board.";
        else headline = crew.getName() + " holds " + st.zones() + (st.zones() == 1 ? " zone" : " zones")
                + (crew.getCity() == null ? "" : " in " + crew.getCity())
                + (city.size() > 1 ? " and is #" + st.cityRank() + " of " + city.size() + " crews there." : ".");
        r.put("headline", headline);
        Standing ahead = null;
        for (Standing s : city) { if (s.cityRank() == st.cityRank() - 1) ahead = s; }
        if (ahead != null) {
            int gap = ahead.score() - st.score() + 1;
            r.put("chase", gap + " points to pass " + ahead.name() + ". That's " + (int) Math.ceil(gap / 10.0)
                    + " more zones, or " + gap + " verified km this week.");
        } else if (city.size() > 1) {
            r.put("chase", "You lead the city. Keep claiming zones to stay on top.");
        }
        r.put("week", st.zonesThisWeek() + (st.zonesThisWeek() == 1 ? " zone" : " zones") + " claimed, " + st.weekKm()
                + " km run or walked and " + st.weekGymVisits() + (st.weekGymVisits() == 1 ? " gym visit" : " gym visits")
                + " by the crew this week.");
        return r;
    }

    private void ensureOwner(Crew c) {
        List<CrewMember> list = members.findByCrewIdOrderByJoinedAtAsc(c.getId());
        if (list.isEmpty()) return;
        boolean ok = c.getOwnerId() != null && list.stream().anyMatch(m -> m.getUserId().equals(c.getOwnerId()));
        if (ok) return;
        CrewMember next = list.get(0);
        next.setRole(CrewMember.OWNER);
        members.save(next);
        c.setOwnerId(next.getUserId());
        crews.save(c);
    }

    private String newCode() {
        for (int tries = 0; tries < 20; tries++) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 6; i++) sb.append(CODE_CHARS.charAt(RANDOM.nextInt(CODE_CHARS.length())));
            if (crews.findByInviteCode(sb.toString()).isEmpty()) return sb.toString();
        }
        throw new IllegalStateException("Could not create an invite code");
    }

    private Optional<User> activeUser(Long id) {
        return id == null ? Optional.empty() : users.findById(id).filter(u -> !u.isDeactivated());
    }

    private static ResponseEntity<?> error(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
