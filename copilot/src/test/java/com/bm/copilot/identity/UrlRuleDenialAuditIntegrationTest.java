package com.bm.copilot.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.bm.copilot.TestcontainersConfiguration;
import com.bm.copilot.common.CorrelationId;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * A refusal made by the URL rule (/api/approvals/**) happens in the security filter, before any controller.
 * It must be audited like a refusal made by @PreAuthorize.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class UrlRuleDenialAuditIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    UserRepository users;

    @Test
    void anEmployeeRefusedByTheUrlRuleIsAuditedExactlyOnce() throws Exception {
        String login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"employee1\",\"password\":\"Employee#123\"}"))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(login, "$.accessToken");
        String correlationId = UUID.randomUUID().toString();
        String path = "/api/approvals/" + UUID.randomUUID() + "/approve";

        mockMvc.perform(post(path)
                        .header("Authorization", "Bearer " + token)
                        .header(CorrelationId.HEADER, correlationId))
                .andExpect(status().isForbidden());

        List<Map<String, Object>> events = jdbc.queryForList(
                "SELECT action, actor_id, entity_id, details::text AS details FROM audit_events WHERE correlation_id = ?",
                correlationId);
        assertThat(events).hasSize(1);
        Map<String, Object> event = events.get(0);
        assertThat(event.get("action")).isEqualTo("ACCESS_DENIED");
        assertThat(event.get("actor_id")).isEqualTo(users.findByUsername("employee1").orElseThrow().getId());
        assertThat(event.get("entity_id")).isEqualTo(path);
        assertThat((String) event.get("details")).contains("EMPLOYEE").contains("POST");
    }
}
