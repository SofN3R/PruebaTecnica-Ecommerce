package ecommerce.pruebaTecnicaTGS.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "order_item")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_order", nullable = false)
    private CustomerOrder order;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_variant", nullable = false)
    private Variant variant;

    @Column(nullable = false)
    private Integer quantity;

    @Column(name = "unit_price_at_purchase", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPriceAtPurchase;

    protected OrderItem() {
    }

    public OrderItem(CustomerOrder order, Variant variant, Integer quantity, BigDecimal unitPriceAtPurchase) {
        this.order = order;
        this.variant = variant;
        this.quantity = quantity;
        this.unitPriceAtPurchase = unitPriceAtPurchase;
    }

    public void updateQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public Long getId() { return id; }
    public CustomerOrder getOrder() { return order; }
    public Variant getVariant() { return variant; }
    public Integer getQuantity() { return quantity; }
    public BigDecimal getUnitPriceAtPurchase() { return unitPriceAtPurchase; }
}
