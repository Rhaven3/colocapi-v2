package fr.coloc.api.features.product.models;

import fr.coloc.api.common.persistence.AssignedIdEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "product_category")
public class ProductCategoryEntity extends AssignedIdEntity<Integer> {

    @Id
    private Integer id;

    private String name;
    private String unit;
    private int threshold;

    protected ProductCategoryEntity() {}

    public ProductCategoryEntity(int id, String name, String unit, int threshold) {
        this.id = id;
        this.name = name;
        this.unit = unit;
        this.threshold = threshold;
    }

    public boolean isLowStock(long stock) {
        return stock < threshold;
    }

    public void rename(String name) {
        this.name = name;
    }

    public void changeUnit(String unit) {
        this.unit = unit;
    }

    public void changeThreshold(int threshold) {
        this.threshold = threshold;
    }

    @Override
    public Integer getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getUnit() {
        return unit;
    }

    public int getThreshold() {
        return threshold;
    }
}
