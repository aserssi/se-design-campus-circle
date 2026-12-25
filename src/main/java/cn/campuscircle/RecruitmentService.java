package cn.campuscircle;

import static cn.campuscircle.RecruitmentApi.*;

import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Profile("demo")
@Service
@EnableScheduling
class RecruitmentService {
    private static final String CARDS = """
        SELECT r.*, UTC_TIMESTAMP(3) AS checked_at, s.nickname, 1 + (SELECT COUNT(*) FROM application a
           WHERE a.recruitment_id=r.id AND a.status='APPROVED') AS members
        FROM recruitment r JOIN student s ON s.id=r.owner_id
        WHERE NOT EXISTS (SELECT 1 FROM content_action h
                          WHERE h.content_id=r.id AND h.action_kind='HIDE')
        """;
    private static final String ENTRIES = """
        SELECT a.*, UTC_TIMESTAMP(3) AS checked_at, s.nickname, r.deadline FROM application a
        JOIN student s ON s.id=a.applicant_id JOIN recruitment r ON r.id=a.recruitment_id
        """;
    private static final Set<String> STATES = Set.of("PENDING","APPROVED","FULL","EXPIRED","CLOSED");
    private final JdbcClient db;
    private final Clock clock;

    RecruitmentService(JdbcClient db, Clock clock) {
        this.db = db;
        this.clock = clock;
    }

    private static void text(String value, int limit) {
        if (value == null || value.isBlank() || value.codePointCount(0, value.length()) > limit)
            throw Problem.invalid();
    }

    private static void checkId(long id) {
        if (id < 1 || id > 4294967295L) throw Problem.invalid();
    }

    private static void privateOnly(Boolean shareContact) {
        if (!Boolean.FALSE.equals(shareContact))
            throw new Problem(400, "INVALID_REQUEST", "课堂演示仅支持不分享联系方式");
    }

    private long insert(String sql, Object... args) {
        var key = new GeneratedKeyHolder();
        db.sql(sql).params(args).update(key, "id");
        return Objects.requireNonNull(key.getKey()).longValue();
    }

    @Transactional
    public Card publish(int actor, Post form) {
        privateOnly(form.shareContact());
        text(form.title(), 120);
        text(form.description(), 65535);
        text(form.category(), 40);
        text(form.campus(), 40);
        if (form.capacity() == null || form.capacity() < 2 || form.capacity() > 65535 ||
            form.description().getBytes(StandardCharsets.UTF_8).length > 65535) throw Problem.invalid();

        ZoneId shanghai = ZoneId.of("Asia/Shanghai");
        Instant now = clock.instant();
        Instant deadline = form.deadline() == null
            ? now.atZone(shanghai).toLocalDate().plusDays(7).atTime(23, 59).atZone(shanghai).toInstant()
            : form.deadline().truncatedTo(ChronoUnit.MILLIS);
        if (!deadline.isAfter(now) || deadline.atZone(ZoneOffset.UTC).getYear() > 9999) throw Problem.invalid();
        long id = insert("INSERT INTO content(kind) VALUES ('RECRUITMENT')");
        db.sql("""
            INSERT INTO recruitment(id,owner_id,category,title,description,campus,capacity,deadline)
            VALUES (?,?,?,?,?,?,?,?)
            """).params(id, actor, form.category().strip(), form.title().strip(), form.description().strip(),
                form.campus().strip(), form.capacity(), Timestamp.from(deadline)).update();
        return detail(id);
    }

    private Card card(ResultSet rs, int row) throws SQLException {
        int size = rs.getInt("members"), capacity = rs.getInt("capacity");
        Instant deadline = rs.getTimestamp("deadline").toInstant();
        Timestamp ended = rs.getTimestamp("ended_at");
        String reason = rs.getString("end_reason");
        if (ended == null && size < capacity && !deadline.isAfter(rs.getTimestamp("checked_at").toInstant())) {
            ended = Timestamp.from(deadline);
            reason = "招募已到期";
        }
        return new Card(rs.getLong("id"), rs.getString("nickname"), rs.getString("category"),
            rs.getString("title"), rs.getString("description"), rs.getString("campus"),
            capacity, deadline, ended != null ? "ENDED" : size >= capacity ? "FULL" : "OPEN",
            size, capacity - size, reason, ended == null ? null : ended.toInstant());
    }

    List<Card> search(String campus, String category, boolean onlyOpen) {
        String sql = CARDS;
        List<Object> args = new ArrayList<>();
        if (campus != null) {
            text(campus, 40);
            sql += " AND r.campus=?";
            args.add(campus);
        }
        if (category != null) {
            text(category, 40);
            sql += " AND r.category=?";
            args.add(category);
        }
        return db.sql(sql + " ORDER BY r.id DESC").params(args).query(this::card).list()
            .stream().filter(c -> !onlyOpen || c.status().equals("OPEN")).toList();
    }

    Card detail(long id) {
        checkId(id);
        return db.sql(CARDS + " AND r.id=?").param(id).query(this::card).optional().orElseThrow(Problem::missing);
    }

    private long owner(long id, boolean lock) {
        checkId(id);
        return db.sql("SELECT owner_id FROM recruitment WHERE id=?" + (lock ? " FOR UPDATE" : ""))
            .param(id).query(Long.class).optional().orElseThrow(Problem::missing);
    }

    private static final class Expired extends Problem {
        Expired() {
            super(409, "RECRUITMENT_EXPIRED", "招募已到期");
        }
    }

    private void requireOpen(Card card) {
        if (card.status().equals("OPEN")) return;
        if (card.status().equals("FULL")) throw full();
        String code = db.sql("SELECT COALESCE(end_code,'') FROM recruitment WHERE id=?")
            .param(card.id()).query(String.class).single();
        if (code.isEmpty() || code.equals("EXPIRED")) {
            if (code.isEmpty()) closeExpired(card.id());
            throw new Expired();
        }
        throw new Problem(409, "RECRUITMENT_ENDED", "招募已结束");
    }

    private static Problem full() {
        return new Problem(409, "TEAM_FULL", "名额已满");
    }

    @Transactional(noRollbackFor = Expired.class)
    public Map<String, Object> apply(int actor, long id, Application form) {
        privateOnly(form.shareContact());
        if (form.note() != null) text(form.note(), 300);
        if (actor == owner(id, true)) throw Problem.forbidden();
        requireOpen(detail(id));
        if (db.sql("SELECT id FROM application WHERE recruitment_id=? AND applicant_id=?")
                .params(id, actor).query(Long.class).optional().isPresent())
            throw new Problem(409, "DUPLICATE_APPLICATION", "你已经提交过申请");
        long app = insert("INSERT INTO application(recruitment_id,applicant_id,note) VALUES (?,?,?)",
            id, actor, form.note() == null ? "" : form.note().strip());
        insert("INSERT INTO notice(application_id) VALUES (?)", app);
        return Map.of("applicationId", app, "recruitmentId", id, "status", "PENDING");
    }

    private Entry entry(ResultSet rs, int row) throws SQLException {
        String note = rs.getString("note");
        String status = rs.getString("status");
        Timestamp decided = rs.getTimestamp("decided_at");
        Timestamp deadline = rs.getTimestamp("deadline");
        if (status.equals("PENDING") && !deadline.after(rs.getTimestamp("checked_at"))) {
            status = "EXPIRED";
            decided = deadline;
        }
        return new Entry(rs.getLong("id"), rs.getLong("recruitment_id"), rs.getString("nickname"),
            status, note.isEmpty() ? null : note, rs.getTimestamp("created_at").toInstant(),
            decided == null ? null : decided.toInstant());
    }

    List<Entry> queue(int actor, long id, String status) {
        if (owner(id, false) != actor) throw Problem.forbidden();
        if (status != null && !STATES.contains(status)) throw Problem.invalid();
        return db.sql(ENTRIES + " WHERE r.id=? ORDER BY a.id").param(id).query(this::entry).list()
            .stream().filter(a -> status == null || status.equals(a.status())).toList();
    }

    List<Entry> mine(int actor) {
        return db.sql(ENTRIES + " WHERE a.applicant_id=? ORDER BY a.id DESC")
            .param(actor).query(this::entry).list();
    }

    @Transactional(noRollbackFor = Expired.class)
    public Map<String, Object> approve(int actor, long id, long app) {
        checkId(app);
        // All changes to one group's admission queue take the same lock first.
        if (owner(id, true) != actor) throw Problem.forbidden();
        String status = db.sql("SELECT status FROM application WHERE recruitment_id=? AND id=?")
            .params(id, app).query(String.class).optional().orElseThrow(Problem::missing);
        switch (status) {
            case "APPROVED" -> throw new Problem(409, "ALREADY_APPROVED", "该申请已获准");
            case "FULL" -> throw full();
            case "EXPIRED" -> throw new Problem(409, "RECRUITMENT_EXPIRED", "招募已到期");
            case "CLOSED" -> throw new Problem(409, "RECRUITMENT_ENDED", "招募已结束");
        }
        Card before = detail(id);
        requireOpen(before);
        int changed = db.sql("""
            UPDATE application SET status='APPROVED', decided_at=UTC_TIMESTAMP(3)
            WHERE id=? AND recruitment_id=? AND status='PENDING'
            """).params(app, id).update();
        if (changed != 1) throw new IllegalStateException("Unexpected application transition");
        boolean last = before.remaining() == 1;
        if (last) db.sql("""
            UPDATE application SET status='FULL', decided_at=UTC_TIMESTAMP(3)
            WHERE recruitment_id=? AND status='PENDING'
            """).param(id).update();
        return Map.of("applicationId", app, "status", "APPROVED", "memberCount", before.memberCount()+1,
            "capacity", before.capacity(), "recruitmentStatus", last ? "FULL" : "OPEN");
    }

    // Reads enforce the cutoff immediately, even between two cleanup runs.
    @Scheduled(fixedDelay = 15000)
    @Transactional
    public void expire() {
        var ids = db.sql("""
            SELECT id FROM recruitment WHERE ended_at IS NULL AND deadline <= UTC_TIMESTAMP(3)
              AND capacity > 1 + (SELECT COUNT(*) FROM application a
                        WHERE a.recruitment_id=recruitment.id AND a.status='APPROVED')
            ORDER BY id LIMIT 100 FOR UPDATE SKIP LOCKED
            """).query(Long.class).list();
        for (long id : ids) closeExpired(id);
    }

    // Caller owns the recruitment lock. A cutoff is committed even on an HTTP 409.
    private void closeExpired(long id) {
        db.sql("UPDATE recruitment SET end_code='EXPIRED', end_reason='招募已到期', ended_at=deadline WHERE id=?")
            .param(id).update();
        db.sql("""
            UPDATE application a JOIN recruitment r ON r.id=a.recruitment_id
            SET a.status='EXPIRED', a.decided_at=r.deadline WHERE r.id=? AND a.status='PENDING'
            """).param(id).update();
    }
}
