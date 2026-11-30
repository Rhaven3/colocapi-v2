package fr.coloc.api.receipt;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class ReceiptService {

    /** Même format que {@code Date.prototype.toISOString()} utilisé par la v1. */
    private static final DateTimeFormatter ISO_MILLIS =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);

    private final ReceiptRepository repository;
    private final Clock clock;

    public ReceiptService(ReceiptRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    public List<Receipt> findAll() {
        return repository.findAll();
    }

    /** Enregistre un ticket ; la date est renseignée avec l'instant courant si absente. */
    public List<Receipt> create(Receipt receipt) {
        Receipt toSave = receipt.date() == null || receipt.date().isBlank()
                ? receipt.withDate(now())
                : receipt;
        return repository.save(toSave);
    }

    public List<Receipt> recordPurchase(String productId, int roommateId, BigDecimal price) {
        return repository.save(new Receipt(productId, roommateId, price, now()));
    }

    private String now() {
        return ISO_MILLIS.format(clock.instant());
    }
}
