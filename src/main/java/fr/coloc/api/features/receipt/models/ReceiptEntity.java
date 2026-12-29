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
import org.jspecify.annotations.Nullable;

@Entity
@Table(name = "receipt")
public class ReceiptEntity extends AssignedIdEntity<UUID> {

    @Id
    private UUID id;
    /** Pas d'association : le lot peut avoir été consommé (et supprimé) depuis l'achat. */
    private UUID productId;

    /** {@code null} si l'achat n'est assigné à personne, ou si l'acheteur a quitté la coloc. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "roommate_id")
    private @Nullable RoommateEntity roommate;

    private int priceCents;
    private Instant purchasedAt;

    protected ReceiptEntity() {}

    public ReceiptEntity(
            UUID id, UUID productId, @Nullable RoommateEntity roommate, int priceCents, Instant purchasedAt) {
        this.id = id;
        this.productId = productId;
        this.roommate = roommate;
        this.priceCents = priceCents;
        this.purchasedAt = purchasedAt;
    }

    public void changePrice(int priceCents) {
        this.priceCents = priceCents;
    }

    public void changeRoommate(RoommateEntity roommate) {
        this.roommate = roommate;
    }

    @Override
    public UUID getId() {
        return id;
    }

    public UUID getProductId() {
        return productId;
    }

    public @Nullable RoommateEntity getRoommate() {
        return roommate;
    }

    public int getPriceCents() {
        return priceCents;
    }

    public Instant getPurchasedAt() {
        return purchasedAt;
    }
}
