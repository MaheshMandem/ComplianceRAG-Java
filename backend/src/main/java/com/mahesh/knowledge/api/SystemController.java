package com.mahesh.knowledge.api;

import com.mahesh.knowledge.api.dto.KnowledgeDtos.ProviderStatusResponse;
import com.mahesh.knowledge.service.LlmOrchestratorService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/system")
public class SystemController {

    private final LlmOrchestratorService llmOrchestratorService;

    public SystemController(LlmOrchestratorService llmOrchestratorService) {
        this.llmOrchestratorService = llmOrchestratorService;
    }

    @GetMapping("/providers")
    public ProviderStatusResponse providers() {
        return llmOrchestratorService.getProviderStatus();
    }
}
