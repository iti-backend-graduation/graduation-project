package com.bm.copilot.copilot;

import com.bm.copilot.copilot.agent.CopilotOrchestrator;
import com.bm.copilot.copilot.agent.RequestSubmissionAgent;
import com.bm.copilot.servicerequest.ServiceRequestResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/copilot")
public class CopilotController {

    private final CopilotOrchestrator orchestrator;
    private final RequestSubmissionAgent requestSubmissionAgent;

    public CopilotController(CopilotOrchestrator orchestrator, RequestSubmissionAgent requestSubmissionAgent) {
        this.orchestrator = orchestrator;
        this.requestSubmissionAgent = requestSubmissionAgent;
    }

    @PostMapping("/ask")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public AskResponse ask(@Valid @RequestBody AskRequest request) {
        return orchestrator.ask(request.question());
    }

    /** Explicit employee confirmation tool; request remains pending until a supervisor decides. */
    @PostMapping("/tools/submit-request")
    @PreAuthorize("hasRole('EMPLOYEE')")
    @ResponseStatus(HttpStatus.OK)
    public ServiceRequestResponse submitRequest(@Valid @RequestBody RequestSubmissionAgent.Input input) {
        return requestSubmissionAgent.run(input);
    }
}
