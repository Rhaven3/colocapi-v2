package fr.coloc.api.features.receipt;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import fr.coloc.api.common.error.NotFoundException;
import fr.coloc.api.common.web.PageResponse;
import fr.coloc.api.features.receipt.models.Receipt;
import fr.coloc.api.features.receipt.models.ReceiptEntity;
import fr.coloc.api.features.receipt.models.UpdateReceiptRequest;
import fr.coloc.api.features.roommate.RoommateService;
import fr.coloc.api.features.roommate.models.RoommateEntity;
import jakarta.persistence.criteria.Predicate;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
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
    private final RoommateService roommateService;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public ReceiptService(
            ReceiptRepository repository,
            RoommateService roommateService,
            ApplicationEventPublisher events,
            Clock clock) {
        this.repository = repository;
        this.roommateService = roommateService;
        this.events = events;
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
        return Receipt.from(getReceipt(id));
    }

    /**
     * Corrige un achat (JSON Merge Patch : seuls les champs présents sont modifiés). Un changement d'acheteur est
     * répercuté sur le lot encore en stock ({@link ReceiptBuyerChangedEvent}).
     *
     * @throws fr.coloc.api.common.error.UnknownReferenceException si le colocataire n'existe pas (422)
     */
    @Transactional
    public Receipt update(UUID id, UpdateReceiptRequest request) {
        ReceiptEntity receipt = getReceipt(id);
        Integer priceCents = request.getPriceCents();
        if (priceCents != null) {
            receipt.changePrice(priceCents);
        }
        Integer roommateId = request.getRoommateId();
        if (roommateId != null) {
            receipt.changeRoommate(roommateService.getReference(roommateId));
            events.publishEvent(new ReceiptBuyerChangedEvent(receipt.getProductId(), roommateId));
        }
        return Receipt.from(receipt);
    }

    /** Annule un achat : le ticket est supprimé, avec son lot s'il est encore en stock ({@link ReceiptCancelledEvent}). */
    @Transactional
    public void delete(UUID id) {
        ReceiptEntity receipt = getReceipt(id);
        events.publishEvent(new ReceiptCancelledEvent(receipt.getProductId()));
        repository.delete(receipt);
    }

    /** Prix des tickets demandés, par identifiant ; un ticket inexistant est absent du résultat. */
    public Map<UUID, Integer> priceCentsByIds(Collection<UUID> ids) {
        return repository.findAllById(ids).stream()
                .collect(Collectors.toMap(ReceiptEntity::getId, ReceiptEntity::getPriceCents));
    }

    /**
     * Enregistre le ticket d'un achat (appelé uniquement lors de la création d'un produit).
     *
     * @param buyer {@code null} si l'achat n'est assigné à personne
     */
    @Transactional
    public UUID recordPurchase(UUID productId, @Nullable RoommateEntity buyer, int priceCents, Instant purchasedAt) {
        ReceiptEntity receipt = new ReceiptEntity(UUID.randomUUID(), productId, buyer, priceCents, purchasedAt);
        repository.save(receipt);
        return receipt.getId();
    }

    private ReceiptEntity getReceipt(UUID id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Ticket " + id + " introuvable"));
    }

    private Instant startOf(LocalDate date) {
        return date.atStartOfDay(clock.getZone()).toInstant();
    }
}
