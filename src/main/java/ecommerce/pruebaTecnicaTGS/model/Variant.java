package ecommerce.pruebaTecnicaTGS.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "variant")
public class Variant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_product", nullable = false)
    private Product product;

    @Column(nullable = false, unique = true, length = 80)
    private String sku;

    @Column(name = "variant_type", length = 80)
    private String type;

    @Column(length = 80)
    private String color;

    @Column(length = 50)
    private String size;

    @OneToOne(mappedBy = "variant", fetch = FetchType.LAZY)
    private Inventory inventory;

    protected Variant() {
    }

    public Variant(Product product, String sku, String type, String color, String size) {
        this.product = product;
        this.sku = sku;
        this.type = type;
        this.color = color;
        this.size = size;
    }

    public Long getId() {
        return id;
    }

    public Product getProduct() {
        return product;
    }

    public String getSku() {
        return sku;
    }

    public String getType() {
        return type;
    }

    public String getColor() {
        return color;
    }

    public String getSize() {
        return size;
    }

    public void updateSku(String sku) {
        this.sku = sku;
    }

    public void updateAttributes(String type, String color, String size) {
        this.type = type;
        this.color = color;
        this.size = size;
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }
}
