package com.bm.copilot.identity;

import com.bm.copilot.TestcontainersConfiguration;
import com.bm.copilot.health.LlmHealthIndicator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** With the prod profile the API map is not published and no demo accounts exist. */
@SpringBootTest(properties = "DB_PASSWORD=test")
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@Import(TestcontainersConfiguration.class)
class ProductionProfileIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ApplicationContext context;

    @Autowired
    UserRepository users;

    @MockitoBean
    LlmHealthIndicator llmHealthIndicator;

    @BeforeEach
    void geminiProbeIsIsolatedFromReadinessTest() {
        when(llmHealthIndicator.health()).thenReturn(Health.up().build());
    }

    @Test
    void theApiDocumentationIsNotPublished() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isNotFound());
    }

    @Test
    void noDemoAccountsAreCreated() {
        assertThat(context.getBeanNamesForType(DemoUserSeeder.class)).isEmpty();
        assertThat(users.existsByUsername("employee1")).isFalse();
        assertThat(users.existsByUsername("supervisor1")).isFalse();
    }

    @Test
    void healthStaysPublic() throws Exception {
        mockMvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
    }
}
