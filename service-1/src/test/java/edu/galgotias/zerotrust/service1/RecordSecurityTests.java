package edu.galgotias.zerotrust.service1;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.galgotias.zerotrust.service1.model.RecordItem;
import edu.galgotias.zerotrust.service1.store.RecordStore;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class RecordSecurityTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RecordStore store;

    private JwtRequestPostProcessor as(String username, String role) {
        return jwt().jwt(token -> token.claim("preferred_username", username))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Test
    void healthIsPublic() throws Exception {
        mockMvc.perform(get("/api/health")).andExpect(status().isOk());
    }

    @Test
    void recordsWithoutTokenAreRejected() throws Exception {
        mockMvc.perform(get("/api/records")).andExpect(status().isUnauthorized());
    }

    @Test
    void invalidTokenIsRejected() throws Exception {
        mockMvc.perform(get("/api/records").header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void userCanCreateAndReadOwnRecord() throws Exception {
        mockMvc.perform(post("/api/records").with(as("alice", "USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"first note\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.owner").value("alice"));
        mockMvc.perform(get("/api/records").with(as("alice", "USER")))
                .andExpect(status().isOk());
    }

    @Test
    void userCannotReadAnotherUsersRecord() throws Exception {
        RecordItem item = store.add("alice", "private");
        mockMvc.perform(get("/api/records/" + item.id()).with(as("mallory", "USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerCanReadOwnRecordById() throws Exception {
        RecordItem item = store.add("alice", "mine");
        mockMvc.perform(get("/api/records/" + item.id()).with(as("alice", "USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.text").value("mine"));
    }

    @Test
    void adminAndAuditorCanReadAnyRecord() throws Exception {
        RecordItem item = store.add("alice", "shared view");
        mockMvc.perform(get("/api/records/" + item.id()).with(as("bob", "ADMIN")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/records/" + item.id()).with(as("carol", "AUDITOR")))
                .andExpect(status().isOk());
    }

    @Test
    void auditorCannotWrite() throws Exception {
        mockMvc.perform(post("/api/records").with(as("carol", "AUDITOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"nope\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void userCannotDelete() throws Exception {
        RecordItem item = store.add("alice", "keep");
        mockMvc.perform(delete("/api/records/" + item.id()).with(as("alice", "USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanDelete() throws Exception {
        RecordItem item = store.add("alice", "remove me");
        mockMvc.perform(delete("/api/records/" + item.id()).with(as("bob", "ADMIN")))
                .andExpect(status().isNoContent());
    }

    @Test
    void blankTextIsRejected() throws Exception {
        mockMvc.perform(post("/api/records").with(as("alice", "USER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"  \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unknownPathIsDeniedByDefault() throws Exception {
        mockMvc.perform(get("/api/unknown").with(as("bob", "ADMIN")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/unknown")).andExpect(status().isUnauthorized());
    }
}
