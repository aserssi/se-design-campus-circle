package cn.campuscircle;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.List;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = "spring.datasource.url=jdbc:mysql://127.0.0.1:${DB_PORT:3306}/campus_test?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true&allowPublicKeyRetrieval=true")
@ActiveProfiles("demo")
@AutoConfigureMockMvc
class RecruitmentTest {
    private static final String ROOT = "/api/v1/recruitments";
    private static final String POST = """
        {"category":"自习","title":"期末复习","description":"数学","campus":"四平路校区",
         "capacity":3,"shareContact":false}
        """;
    private static final String APPLY = """
        {"shareContact":false,"note":"周三有空"}
        """;

    @Autowired MockMvc http;
    @Autowired DemoAccess accounts;
    @Autowired ObjectMapper mapper;
    @Autowired JdbcTemplate db;
    @Autowired RecruitmentService service;

    @org.junit.jupiter.api.BeforeEach
    void requireDedicatedDatabase() {
        assertEquals("campus_test", db.queryForObject("SELECT DATABASE()", String.class));
    }

    private MockHttpServletRequestBuilder as(int student, MockHttpServletRequestBuilder req) {
        return req.header("Authorization", "Bearer " + accounts.session(student).get("token"))
                  .contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode call(int student, MockHttpServletRequestBuilder req, int status) throws Exception {
        var response = http.perform(as(student, req)).andExpect(status().is(status))
                           .andReturn().getResponse();
        return mapper.readTree(response.getContentAsByteArray());
    }

    private long create() throws Exception {
        return call(1, post(ROOT).content(POST), 201).get("id").asLong();
    }

    private long apply(long id, int student) throws Exception {
        return call(student, post(ROOT+"/"+id+"/applications").content(APPLY), 201)
            .get("applicationId").asLong();
    }

    @Test
    void defaultsAndSearch() throws Exception {
        LocalDate start = LocalDate.now(ZoneId.of("Asia/Shanghai"));
        JsonNode created = call(1, post(ROOT).content(POST), 201);
        assertEquals(1, created.get("memberCount").asInt());
        assertEquals(2, created.get("remaining").asInt());
        var local = Instant.parse(created.get("deadline").asText()).atZone(ZoneId.of("Asia/Shanghai"));
        assertEquals(LocalTime.of(23, 59), local.toLocalTime());
        assertTrue(List.of(start.plusDays(7), LocalDate.now(local.getZone()).plusDays(7)).contains(local.toLocalDate()));
        var list = call(2, get(ROOT).param("campus","四平路校区").param("category","自习"), 200);
        assertEquals(created.get("id"), list.get(0).get("id"));
        assertTrue(call(2, get(ROOT).param("campus","不存在的校区"), 200).isEmpty());
    }

    @Test
    void invalidInputAndIdentitySpoofing() throws Exception {
        http.perform(get(ROOT)).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        for (String bad : List.of(POST.replace(":3,",":1,"), POST.replace("数学","  "),
                POST.replace("false","true"), POST.replace("{","{\"ownerId\":2,"),
                POST.replace("{","{\"deadline\":\"2000-01-01T00:00:00Z\","))) {
            assertEquals("INVALID_REQUEST", call(1, post(ROOT).content(bad), 400).get("code").asText());
        }
    }

    @Test
    void privacyAndDuplicateNotice() throws Exception {
        long id = create();
        String url = ROOT+"/"+id+"/applications";
        call(1, post(url).content(APPLY), 403);
        long ref = apply(id, 2);
        assertEquals("DUPLICATE_APPLICATION", call(2, post(url).content(APPLY), 409).get("code").asText());
        assertEquals(1, db.queryForObject("SELECT COUNT(*) FROM notice WHERE application_id=?", Integer.class, ref));
        call(5, get(url), 403);
        call(5, post(url+"/"+ref+"/approval"), 403);
        assertFalse(call(5, get(ROOT+"/"+id), 200).toString().contains("周三有空"));
        assertEquals("PENDING", call(1, get(url), 200).get(0).get("status").asText());
        call(1, post(ROOT+"/"+create()+"/applications/"+ref+"/approval"), 404);
    }

    @Test
    void expiredPostsAreClosed() throws Exception {
        long id = create(), ref = apply(id, 2);
        db.update("UPDATE recruitment SET deadline=UTC_TIMESTAMP(3)-INTERVAL 1 SECOND WHERE id=?", id);
        assertEquals("ENDED", call(2, get(ROOT+"/"+id), 200).get("status").asText());
        assertEquals("RECRUITMENT_EXPIRED", call(1, post(ROOT+"/"+id+"/applications/"+ref+"/approval"), 409)
            .get("code").asText());
        assertEquals("EXPIRED", db.queryForObject("SELECT status FROM application WHERE id=?", String.class, ref));
        assertEquals("EXPIRED", call(2, get("/api/v1/me/applications"), 200).get(0).get("status").asText());
    }

    @Test
    void automaticExpiryDoesNotRequireAnApprovalRequest() throws Exception {
        long id = create(), ref = apply(id, 3);
        db.update("UPDATE recruitment SET deadline=UTC_TIMESTAMP(3)-INTERVAL 1 SECOND WHERE id=?", id);
        service.expire();
        assertEquals("EXPIRED", db.queryForObject("SELECT end_code FROM recruitment WHERE id=?", String.class, id));
        assertEquals("EXPIRED", db.queryForObject("SELECT status FROM application WHERE id=?", String.class, ref));
        call(4, post(ROOT+"/"+id+"/applications").content(APPLY), 409);
    }

    @Test
    void competingRequestsCannotOverfill() throws Exception {
        long id = create(), first = apply(id, 2);
        String url = ROOT+"/"+id+"/applications/";
        call(1, post(url+first+"/approval"), 200);
        assertEquals("ALREADY_APPROVED", call(1, post(url+first+"/approval"), 409).get("code").asText());
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var jobs = new java.util.ArrayList<Future<String>>();
            for (long ref : List.of(apply(id, 3), apply(id, 4))) {
                jobs.add(pool.submit(() -> {
                    barrier.await(5, TimeUnit.SECONDS);
                    var r = http.perform(as(1, post(url+ref+"/approval"))).andReturn().getResponse();
                    var body = mapper.readTree(r.getContentAsByteArray());
                    return r.getStatus() + "/" + body.path(r.getStatus()==200 ? "status" : "code").asText();
                }));
            }
            var outcomes = List.of(jobs.get(0).get(15, TimeUnit.SECONDS), jobs.get(1).get(15, TimeUnit.SECONDS));
            assertTrue(outcomes.contains("200/APPROVED") && outcomes.contains("409/TEAM_FULL"), outcomes.toString());
        }
        assertEquals(3, call(1, get(ROOT+"/"+id), 200).get("memberCount").asInt());
        assertEquals(2, call(1, get(ROOT+"/"+id+"/applications").param("status","APPROVED"), 200).size());
        assertEquals(1, call(1, get(ROOT+"/"+id+"/applications").param("status","FULL"), 200).size());
        for (JsonNode item : call(1, get(ROOT), 200)) assertNotEquals(id, item.get("id").asLong());
    }
}
