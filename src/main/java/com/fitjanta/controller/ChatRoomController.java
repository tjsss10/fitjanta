package com.fitjanta.controller;

import com.fitjanta.model.ChatMessage;
import com.fitjanta.model.ChatRoom;
import com.fitjanta.model.RoomMember;
import com.fitjanta.model.User;
import com.fitjanta.repository.ChatMessageRepository;
import com.fitjanta.repository.ChatRoomRepository;
import com.fitjanta.repository.RoomMemberRepository;
import com.fitjanta.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Goal rooms: Bulk, Cut, Lean and Prep. Each room is a group chat that needs
 * permission to join: a member asks (answering the room's question), and a
 * room moderator or a FitJanta admin approves or declines.
 *
 * Admins are set with app.admin-emails (comma separated). They moderate every room.
 * Chat updates by polling (the app asks for new messages every few seconds).
 */
@RestController
@RequestMapping("/api/rooms")
@Order(6)
public class ChatRoomController implements CommandLineRunner {

    private static final int MAX_TEXT = 1000;
    private static final int PAGE = 40;
    private static final int MAX_PER_MINUTE = 12;

    private final ChatRoomRepository rooms;
    private final RoomMemberRepository members;
    private final ChatMessageRepository messages;
    private final UserRepository users;
    private final Set<String> adminEmails;

    public ChatRoomController(ChatRoomRepository rooms, RoomMemberRepository members, ChatMessageRepository messages,
                              UserRepository users, @Value("${app.admin-emails:tgavhane340@gmail.com}") String admins) {
        this.rooms = rooms;
        this.members = members;
        this.messages = messages;
        this.users = users;
        this.adminEmails = Arrays.stream(admins.split(",")).map(String::trim).map(String::toLowerCase)
                .filter(s -> !s.isEmpty()).collect(Collectors.toSet());
    }

    // ------------------------------------------------------------------
    // Seed the four rooms
    // ------------------------------------------------------------------

    @Override
    public void run(String... args) {
        seed("BULK", "Bulk Room", "Lean bulking: eating in a surplus, progressive overload and growing without getting sloppy.",
                "What's your current weight, and how much are you aiming to gain?", "bi-graph-up-arrow", 1);
        seed("CUT", "Cut Room", "Fat loss phases: deficits, cardio, hunger hacks and keeping strength while dieting.",
                "Where are you in your cut (start weight, current weight, weeks in)?", "bi-fire", 2);
        seed("LEAN", "Lean Room", "Recomp and staying lean all year: maintenance calories, habits and consistency.",
                "What's your goal for the next 3 months?", "bi-droplet-half", 3);
        seed("PREP", "Prep Room", "For athletes in or after contest prep: peak week, posing, check-ins and the post-show rebound.",
                "Which show and division are you prepping for, and how many weeks out are you?", "bi-trophy-fill", 4);
    }

    private void seed(String code, String name, String desc, String question, String icon, int order) {
        ChatRoom r = rooms.findById(code).orElseGet(() -> new ChatRoom(code, name, desc, question, icon, order));
        r.setName(name);
        r.setDescription(desc);
        r.setJoinQuestion(question);
        r.setIcon(icon);
        r.setSortOrder(order);
        rooms.save(r);
    }

    // ------------------------------------------------------------------
    // Views
    // ------------------------------------------------------------------

    public record RoomView(String code, String name, String description, String joinQuestion, String icon,
                           long memberCount, String myStatus, boolean canModerate, long pendingCount,
                           long unread, String lastMessage, LocalDateTime lastMessageAt) {
    }

    public record MessageView(Long id, Long userId, String userName, String userAvatar, int userLevel,
                              boolean mod, String text, LocalDateTime createdAt) {
    }

    public record RequestView(Long memberId, Long userId, String name, String avatarUrl, int level,
                              String goal, String note, LocalDateTime requestedAt) {
    }

    public record JoinRequest(Long userId, String note) {
    }

    public record DecideRequest(Long userId, Boolean approve) {
    }

    public record MessageRequest(Long userId, String text) {
    }

    public record UserRequest(Long userId) {
    }

    // ------------------------------------------------------------------
    // Rooms
    // ------------------------------------------------------------------

    @GetMapping
    public ResponseEntity<?> list(@RequestParam Long userId) {
        Optional<User> me = activeUser(userId);
        if (me.isEmpty()) return error("Please log in again.");
        boolean admin = isAdmin(me.get());
        Map<String, RoomMember> mine = members.findByUserId(userId).stream()
                .collect(Collectors.toMap(RoomMember::getRoomCode, Function.identity(), (a, b) -> a));
        List<RoomView> out = new ArrayList<>();
        for (ChatRoom r : rooms.findAllByOrderBySortOrderAsc()) {
            RoomMember m = mine.get(r.getCode());
            boolean canMod = admin || (m != null && m.isMod());
            boolean inside = admin || (m != null && m.isApproved());
            ChatMessage last = inside ? messages.findFirstByRoomCodeOrderByIdDesc(r.getCode()) : null;
            long unread = inside && m != null ? messages.countByRoomCodeAndIdGreaterThan(r.getCode(), m.getLastReadId()) : 0;
            out.add(new RoomView(r.getCode(), r.getName(), r.getDescription(), r.getJoinQuestion(), r.getIcon(),
                    members.countByRoomCodeAndStatus(r.getCode(), RoomMember.APPROVED),
                    admin ? "APPROVED" : m == null ? "NONE" : m.getStatus(),
                    canMod, canMod ? members.countByRoomCodeAndStatus(r.getCode(), RoomMember.PENDING) : 0,
                    unread, last == null ? null : preview(last), last == null ? null : last.getCreatedAt()));
        }
        return ResponseEntity.ok(out);
    }

    // Ask to join (or ask again after being declined)
    @PostMapping("/{code}/join")
    public ResponseEntity<?> join(@PathVariable String code, @RequestBody JoinRequest req) {
        if (req == null) return error("Please log in again.");
        Optional<User> me = activeUser(req.userId());
        if (me.isEmpty()) return error("Please log in again.");
        if (!rooms.existsById(code)) return notFound();
        String note = req.note() == null ? "" : req.note().trim();
        if (note.length() < 3) return error("Answer the room's question so the moderators know you.");
        if (note.length() > 300) note = note.substring(0, 300);

        RoomMember m = members.findByRoomCodeAndUserId(code, req.userId()).orElseGet(RoomMember::new);
        if (m.isApproved()) return error("You're already in this room.");
        if (RoomMember.PENDING.equals(m.getStatus())) return error("Your request is waiting for a moderator.");
        m.setRoomCode(code);
        m.setUserId(req.userId());
        m.setNote(note);
        m.setRequestedAt(LocalDateTime.now());
        m.setDecidedAt(null);
        m.setDecidedBy(null);
        // FitJanta admins go straight in; everyone else waits for approval
        m.setStatus(isAdmin(me.get()) ? RoomMember.APPROVED : RoomMember.PENDING);
        members.save(m);
        return ResponseEntity.ok(Map.of("status", m.getStatus(),
                "message", m.isApproved() ? "You're in." : "Request sent. A moderator will let you in soon."));
    }

    @PostMapping("/{code}/leave")
    public ResponseEntity<?> leave(@PathVariable String code, @RequestBody UserRequest req) {
        if (req == null || req.userId() == null) return error("Please log in again.");
        members.findByRoomCodeAndUserId(code, req.userId()).ifPresent(members::delete);
        return ResponseEntity.ok(Map.of("status", "NONE"));
    }

    // Pending requests (moderators only)
    @GetMapping("/{code}/requests")
    public ResponseEntity<?> requests(@PathVariable String code, @RequestParam Long userId) {
        if (!canModerate(code, userId)) return forbidden();
        List<RoomMember> pending = members.findByRoomCodeAndStatusOrderByIdAsc(code, RoomMember.PENDING);
        Map<Long, User> byId = usersById(pending.stream().map(RoomMember::getUserId).toList());
        return ResponseEntity.ok(pending.stream().filter(m -> byId.containsKey(m.getUserId())).map(m -> {
            User u = byId.get(m.getUserId());
            return new RequestView(m.getId(), u.getId(), u.getName(), u.getAvatarUrl(), Math.max(1, u.getLevel()),
                    u.getGoal(), m.getNote(), m.getRequestedAt());
        }).toList());
    }

    @PostMapping("/{code}/requests/{memberId}")
    public ResponseEntity<?> decide(@PathVariable String code, @PathVariable Long memberId, @RequestBody DecideRequest req) {
        if (req == null || !canModerate(code, req.userId())) return forbidden();
        Optional<RoomMember> found = members.findById(memberId).filter(m -> m.getRoomCode().equals(code));
        if (found.isEmpty()) return notFound();
        RoomMember m = found.get();
        m.setStatus(Boolean.TRUE.equals(req.approve()) ? RoomMember.APPROVED : RoomMember.REJECTED);
        m.setDecidedBy(req.userId());
        m.setDecidedAt(LocalDateTime.now());
        members.save(m);
        return ResponseEntity.ok(Map.of("status", m.getStatus(),
                "pendingCount", members.countByRoomCodeAndStatus(code, RoomMember.PENDING)));
    }

    // Members list (anyone inside the room)
    @GetMapping("/{code}/members")
    public ResponseEntity<?> memberList(@PathVariable String code, @RequestParam Long userId) {
        if (!canRead(code, userId)) return forbidden();
        List<RoomMember> list = members.findByRoomCodeAndStatusOrderByIdAsc(code, RoomMember.APPROVED);
        Map<Long, User> byId = usersById(list.stream().map(RoomMember::getUserId).toList());
        return ResponseEntity.ok(list.stream().filter(m -> byId.containsKey(m.getUserId())).map(m -> {
            User u = byId.get(m.getUserId());
            return Map.of("userId", u.getId(), "name", u.getName(), "avatarUrl", u.getAvatarUrl() == null ? "" : u.getAvatarUrl(),
                    "level", Math.max(1, u.getLevel()), "mod", m.isMod() || isAdmin(u));
        }).toList());
    }

    // Admins can make a member a moderator of the room (or remove that)
    @PostMapping("/{code}/members/{memberUserId}/mod")
    public ResponseEntity<?> toggleMod(@PathVariable String code, @PathVariable Long memberUserId, @RequestBody UserRequest req) {
        if (req == null || activeUser(req.userId()).filter(this::isAdmin).isEmpty()) return forbidden();
        Optional<RoomMember> m = members.findByRoomCodeAndUserId(code, memberUserId).filter(RoomMember::isApproved);
        if (m.isEmpty()) return notFound();
        m.get().setRole(m.get().isMod() ? RoomMember.MEMBER : RoomMember.MOD);
        members.save(m.get());
        return ResponseEntity.ok(Map.of("mod", m.get().isMod()));
    }

    // Moderators can remove a member
    @PostMapping("/{code}/members/{memberUserId}/remove")
    public ResponseEntity<?> removeMember(@PathVariable String code, @PathVariable Long memberUserId, @RequestBody UserRequest req) {
        if (req == null || !canModerate(code, req.userId())) return forbidden();
        members.findByRoomCodeAndUserId(code, memberUserId).ifPresent(members::delete);
        return ResponseEntity.ok(Map.of("removed", memberUserId));
    }

    // ------------------------------------------------------------------
    // Messages
    // ------------------------------------------------------------------

    /** after = newest id the app has (poll for new); before = oldest id shown (scroll back). */
    @GetMapping("/{code}/messages")
    public ResponseEntity<?> read(@PathVariable String code, @RequestParam Long userId,
                                  @RequestParam(required = false) Long after,
                                  @RequestParam(required = false) Long before) {
        if (!canRead(code, userId)) return forbidden();
        List<ChatMessage> list;
        if (after != null) {
            list = messages.findByRoomCodeAndIdGreaterThanOrderByIdAsc(code, after, PageRequest.of(0, 100));
        } else {
            list = new ArrayList<>(messages.findByRoomCodeAndIdLessThanOrderByIdDesc(code,
                    before == null ? Long.MAX_VALUE : before, PageRequest.of(0, PAGE)));
            Collections.reverse(list);
        }
        if (!list.isEmpty()) markRead(code, userId, list.get(list.size() - 1).getId());
        return ResponseEntity.ok(views(code, list));
    }

    @PostMapping("/{code}/messages")
    public ResponseEntity<?> send(@PathVariable String code, @RequestBody MessageRequest req) {
        if (req == null || !canRead(code, req.userId())) return forbidden();
        String text = req.text() == null ? "" : req.text().trim();
        if (text.isEmpty()) return error("Write something first.");
        if (text.length() > MAX_TEXT) return error("Messages can be up to " + MAX_TEXT + " characters.");
        if (messages.countByUserIdAndCreatedAtAfter(req.userId(), LocalDateTime.now().minusMinutes(1)) >= MAX_PER_MINUTE) {
            return ResponseEntity.status(429).body(Map.of("message", "Slow down a little. Try again in a minute."));
        }
        ChatMessage m = new ChatMessage();
        m.setRoomCode(code);
        m.setUserId(req.userId());
        m.setText(text);
        m = messages.save(m);
        markRead(code, req.userId(), m.getId());
        return ResponseEntity.ok(views(code, List.of(m)).get(0));
    }

    // The author or a moderator can delete a message
    @DeleteMapping("/messages/{id}")
    public ResponseEntity<?> deleteMessage(@PathVariable Long id, @RequestParam Long userId) {
        Optional<ChatMessage> m = messages.findById(id);
        if (m.isEmpty()) return notFound();
        if (!Objects.equals(m.get().getUserId(), userId) && !canModerate(m.get().getRoomCode(), userId)) return forbidden();
        messages.delete(m.get());
        return ResponseEntity.ok(Map.of("deleted", id));
    }

    // ------------------------------------------------------------------

    private List<MessageView> views(String code, List<ChatMessage> list) {
        Map<Long, User> byId = usersById(list.stream().map(ChatMessage::getUserId).collect(Collectors.toSet()));
        Set<Long> mods = members.findByRoomCodeAndStatusOrderByIdAsc(code, RoomMember.APPROVED).stream()
                .filter(RoomMember::isMod).map(RoomMember::getUserId).collect(Collectors.toSet());
        return list.stream().map(m -> {
            User u = byId.get(m.getUserId());
            boolean mod = mods.contains(m.getUserId()) || (u != null && isAdmin(u));
            return new MessageView(m.getId(), m.getUserId(), u == null ? "FitJanta member" : u.getName(),
                    u == null ? null : u.getAvatarUrl(), u == null ? 1 : Math.max(1, u.getLevel()), mod,
                    m.getText(), m.getCreatedAt());
        }).toList();
    }

    private void markRead(String code, Long userId, Long id) {
        members.findByRoomCodeAndUserId(code, userId).ifPresent(m -> {
            if (id > m.getLastReadId()) {
                m.setLastReadId(id);
                members.save(m);
            }
        });
    }

    private static String preview(ChatMessage m) {
        String t = m.getText() == null ? "" : m.getText();
        return t.length() > 60 ? t.substring(0, 60) + "…" : t;
    }

    private Optional<User> activeUser(Long id) {
        return id == null ? Optional.empty() : users.findById(id).filter(u -> !u.isDeactivated());
    }

    private boolean isAdmin(User u) {
        return u.getEmail() != null && adminEmails.contains(u.getEmail().toLowerCase());
    }

    private boolean canRead(String code, Long userId) {
        Optional<User> u = activeUser(userId);
        if (u.isEmpty() || !rooms.existsById(code)) return false;
        return isAdmin(u.get()) || members.findByRoomCodeAndUserId(code, userId).map(RoomMember::isApproved).orElse(false);
    }

    private boolean canModerate(String code, Long userId) {
        Optional<User> u = activeUser(userId);
        if (u.isEmpty() || !rooms.existsById(code)) return false;
        return isAdmin(u.get()) || members.findByRoomCodeAndUserId(code, userId).map(RoomMember::isMod).orElse(false);
    }

    private Map<Long, User> usersById(Collection<Long> ids) {
        return users.findAllById(ids).stream().filter(u -> !u.isDeactivated())
                .collect(Collectors.toMap(User::getId, Function.identity()));
    }

    private static ResponseEntity<Map<String, String>> error(String message) {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    private static ResponseEntity<Map<String, String>> forbidden() {
        return ResponseEntity.status(403).body(Map.of("message", "Join this room first. A moderator has to let you in."));
    }

    private static ResponseEntity<Map<String, String>> notFound() {
        return ResponseEntity.status(404).body(Map.of("message", "Not found."));
    }
}
