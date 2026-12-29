package fr.coloc.api.features.product.models;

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

/** Lot de produit en stock. Un lot épuisé est supprimé. */
@Entity
@Table(name = "product")
public class ProductEntity extends AssignedIdEntity<UUID> {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private ProductCategoryEntity category;

    private int quantity;

    /** {@code null} si l'achat n'est assigné à personne, ou si l'acheteur a quitté la coloc. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "buyer_id")
    private @Nullable RoommateEntity buyer;

    private Instant purchasedAt;
    private @Nullable UUID receiptId;

    protected ProductEntity() {}

    public ProductEntity(
            UUID id,
            ProductCategoryEntity category,
            int quantity,
            @Nullable RoommateEntity buyer,
            Instant purchasedAt,
            @Nullable UUID receiptId) {
        this.id = id;
        this.category = category;
        this.quantity = quantity;
        this.buyer = buyer;
        this.purchasedAt = purchasedAt;
        this.receiptId = receiptId;
    }

    /**
     * Retire jusqu'à {@code requested} unités du lot.
     *
     * @return la quantité réellement retirée
     */
    public int take(int requested) {
        int taken = Math.min(quantity, requested);
        quantity -= taken;
        return taken;
    }

    /** Correction : le lot appartient à une autre catégorie. */
    public void moveTo(ProductCategoryEntity category) {
        this.category = category;
    }

    /** Correction de l'acheteur, reprise du ticket de l'achat. */
    public void changeBuyer(RoommateEntity buyer) {
        this.buyer = buyer;
    }

    /** Correction de la quantité restante (au moins 1 : un lot vide se supprime). */
    public void changeQuantity(int quantity) {
        this.quantity = quantity;
    }

    public boolean isEmpty() {
        return quantity == 0;
    }

    @Override
    public UUID getId() {
        return id;
    }

    public ProductCategoryEntity getCategory() {
        return category;
    }

    public int getQuantity() {
        return quantity;
    }

    public @Nullable RoommateEntity getBuyer() {
        return buyer;
    }

    public Instant getPurchasedAt() {
        return purchasedAt;
    }

    public @Nullable UUID getReceiptId() {
        return receiptId;
    }
}
