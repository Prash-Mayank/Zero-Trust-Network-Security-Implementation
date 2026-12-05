package edu.galgotias.zerotrust.policy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.galgotias.zerotrust.policy.model.AuditEvent;
import edu.galgotias.zerotrust.policy.repo.AuditEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class DecideEndpointTests {

    private static final String ALLOWED_BODY =
            "{\"subject\":\"alice\",\"roles\":[\"USER\"],\"method\":\"GET\",\"path\":\"/service-1/api/records\",\"ip\":\"127.0.0.1\"}";

    private static final String DENIED_BODY =
            "{\"subject\":\"mallory\",\"roles\":[\"USER\"],\"method\":\"DELETE\",\"path\":\"/service-1/api/records/1\",\"ip\":\"127.0.0.1\"}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuditEventRepository audit;

    @Test
    void missingKeyIsRejected() throws Exception {
        mockMvc.perform(post("/internal/decide").contentType(MediaType.APPLICATION_JSON).content(ALLOWED_BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void wrongKeyIsRejected() throws Exception {
        mockMvc.perform(post("/internal/decide").header("X-Internal-Key", "wrong")
                        .contentType(MediaType.APPLICATION_JSON).content(ALLOWED_BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validKeyReturnsDecisionAndWritesAuditEvent() throws Exception {
        long before = audit.count();
        mockMvc.perform(post("/internal/decide").header("X-Internal-Key", "test-key")
                        .contentType(MediaType.APPLICATION_JSON).content(ALLOWED_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(true));
        assertEquals(before + 1, audit.count());
        AuditEvent last = audit.findTop100ByOrderByIdDesc().get(0);
        assertEquals("alice", last.getSubject());
        assertTrue(last.isAllowed());
    }

    @Test
    void deniedRequestIsAuditedToo() throws Exception {
        mockMvc.perform(post("/internal/decide").header("X-Internal-Key", "test-key")
                        .contentType(MediaType.APPLICATION_JSON).content(DENIED_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.allowed").value(false));
        AuditEvent last = audit.findTop100ByOrderByIdDesc().get(0);
        assertEquals("mallory", last.getSubject());
        assertFalse(last.isAllowed());
    }

    @Test
    void blankMethodIsRejected() throws Exception {
        mockMvc.perform(post("/internal/decide").header("X-Internal-Key", "test-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"alice\",\"roles\":[],\"method\":\"\",\"path\":\"/x\",\"ip\":\"1.1.1.1\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void veryLongPathIsStoredTruncated() throws Exception {
        String longPath = "/service-1/api/" + "a".repeat(800);
        mockMvc.perform(post("/internal/decide").header("X-Internal-Key", "test-key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"alice\",\"roles\":[\"USER\"],\"method\":\"GET\",\"path\":\"" + longPath
                                + "\",\"ip\":\"127.0.0.1\"}"))
                .andExpect(status().isOk());
        AuditEvent last = audit.findTop100ByOrderByIdDesc().get(0);
        assertEquals(500, last.getPath().length());
    }
}
