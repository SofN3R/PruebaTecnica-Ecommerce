package ecommerce.pruebaTecnicaTGS.controller;

import ecommerce.pruebaTecnicaTGS.dto.order.CreateOrderRequest;
import ecommerce.pruebaTecnicaTGS.dto.order.OrderResponse;
import ecommerce.pruebaTecnicaTGS.dto.order.UpdateOrderRequest;
import ecommerce.pruebaTecnicaTGS.dto.order.UpdateOrderStatusRequest;
import ecommerce.pruebaTecnicaTGS.model.OrderStatus;
import ecommerce.pruebaTecnicaTGS.model.UserRole;
import ecommerce.pruebaTecnicaTGS.security.AuthenticatedUserDetails;
import ecommerce.pruebaTecnicaTGS.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.List;
import java.util.Objects;

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @GetMapping
    public List<OrderResponse> findAll(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) OrderStatus status,
            @AuthenticationPrincipal AuthenticatedUserDetails authenticatedUser
    ) {
        Long effectiveUserId = authenticatedUser.getRole() == UserRole.CUSTOMER
                ? authenticatedUser.getUserId() : userId;
        return orderService.findAll(effectiveUserId, status);
    }

    @GetMapping("/{id}")
    public OrderResponse findById(
            @PathVariable Long id,
            @AuthenticationPrincipal AuthenticatedUserDetails authenticatedUser
    ) {
        OrderResponse order = orderService.findById(id);
        if (authenticatedUser.getRole() == UserRole.CUSTOMER
                && !Objects.equals(order.userId(), authenticatedUser.getUserId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró la orden con id " + id);
        }
        return order;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> create(
            @Valid @RequestBody CreateOrderRequest request,
            @AuthenticationPrincipal AuthenticatedUserDetails authenticatedUser
    ) {
        if (authenticatedUser.getRole() == UserRole.CUSTOMER
                && !Objects.equals(request.userId(), authenticatedUser.getUserId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Un cliente solo puede crear órdenes para su propia cuenta."
            );
        }
        OrderResponse created = orderService.create(request);
        return ResponseEntity.created(URI.create("/api/orders/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    public OrderResponse update(@PathVariable Long id, @Valid @RequestBody UpdateOrderRequest request) {
        return orderService.update(id, request);
    }

    @PutMapping("/{id}/status")
    public OrderResponse updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateOrderStatusRequest request
    ) {
        return orderService.updateStatus(id, request.status());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        orderService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
