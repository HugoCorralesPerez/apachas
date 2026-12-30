package com.hugocorrales.apachas.settlement;

import java.time.LocalDate;
import java.util.List;

import com.hugocorrales.apachas.settlement.SettlementService.Summary;
import com.hugocorrales.apachas.user.CurrentUser;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/groups/{groupId}")
public class SettlementController {

    private final SettlementService service;

    public SettlementController(SettlementService service) {
        this.service = service;
    }

    public record PaymentRequest(
            @NotNull(message = "Elige quién paga.") Long fromId,
            @NotNull(message = "Elige quién cobra.") Long toId,
            long amountCents,
            @NotNull(message = "Elige una fecha.") LocalDate paidOn) {
    }

    public record PaymentResponse(Long id, Long fromId, Long toId, long amountCents, LocalDate paidOn) {

        static PaymentResponse from(Payment p) {
            return new PaymentResponse(p.getId(), p.getFrom().getId(), p.getTo().getId(), p.getAmountCents(),
                    p.getPaidOn());
        }
    }

    @GetMapping("/summary")
    Summary summary(@PathVariable Long groupId, @AuthenticationPrincipal CurrentUser user) {
        return service.summary(groupId, user);
    }

    @GetMapping("/payments")
    List<PaymentResponse> payments(@PathVariable Long groupId, @AuthenticationPrincipal CurrentUser user) {
        return service.payments(groupId, user).stream().map(PaymentResponse::from).toList();
    }

    @PostMapping("/payments")
    @ResponseStatus(HttpStatus.CREATED)
    PaymentResponse pay(@PathVariable Long groupId, @Valid @RequestBody PaymentRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return PaymentResponse.from(service.pay(groupId, request.fromId(), request.toId(), request.amountCents(),
                request.paidOn(), user));
    }

    @DeleteMapping("/payments/{paymentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deletePayment(@PathVariable Long groupId, @PathVariable Long paymentId,
            @AuthenticationPrincipal CurrentUser user) {
        service.deletePayment(groupId, paymentId, user);
    }
}
