package edu.galgotias.zerotrust.policy;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.galgotias.zerotrust.policy.model.AuditEvent;
import edu.galgotias.zerotrust.policy.repo.AuditEventRepository;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class AuditEndpointTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AuditEventRepository audit;

    private JwtRequestPostProcessor as(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void noTokenIsRejected() throws Exception {
        mockMvc.perform(get("/audit")).andExpect(status().isUnauthorized());
    }

    @Test
    void userCannotReadAuditLog() throws Exception {
        mockMvc.perform(get("/audit").with(as("USER"))).andExpect(status().isForbidden());
    }

    @Test
    void auditorAndAdminCanReadAuditLog() throws Exception {
        mockMvc.perform(get("/audit").with(as("AUDITOR"))).andExpect(status().isOk());
        mockMvc.perform(get("/audit").with(as("ADMIN"))).andExpect(status().isOk());
    }

    @Test
    void allowedFilterReturnsOnlyMatchingEvents() throws Exception {
        audit.save(new AuditEvent(Instant.now(), "filter-user", "USER", "DELETE", "/x", "1.1.1.1", false, "no matching rule"));
        mockMvc.perform(get("/audit").param("allowed", "false").with(as("AUDITOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].allowed").value(false));
    }

    @Test
    void auditLogCannotBeDeletedThroughTheApi() throws Exception {
        mockMvc.perform(delete("/audit").with(as("ADMIN"))).andExpect(status().isForbidden());
    }
}
