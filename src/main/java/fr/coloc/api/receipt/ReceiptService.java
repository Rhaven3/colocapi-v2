package fr.coloc.api.receipt;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import fr.coloc.api.common.error.NotFoundException;
import fr.coloc.api.common.web.PageResponse;
import org.springframework.stereotype.Service;

@Service
public class ReceiptService {

    private final ReceiptRepository repository;
    private final Clock clock;

    public ReceiptService(ReceiptRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /**
     * Recherche paginée, du plus récent au plus ancien.
     *
     * @param roommateId filtre optionnel sur l'acheteur
     * @param from       date de début incluse (fuseau de l'application), optionnelle
     * @param to         date de fin incluse (fuseau de l'application), optionnelle
     */
    public PageResponse<Receipt> search(Integer roommateId, LocalDate from, LocalDate to, int page, int size) {
        Instant start = from == null ? Instant.MIN : from.atStartOfDay(clock.getZone()).toInstant();
        Instant end = to == null ? Instant.MAX : to.plusDays(1).atStartOfDay(clock.getZone()).toInstant();

        List<Receipt> matching = repository.findAll().stream()
                .filter(r -> roommateId == null || r.roommateId() == roommateId)
                .filter(r -> !r.purchasedAt().isBefore(start) && r.purchasedAt().isBefore(end))
                .sorted(Comparator.comparing(Receipt::purchasedAt).reversed())
                .toList();
        return PageResponse.of(matching, page, size);
    }

    public Receipt findById(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Ticket " + id + " introuvable"));
    }

    /** Enregistre le ticket d'un achat (appelé uniquement lors de la création d'un produit). */
    public Receipt recordPurchase(UUID productId, int roommateId, int priceCents, Instant purchasedAt) {
        Receipt receipt = new Receipt(UUID.randomUUID(), productId, roommateId, priceCents, purchasedAt);
        repository.save(receipt);
        return receipt;
    }
}
