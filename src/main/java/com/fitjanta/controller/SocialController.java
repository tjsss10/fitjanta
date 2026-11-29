package com.fitjanta.controller;

import com.fitjanta.model.Follow;
import com.fitjanta.model.FoodLog;
import com.fitjanta.model.User;
import com.fitjanta.repository.FollowRepository;
import com.fitjanta.repository.FoodLogRepository;
import com.fitjanta.repository.PostRepository;
import com.fitjanta.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Instagram-style social graph: follow / unfollow, followers and following
 * lists, and the meals a member logged with Food AI (if they share them).
 */
@RestController
@RequestMapping("/api/social")
public class SocialController {

    private final FollowRepository follows;
    private final UserRepository users;
    private final PostRepository posts;
    private final FoodLogRepository foodLogs;

    public SocialController(FollowRepository follows, UserRepository users, PostRepository posts,
                            FoodLogRepository foodLogs) {
        this.follows = follows;
        this.users = users;
        this.posts = posts;
        this.foodLogs = foodLogs;
    }

    public record FollowRequest(Long followerId) {
    }

    public record Member(Long id, String name, String city, String avatarUrl, int level,
                         boolean followedByViewer, boolean isViewer) {
    }

    public record Counts(Long userId, long posts, long followers, long following,
                         boolean followedByViewer, boolean followsViewer, boolean shareMeals) {
    }

    public record MealView(Long id, String mealType, String description, int calories, double protein,
                           double carbs, double fat, int healthScore, String logDate, LocalDateTime createdAt) {
    }

    // Follow / unfollow (toggle)
    @PostMapping("/{userId}/follow")
    public ResponseEntity<?> toggle(@PathVariable Long userId, @RequestBody FollowRequest req) {
        if (req == null || req.followerId() == null || !users.existsById(req.followerId())) {
            return error("Please log in again.");
        }
        if (!users.existsById(userId)) return ResponseEntity.status(404).body(Map.of("message", "Member not found."));
        if (Objects.equals(userId, req.followerId())) return error("You can't follow yourself.");

        Optional<Follow> existing = follows.findByFollowerIdAndFollowingId(req.followerId(), userId);
        boolean following;
        if (existing.isPresent()) {
            follows.delete(existing.get());
            following = false;
        } else {
            Follow f = new Follow();
            f.setFollowerId(req.followerId());
            f.setFollowingId(userId);
            try {
                follows.save(f);
            } catch (org.springframework.dao.DataIntegrityViolationException already) {
                // double tap
            }
            following = true;
        }
        return ResponseEntity.ok(Map.of("following", following, "followers", follows.countByFollowingId(userId)));
    }

    @GetMapping("/{userId}/counts")
    public ResponseEntity<?> counts(@PathVariable Long userId, @RequestParam(required = false) Long viewerId) {
        Optional<User> u = users.findById(userId);
        if (u.isEmpty()) return ResponseEntity.status(404).body(Map.of("message", "Member not found."));
        boolean fbv = viewerId != null && follows.existsByFollowerIdAndFollowingId(viewerId, userId);
        boolean fv = viewerId != null && follows.existsByFollowerIdAndFollowingId(userId, viewerId);
        return ResponseEntity.ok(new Counts(userId, posts.countByUserId(userId), follows.countByFollowingId(userId),
                follows.countByFollowerId(userId), fbv, fv, u.get().isShareMeals()));
    }

    @GetMapping("/{userId}/followers")
    public List<Member> followers(@PathVariable Long userId, @RequestParam(required = false) Long viewerId) {
        return members(follows.findByFollowingIdOrderByIdDesc(userId).stream().map(Follow::getFollowerId).toList(), viewerId);
    }

    @GetMapping("/{userId}/following")
    public List<Member> following(@PathVariable Long userId, @RequestParam(required = false) Long viewerId) {
        return members(follows.findByFollowerIdOrderByIdDesc(userId).stream().map(Follow::getFollowingId).toList(), viewerId);
    }

    // People to follow: most active members the viewer doesn't follow yet
    @GetMapping("/suggestions/{viewerId}")
    public List<Member> suggestions(@PathVariable Long viewerId) {
        Set<Long> already = new HashSet<>(follows.followingIds(viewerId));
        List<Long> ids = users.findAllByOrderByXpDesc().stream().map(User::getId)
                .filter(id -> !id.equals(viewerId) && !already.contains(id)).limit(12).toList();
        return members(ids, viewerId);
    }

    // Meals logged with Food AI. Hidden from others if the member turned sharing off.
    @GetMapping("/{userId}/meals")
    public ResponseEntity<?> meals(@PathVariable Long userId, @RequestParam(required = false) Long viewerId) {
        Optional<User> u = users.findById(userId);
        if (u.isEmpty()) return ResponseEntity.status(404).body(Map.of("message", "Member not found."));
        boolean self = Objects.equals(userId, viewerId);
        if (!self && !u.get().isShareMeals()) {
            return ResponseEntity.ok(Map.of("hidden", true, "meals", List.of()));
        }
        List<MealView> list = foodLogs.findTop60ByUserIdOrderByIdDesc(userId).stream().map(this::meal).toList();
        return ResponseEntity.ok(Map.of("hidden", false, "meals", list));
    }

    // ------------------------------------------------------------------

    private MealView meal(FoodLog f) {
        return new MealView(f.getId(), f.getMealType(), f.getDescription(), f.getCalories(),
                round1(f.getProtein()), round1(f.getCarbs()), round1(f.getFat()), f.getHealthScore(),
                f.getLogDate(), f.getCreatedAt());
    }

    private List<Member> members(List<Long> ids, Long viewerId) {
        Map<Long, User> byId = users.findAllById(ids).stream().collect(Collectors.toMap(User::getId, Function.identity()));
        Set<Long> viewerFollows = viewerId == null ? Set.of() : new HashSet<>(follows.followingIds(viewerId));
        return ids.stream().map(byId::get).filter(Objects::nonNull)
                .map(u -> new Member(u.getId(), u.getName(), u.getCity(), u.getAvatarUrl(), Math.max(1, u.getLevel()),
                        viewerFollows.contains(u.getId()), Objects.equals(u.getId(), viewerId)))
                .toList();
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }

    private static ResponseEntity<Map<String, String>> error(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }
}
