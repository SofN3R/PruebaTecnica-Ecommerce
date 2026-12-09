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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
public class CustomerOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_number", nullable = false, unique = true, length = 50)
    private String orderNumber;

    @Column(name = "create_date", nullable = false)
    private LocalDateTime createDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderStatus status;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(name = "final_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal finalAmount;

    @Column(name = "shipping_cost", nullable = false, precision = 12, scale = 2)
    private BigDecimal shippingCost;

    @Column(name = "random_order", nullable = false)
    private boolean randomOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_user", nullable = false)
    private User user;

    @OneToMany(mappedBy = "order", fetch = FetchType.LAZY)
    private List<OrderItem> items = new ArrayList<>();

    @OneToOne(mappedBy = "order", fetch = FetchType.LAZY)
    private OrderDiscount discount;

    protected CustomerOrder() {
    }

    public CustomerOrder(
            String orderNumber,
            LocalDateTime createDate,
            User user,
            boolean randomOrder,
            BigDecimal subtotal,
            BigDecimal total,
            BigDecimal shippingCost,
            BigDecimal finalAmount
    ) {
        this.orderNumber = orderNumber;
        this.createDate = createDate;
        this.user = user;
        this.randomOrder = randomOrder;
        this.status = OrderStatus.PENDING;
        updateAmounts(subtotal, total, shippingCost, finalAmount);
    }

    public void updateAmounts(BigDecimal subtotal, BigDecimal total, BigDecimal shippingCost, BigDecimal finalAmount) {
        this.subtotal = subtotal;
        this.total = total;
        this.shippingCost = shippingCost;
        this.finalAmount = finalAmount;
    }

    public void updateRandomOrder(boolean randomOrder) {
        this.randomOrder = randomOrder;
    }

    public void updateStatus(OrderStatus status) {
        this.status = status;
    }

    public void setDiscount(OrderDiscount discount) {
        this.discount = discount;
    }

    public Long getId() { return id; }
    public String getOrderNumber() { return orderNumber; }
    public LocalDateTime getCreateDate() { return createDate; }
    public OrderStatus getStatus() { return status; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getTotal() { return total; }
    public BigDecimal getFinalAmount() { return finalAmount; }
    public BigDecimal getShippingCost() { return shippingCost; }
    public boolean isRandomOrder() { return randomOrder; }
    public User getUser() { return user; }
    public List<OrderItem> getItems() { return items; }
    public OrderDiscount getDiscount() { return discount; }
}
