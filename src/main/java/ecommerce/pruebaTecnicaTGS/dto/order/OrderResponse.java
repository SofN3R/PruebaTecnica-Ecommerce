package ecommerce.pruebaTecnicaTGS.dto.order;

import ecommerce.pruebaTecnicaTGS.model.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(
        Long id,
        String orderNumber,
        LocalDateTime createDate,
        OrderStatus status,
        Long userId,
        String customerName,
        BigDecimal subtotal,
        BigDecimal total,
        BigDecimal shippingCost,
        BigDecimal discountPercentage,
        BigDecimal discountAmount,
        BigDecimal finalAmount,
        boolean randomOrder,
        OrderDiscountResponse discount,
        List<OrderItemResponse> items
) {
}
