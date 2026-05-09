package com.jupjup.admin;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.jupjup.admin.dto.CollectTriggerRequest;
import com.jupjup.infra.onbid.ApiQuotaManager;
import com.jupjup.scheduler.ItemCollectService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * AdminController 컨트롤러 테스트.
 * 토큰 검증, target 필드 유효성 검사, 응답 포맷 검증.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
class AdminControllerTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("jupjup_test")
            .withUsername("jupjup")
            .withPassword("jupjup1234");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ObjectMapper objectMapper;

    @MockBean
    ItemCollectService collectService;

    @MockBean
    ApiQuotaManager quotaManager;

    private static final String VALID_TOKEN = "test-admin-token"; // application-test.yml 과 일치

    @Test
    @DisplayName("유효한 토큰 + LIST 타겟 — 200 응답")
    void trigger_validToken_list_returns200() throws Exception {
        when(collectService.collectApartmentList()).thenReturn(42);
        when(quotaManager.getQuotaLeft()).thenReturn(858);

        mockMvc.perform(post("/api/v1/admin/collect/trigger")
                        .header("X-Admin-Token", VALID_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CollectTriggerRequest(CollectTriggerRequest.CollectTarget.LIST))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.collected").value(42))
                .andExpect(jsonPath("$.data.failed").value(0))
                .andExpect(jsonPath("$.data.quotaLeft").value(858));
    }

    @Test
    @DisplayName("유효한 토큰 + DETAIL 타겟 — 200 응답")
    void trigger_validToken_detail_returns200() throws Exception {
        when(collectService.collectPendingDetails()).thenReturn(15);
        when(quotaManager.getQuotaLeft()).thenReturn(885);

        mockMvc.perform(post("/api/v1/admin/collect/trigger")
                        .header("X-Admin-Token", VALID_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CollectTriggerRequest(CollectTriggerRequest.CollectTarget.DETAIL))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.collected").value(15));
    }

    @Test
    @DisplayName("유효한 토큰 + BOTH 타겟 — 목록+상세 합산 반환")
    void trigger_validToken_both_returnsCombinedCount() throws Exception {
        when(collectService.collectApartmentList()).thenReturn(30);
        when(collectService.collectPendingDetails()).thenReturn(10);
        when(quotaManager.getQuotaLeft()).thenReturn(760);

        mockMvc.perform(post("/api/v1/admin/collect/trigger")
                        .header("X-Admin-Token", VALID_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CollectTriggerRequest(CollectTriggerRequest.CollectTarget.BOTH))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.collected").value(40));
    }

    @Test
    @DisplayName("잘못된 토큰 — 401 응답")
    void trigger_invalidToken_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/admin/collect/trigger")
                        .header("X-Admin-Token", "wrong-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CollectTriggerRequest(CollectTriggerRequest.CollectTarget.LIST))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("토큰 헤더 없음 — 401 응답")
    void trigger_noToken_returns401() throws Exception {
        mockMvc.perform(post("/api/v1/admin/collect/trigger")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CollectTriggerRequest(CollectTriggerRequest.CollectTarget.LIST))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("target 필드 누락 — 400 응답")
    void trigger_missingTarget_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/admin/collect/trigger")
                        .header("X-Admin-Token", VALID_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("잘못된 target 값 — 400 응답")
    void trigger_invalidTarget_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/admin/collect/trigger")
                        .header("X-Admin-Token", VALID_TOKEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"target\": \"INVALID\"}"))
                .andExpect(status().isBadRequest());
    }
}
