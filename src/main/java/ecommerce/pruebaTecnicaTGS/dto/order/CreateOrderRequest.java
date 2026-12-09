package ecommerce.pruebaTecnicaTGS.dto.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.util.List;

public record CreateOrderRequest(
        @NotNull @Positive Long userId,
        @NotNull Boolean randomOrder,
        @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal shippingCost,
        @NotEmpty List<@NotNull @Valid OrderItemRequest> items
) {
}
