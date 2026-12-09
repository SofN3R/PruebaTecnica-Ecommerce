package ecommerce.pruebaTecnicaTGS.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "order_discount")
public class OrderDiscount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_order", nullable = false, unique = true)
    private CustomerOrder order;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", nullable = false, length = 30)
    private DiscountType discountType;

    @Column(name = "discount_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal discountPercentage;

    @Column(name = "discount_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal discountAmount;

    @Column(name = "random_order_discount", nullable = false)
    private boolean randomOrderDiscount;

    @Column(name = "additional_discount", nullable = false)
    private boolean additionalDiscount;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected OrderDiscount() {
    }

    public OrderDiscount(
            CustomerOrder order,
            DiscountType discountType,
            BigDecimal discountPercentage,
            BigDecimal discountAmount,
            boolean randomOrderDiscount,
            boolean additionalDiscount
    ) {
        this.order = order;
        this.discountType = discountType;
        this.discountPercentage = discountPercentage;
        this.discountAmount = discountAmount;
        this.randomOrderDiscount = randomOrderDiscount;
        this.additionalDiscount = additionalDiscount;
    }

    public void update(
            DiscountType discountType,
            BigDecimal discountPercentage,
            BigDecimal discountAmount,
            boolean randomOrderDiscount,
            boolean additionalDiscount
    ) {
        this.discountType = discountType;
        this.discountPercentage = discountPercentage;
        this.discountAmount = discountAmount;
        this.randomOrderDiscount = randomOrderDiscount;
        this.additionalDiscount = additionalDiscount;
    }

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    public Long getId() { return id; }
    public CustomerOrder getOrder() { return order; }
    public DiscountType getDiscountType() { return discountType; }
    public BigDecimal getDiscountPercentage() { return discountPercentage; }
    public BigDecimal getDiscountAmount() { return discountAmount; }
    public boolean isRandomOrderDiscount() { return randomOrderDiscount; }
    public boolean isAdditionalDiscount() { return additionalDiscount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
