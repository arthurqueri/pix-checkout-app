package tech.arthurhenrique.pixcheckout.charge;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "charges")
class Charge {

    enum Status { PENDING, PAID }

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 35)
    private String txid;

    @Column(name = "pix_key", nullable = false, length = 77)
    private String pixKey;

    @Column(name = "receiver_name", nullable = false, length = 25)
    private String receiverName;

    @Column(name = "receiver_city", nullable = false, length = 15)
    private String receiverCity;

    @Column(length = 72)
    private String description;

    @Column(name = "amount_cents", nullable = false)
    private long amountCents;

    @Column(nullable = false)
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Column(name = "end_to_end_id", length = 32)
    private String endToEndId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    protected Charge() {
    }

    Charge(UUID id, String txid, String pixKey, String receiverName, String receiverCity,
           String description, long amountCents, String payload, Instant createdAt) {
        this.id = id;
        this.txid = txid;
        this.pixKey = pixKey;
        this.receiverName = receiverName;
        this.receiverCity = receiverCity;
        this.description = description;
        this.amountCents = amountCents;
        this.payload = payload;
        this.status = Status.PENDING;
        this.createdAt = createdAt;
    }

    /** Marca como paga. Retorna false se já estava paga (webhook repetido = no-op). */
    boolean markPaid(String endToEndId, Instant when) {
        if (status == Status.PAID) {
            return false;
        }
        this.status = Status.PAID;
        this.endToEndId = endToEndId;
        this.paidAt = when;
        return true;
    }

    UUID getId() { return id; }
    String getTxid() { return txid; }
    String getPixKey() { return pixKey; }
    String getReceiverName() { return receiverName; }
    String getReceiverCity() { return receiverCity; }
    String getDescription() { return description; }
    long getAmountCents() { return amountCents; }
    String getPayload() { return payload; }
    Status getStatus() { return status; }
    String getEndToEndId() { return endToEndId; }
    Instant getCreatedAt() { return createdAt; }
    Instant getPaidAt() { return paidAt; }
}
