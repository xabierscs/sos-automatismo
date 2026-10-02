package com.inditex.sos.donations;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/donations/cancellations")
public class DonationCancellationController {
    private final DonationCancellationService service;
    public DonationCancellationController(DonationCancellationService service) { this.service = service; }

    @PostMapping("/inspect")
    public List<DonationOrder> inspect(@Valid @RequestBody OrdersRequest request) { return service.inspect(request.orderIds()); }

    @PostMapping("/executions")
    public ResponseEntity<ExecutionResponse> start(@Valid @RequestBody OrdersRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ExecutionResponse.from(service.start(request.orderIds())));
    }

    @GetMapping("/executions/{id}")
    public ExecutionResponse status(@PathVariable UUID id) { return ExecutionResponse.from(service.find(id)); }

    @PostMapping("/executions/{id}/cancel")
    public ResponseEntity<ExecutionResponse> cancel(@PathVariable UUID id) {
        return ResponseEntity.accepted().body(ExecutionResponse.from(service.cancel(id)));
    }

    @PostMapping("/orders/{orderId}/credit/review")
    public DonationCancellationService.CreditReview reviewCredit(@PathVariable String orderId) {
        return service.reviewCredit(orderId);
    }

    @PutMapping("/orders/{orderId}/credit")
    public DonationCancellationRecord updateCredit(@PathVariable String orderId,
            @RequestBody UpdateCreditRequest request) {
        return service.updateCredit(orderId, request.creditId(), request.creditStatus());
    }

    public record OrdersRequest(@NotEmpty List<String> orderIds) { }
    public record UpdateCreditRequest(String creditId, String creditStatus) { }
    public record ExecutionResponse(UUID id, DonationExecution.Status status, String stage, String message,
            String currentOrderId, String currentCreditId, String currentCreditStatus, int total, int processed,
            int percent, List<DonationExecution.OrderResult> results, Instant createdAt, Instant startedAt,
            Instant finishedAt) {
        static ExecutionResponse from(DonationExecution value) {
            return new ExecutionResponse(value.id(), value.status(), value.stage(), value.message(),
                    value.currentOrderId(), value.currentCreditId(), value.currentCreditStatus(), value.total(),
                    value.processed(), value.percent(), value.results(), value.createdAt(), value.startedAt(), value.finishedAt());
        }
    }
}
