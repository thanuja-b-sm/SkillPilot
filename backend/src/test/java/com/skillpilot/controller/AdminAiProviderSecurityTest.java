package com.skillpilot.controller;

import com.skillpilot.dto.ai.AdminAiProvidersOverviewResponse;
import com.skillpilot.dto.request.AdminAiProviderConfigRequest;
import com.skillpilot.service.ai.AiOrchestratorService;
import com.skillpilot.service.ai.AiRuntimeConfigurationService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AdminAiProviderSecurityTest {

    @Test
    void controllerRequiresAdminRole() {
        PreAuthorize annotation = AdminAiController.class.getAnnotation(PreAuthorize.class);
        assertThat(annotation).isNotNull();
        assertThat(annotation.value()).isEqualTo("hasRole('ADMIN')");
    }

    @Test
    void configRequestToStringRedactsApiKey() {
        AdminAiProviderConfigRequest req = new AdminAiProviderConfigRequest();
        req.setModel("meta-llama/llama-3.1-8b-instruct:free");
        req.setApiKey("sk-or-v1-VERY_SECRET_VALUE");

        String text = req.toString();
        assertThat(text).doesNotContain("sk-or-v1-VERY_SECRET_VALUE");
        assertThat(text).contains("[REDACTED]");
    }

    @Test
    void controllerReturnsBadRequestForUnknownProviderOrInvalidUrl() {
        AiOrchestratorService orchestrator = mock(AiOrchestratorService.class);
        AiRuntimeConfigurationService runtime = mock(AiRuntimeConfigurationService.class);
        AdminAiController controller = new AdminAiController(orchestrator, runtime);

        AdminAiProviderConfigRequest req = new AdminAiProviderConfigRequest();
        req.setBaseUrl("http://127.0.0.1:9999/v1");
        when(runtime.configureProvider("unknown", req))
                .thenThrow(new IllegalArgumentException("Unknown AI provider: unknown"));

        ResponseEntity<?> resp = controller.configureProvider("unknown", req);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        @SuppressWarnings("unchecked")
        Map<String, Object> body = (Map<String, Object>) resp.getBody();
        assertThat(body).containsKey("error");
    }

    @Test
    void getProvidersReturnsRuntimeOnlyOverview() {
        AiOrchestratorService orchestrator = mock(AiOrchestratorService.class);
        AiRuntimeConfigurationService runtime = mock(AiRuntimeConfigurationService.class);
        AdminAiProvidersOverviewResponse mockOverview = AdminAiProvidersOverviewResponse.builder()
                .configurationMode("RUNTIME_ONLY")
                .providerOrder(List.of("gemini"))
                .firstEligibleProvider("GEMINI")
                .fallbackActive(false)
                .providers(List.of())
                .build();
        when(runtime.getProvidersOverview()).thenReturn(mockOverview);

        AdminAiController controller = new AdminAiController(orchestrator, runtime);
        ResponseEntity<AdminAiProvidersOverviewResponse> resp = controller.getProviders();
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody()).isNotNull();
        assertThat(resp.getBody().getConfigurationMode()).isEqualTo("RUNTIME_ONLY");
    }
}
