package com.bm.copilot.servicerequest;

import com.bm.copilot.copilot.agent.RequestSubmissionAgent;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Employee endpoints for service requests (supervisors inherit them). Ownership is checked in the service. */
@RestController
@RequestMapping("/api/requests")
@PreAuthorize("hasRole('EMPLOYEE')")
public class ServiceRequestController {

    private final ServiceRequestService service;
    private final RequestSubmissionAgent submissionAgent;

    public ServiceRequestController(ServiceRequestService service, RequestSubmissionAgent submissionAgent) {
        this.service = service;
        this.submissionAgent = submissionAgent;
    }

    /** Creates a DRAFT owned by the caller. */
    @PostMapping
    public ResponseEntity<ServiceRequestResponse> create(@Valid @RequestBody CreateRequestDto dto) {
        ServiceRequestResponse created = service.create(dto);
        return ResponseEntity.created(URI.create("/api/requests/" + created.id())).body(created);
    }

    /** Edits the caller's own DRAFT. */
    @PutMapping("/{id}")
    public ServiceRequestResponse update(@PathVariable UUID id, @Valid @RequestBody CreateRequestDto dto) {
        return service.update(id, dto);
    }

    /** Sends the caller's own DRAFT to supervisor review. */
    @PostMapping("/{id}/submit")
    public ServiceRequestResponse submit(@PathVariable UUID id) {
        return submissionAgent.run(new RequestSubmissionAgent.Input(id));
    }

    @GetMapping("/mine")
    public List<ServiceRequestResponse> mine() {
        return service.mine();
    }

    @GetMapping("/{id}")
    public ServiceRequestDetails details(@PathVariable UUID id) {
        return service.details(id);
    }
}
