package edu.galgotias.zerotrust.baseline;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import edu.galgotias.zerotrust.baseline.model.RecordItem;
import edu.galgotias.zerotrust.baseline.store.RecordStore;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class BaselineSecurityTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RecordStore store;

    private JwtRequestPostProcessor as(String username) {
        return jwt().jwt(token -> token.claim("preferred_username", username));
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
    void anyLoggedInUserCanCreateRecord() throws Exception {
        mockMvc.perform(post("/api/records").with(as("alice"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"note\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.owner").value("alice"));
    }

    @Test
    void anyLoggedInUserCanReadAnotherUsersRecord() throws Exception {
        RecordItem item = store.add("alice", "private");
        mockMvc.perform(get("/api/records/" + item.id()).with(as("mallory")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.text").value("private"));
    }

    @Test
    void anyLoggedInUserCanListEveryRecord() throws Exception {
        store.add("alice", "a");
        mockMvc.perform(get("/api/records").with(as("mallory")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].owner").exists());
    }

    @Test
    void anyLoggedInUserCanDeleteRecord() throws Exception {
        RecordItem item = store.add("alice", "to delete");
        mockMvc.perform(delete("/api/records/" + item.id()).with(as("mallory")))
                .andExpect(status().isNoContent());
    }
}
