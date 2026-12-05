package com.bm.copilot.copilot.agent;

import com.bm.copilot.common.ApiError.FieldViolation;
import com.bm.copilot.common.ValidationFailedException;
import com.bm.copilot.servicerequest.ServiceRequestResponse;
import com.bm.copilot.servicerequest.ServiceRequestService;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotNull;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** Explicit, schema-validated write tool; it can only send the caller's complete draft for supervisor review. */
@Component
public class RequestSubmissionAgent implements Agent<RequestSubmissionAgent.Input, ServiceRequestResponse> {

    public record Input(@NotNull UUID requestId) {
    }

    private final ServiceRequestService requests;
    private final Validator validator;

    public RequestSubmissionAgent(ServiceRequestService requests, Validator validator) {
        this.requests = requests;
        this.validator = validator;
    }

    @Override
    public ServiceRequestResponse run(Input input) {
        if (input == null) {
            throw new ValidationFailedException(List.of(new FieldViolation("requestId", "is required")));
        }
        List<FieldViolation> violations = validator.validate(input).stream()
                .map(error -> new FieldViolation(error.getPropertyPath().toString(), error.getMessage()))
                .toList();
        if (!violations.isEmpty()) {
            throw new ValidationFailedException(violations);
        }
        return requests.submit(input.requestId());
    }
}
