package ecommerce.pruebaTecnicaTGS.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "inventory")
public class Inventory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_variant", nullable = false, unique = true)
    private Variant variant;

    @Column(nullable = false)
    private Integer stock;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    protected Inventory() {
    }

    public Inventory(Variant variant, Integer stock) {
        this.variant = variant;
        this.stock = stock;
        variant.setInventory(this);
    }

    public Long getId() {
        return id;
    }

    public Integer getStock() {
        return stock;
    }

    public Variant getVariant() {
        return variant;
    }

    public void setStock(Integer stock) {
        this.stock = stock;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
