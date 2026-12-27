package tech.arthurhenrique.pixcheckout.charge;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

interface ChargeRepository extends JpaRepository<Charge, UUID> {
    java.util.Optional<Charge> findByTxid(String txid);
    List<Charge> findAllByOrderByCreatedAtDesc();
}

@Service
class ChargeService {

    private final ChargeRepository repository;

    ChargeService(ChargeRepository repository) {
        this.repository = repository;
    }

    @Transactional
    Charge create(String pixKey, String receiverName, String receiverCity,
                  String description, long amountCents) {
        String txid = UUID.randomUUID().toString().replace("-", "").substring(0, 25);
        String name = BrCode.normalize(receiverName);
        String city = BrCode.normalize(receiverCity);
        String payload = BrCode.payload(pixKey, description, amountCents, name, city, txid);
        Charge charge = new Charge(UUID.randomUUID(), txid, pixKey,
                name.length() > 25 ? name.substring(0, 25) : name,
                city.length() > 15 ? city.substring(0, 15) : city,
                description, amountCents, payload, Instant.now());
        return repository.save(charge);
    }

    @Transactional(readOnly = true)
    Charge get(UUID id) {
        return repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Cobrança não encontrada"));
    }

    @Transactional(readOnly = true)
    List<Charge> list() {
        return repository.findAllByOrderByCreatedAtDesc();
    }

    /**
     * Confirmação de pagamento via webhook (simulado).
     * Idempotente: PSPs reenviam webhooks, então repetir a confirmação
     * da mesma cobrança devolve o estado atual sem duplicar nada.
     */
    @Transactional
    Charge confirmPayment(String txid, String endToEndId) {
        Charge charge = repository.findByTxid(txid).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Cobrança não encontrada"));
        charge.markPaid(endToEndId, Instant.now());
        return repository.save(charge);
    }
}
