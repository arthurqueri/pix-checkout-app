package tech.arthurhenrique.pixcheckout.charge;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@CrossOrigin(origins = "http://localhost:4200")
class ChargeController {

    record CreateChargeRequest(
            @NotBlank @Size(max = 77) String pixKey,
            @NotBlank @Size(max = 50) String receiverName,
            @NotBlank @Size(max = 30) String receiverCity,
            @Size(max = 72) String description,
            @Positive long amountCents) {
    }

    record WebhookRequest(@NotBlank String txid, @NotBlank @Size(max = 32) String endToEndId) {
    }

    record ChargeResponse(UUID id, String txid, String pixKey, String receiverName,
                          String receiverCity, String description, long amountCents,
                          String payload, String status, String endToEndId,
                          Instant createdAt, Instant paidAt) {
        static ChargeResponse of(Charge c) {
            return new ChargeResponse(c.getId(), c.getTxid(), c.getPixKey(), c.getReceiverName(),
                    c.getReceiverCity(), c.getDescription(), c.getAmountCents(), c.getPayload(),
                    c.getStatus().name(), c.getEndToEndId(), c.getCreatedAt(), c.getPaidAt());
        }
    }

    private final ChargeService service;

    ChargeController(ChargeService service) {
        this.service = service;
    }

    @PostMapping("/api/charges")
    @ResponseStatus(HttpStatus.CREATED)
    ChargeResponse create(@Valid @RequestBody CreateChargeRequest request) {
        return ChargeResponse.of(service.create(request.pixKey(), request.receiverName(),
                request.receiverCity(), request.description(), request.amountCents()));
    }

    @GetMapping("/api/charges/{id}")
    ChargeResponse get(@PathVariable UUID id) {
        return ChargeResponse.of(service.get(id));
    }

    @GetMapping("/api/charges")
    List<ChargeResponse> list() {
        return service.list().stream().map(ChargeResponse::of).toList();
    }

    /** Webhook simulado do PSP: confirma o pagamento de uma cobrança pelo txid. */
    @PostMapping("/api/webhooks/pix")
    ChargeResponse webhook(@Valid @RequestBody WebhookRequest request) {
        return ChargeResponse.of(service.confirmPayment(request.txid(), request.endToEndId()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validation(MethodArgumentNotValidException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Dados inválidos");
        Map<String, String> errors = new java.util.HashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(e -> errors.put(e.getField(), e.getDefaultMessage()));
        problem.setProperty("errors", errors);
        return problem;
    }
}
