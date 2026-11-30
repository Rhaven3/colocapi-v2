package fr.coloc.api.features.receipt.models;

import java.time.Instant;
import java.util.UUID;

import fr.coloc.api.common.persistence.AssignedIdEntity;
import fr.coloc.api.features.roommate.models.RoommateEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "receipt")
public class ReceiptEntity extends AssignedIdEntity<UUID> {

    @Id
    private UUID id;
    /** Pas d'association : le lot peut avoir été consommé (et supprimé) depuis l'achat. */
    private UUID productId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "roommate_id")
    private RoommateEntity roommate;
    private int priceCents;
    private Instant purchasedAt;

    protected ReceiptEntity() {
    }

    public ReceiptEntity(UUID id, UUID productId, RoommateEntity roommate, int priceCents, Instant purchasedAt) {
        this.id = id;
        this.productId = productId;
        this.roommate = roommate;
        this.priceCents = priceCents;
        this.purchasedAt = purchasedAt;
    }

    @Override
    public UUID getId() {
        return id;
    }

    public UUID getProductId() {
        return productId;
    }

    public RoommateEntity getRoommate() {
        return roommate;
    }

    public int getPriceCents() {
        return priceCents;
    }

    public Instant getPurchasedAt() {
        return purchasedAt;
    }
}
