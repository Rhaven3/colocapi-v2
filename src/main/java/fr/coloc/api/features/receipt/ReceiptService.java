package fr.coloc.api.features.receipt;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import fr.coloc.api.common.error.NotFoundException;
import fr.coloc.api.common.web.PageResponse;
import fr.coloc.api.features.receipt.models.Receipt;
import fr.coloc.api.features.receipt.models.ReceiptEntity;
import fr.coloc.api.features.roommate.models.RoommateEntity;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ReceiptService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("purchasedAt"), Sort.Order.asc("id"));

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
        Specification<ReceiptEntity> filters = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (roommateId != null) {
                predicates.add(cb.equal(root.get("roommate").get("id"), roommateId));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("purchasedAt"), startOf(from)));
            }
            if (to != null) {
                predicates.add(cb.lessThan(root.get("purchasedAt"), startOf(to.plusDays(1))));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return PageResponse.of(repository
                .findAll(filters, PageRequest.of(page, size, NEWEST_FIRST))
                .map(Receipt::from));
    }

    public Receipt findById(UUID id) {
        return repository
                .findById(id)
                .map(Receipt::from)
                .orElseThrow(() -> new NotFoundException("Ticket " + id + " introuvable"));
    }

    /** Enregistre le ticket d'un achat (appelé uniquement lors de la création d'un produit). */
    @Transactional
    public UUID recordPurchase(UUID productId, RoommateEntity buyer, int priceCents, Instant purchasedAt) {
        ReceiptEntity receipt = new ReceiptEntity(UUID.randomUUID(), productId, buyer, priceCents, purchasedAt);
        repository.save(receipt);
        return receipt.getId();
    }

    private Instant startOf(LocalDate date) {
        return date.atStartOfDay(clock.getZone()).toInstant();
    }
}
