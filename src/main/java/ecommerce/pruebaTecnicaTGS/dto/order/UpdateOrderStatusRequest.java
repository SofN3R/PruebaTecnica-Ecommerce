package ecommerce.pruebaTecnicaTGS.dto.order;

import ecommerce.pruebaTecnicaTGS.model.OrderStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateOrderStatusRequest(@NotNull OrderStatus status) {
}
