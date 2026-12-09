package ecommerce.pruebaTecnicaTGS.service;

import ecommerce.pruebaTecnicaTGS.dto.order.CreateOrderRequest;
import ecommerce.pruebaTecnicaTGS.dto.order.OrderDiscountResponse;
import ecommerce.pruebaTecnicaTGS.dto.order.OrderItemRequest;
import ecommerce.pruebaTecnicaTGS.dto.order.OrderItemResponse;
import ecommerce.pruebaTecnicaTGS.dto.order.OrderResponse;
import ecommerce.pruebaTecnicaTGS.dto.order.UpdateOrderRequest;
import ecommerce.pruebaTecnicaTGS.model.CustomerOrder;
import ecommerce.pruebaTecnicaTGS.model.DiscountType;
import ecommerce.pruebaTecnicaTGS.model.Inventory;
import ecommerce.pruebaTecnicaTGS.model.OrderDiscount;
import ecommerce.pruebaTecnicaTGS.model.OrderItem;
import ecommerce.pruebaTecnicaTGS.model.OrderStatus;
import ecommerce.pruebaTecnicaTGS.model.User;
import ecommerce.pruebaTecnicaTGS.model.UserRole;
import ecommerce.pruebaTecnicaTGS.model.UserStatus;
import ecommerce.pruebaTecnicaTGS.model.Variant;
import ecommerce.pruebaTecnicaTGS.repository.CustomerOrderRepository;
import ecommerce.pruebaTecnicaTGS.repository.CustomerRepository;
import ecommerce.pruebaTecnicaTGS.repository.InventoryRepository;
import ecommerce.pruebaTecnicaTGS.repository.OrderDiscountRepository;
import ecommerce.pruebaTecnicaTGS.repository.OrderItemRepository;
import ecommerce.pruebaTecnicaTGS.repository.UserRepository;
import ecommerce.pruebaTecnicaTGS.repository.VariantRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class OrderService {

    private static final BigDecimal ZERO = new BigDecimal("0.00");
    private static final BigDecimal FIVE_PERCENT = new BigDecimal("5.00");
    private static final BigDecimal TEN_PERCENT = new BigDecimal("10.00");
    private static final BigDecimal FIFTY_PERCENT = new BigDecimal("50.00");
    private static final int RANDOM_ORDER_ITEM_COUNT = 4;

    private final CustomerOrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderDiscountRepository discountRepository;
    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final VariantRepository variantRepository;
    private final InventoryRepository inventoryRepository;
    private final Set<DayOfWeek> timeWindowDays;
    private final LocalTime timeWindowStart;
    private final LocalTime timeWindowEnd;
    private final ZoneId businessZone;
    private final Clock clock;

    public OrderService(
            CustomerOrderRepository orderRepository,
            OrderItemRepository orderItemRepository,
            OrderDiscountRepository discountRepository,
            UserRepository userRepository,
            CustomerRepository customerRepository,
            VariantRepository variantRepository,
            InventoryRepository inventoryRepository,
            @Value("${app.discounts.days:TUESDAY,THURSDAY}") String timeWindowDays,
            @Value("${app.discounts.start-time:18:00}") String timeWindowStart,
            @Value("${app.discounts.end-time:21:00}") String timeWindowEnd,
            @Value("${app.discounts.zone:America/Bogota}") String businessZone,
            Clock clock
    ) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.discountRepository = discountRepository;
        this.userRepository = userRepository;
        this.customerRepository = customerRepository;
        this.variantRepository = variantRepository;
        this.inventoryRepository = inventoryRepository;
        this.timeWindowDays = parseDays(timeWindowDays);
        this.timeWindowStart = LocalTime.parse(timeWindowStart.trim());
        this.timeWindowEnd = LocalTime.parse(timeWindowEnd.trim());
        this.businessZone = ZoneId.of(businessZone.trim());
        this.clock = clock;
        if (this.timeWindowDays.isEmpty()) {
            throw new IllegalArgumentException("Debe configurarse al menos un día para la ventana de descuentos.");
        }
        if (!this.timeWindowStart.isBefore(this.timeWindowEnd)) {
            throw new IllegalArgumentException("La hora final debe ser posterior a la hora inicial.");
        }
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> findAll(Long userId, OrderStatus status) {
        return orderRepository.search(userId, status).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse findById(Long id) {
        return toResponse(getDetailedOrder(id));
    }

    public OrderResponse create(CreateOrderRequest request) {
        User user = getPurchasingCustomer(request.userId());
        List<OrderItemRequest> orderItems = resolveOrderItems(request);
        validateUniqueVariants(orderItems);
        List<Long> variantIds = orderItems.stream().map(OrderItemRequest::variantId).sorted().toList();
        Map<Long, Inventory> inventories = lockInventories(variantIds);
        validateStock(orderItems, inventories);

        LocalDateTime createdAt = now();
        BigDecimal subtotal = subtotalForNewItems(orderItems, inventories);
        BigDecimal shippingCost = request.shippingCost().setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(shippingCost).setScale(2, RoundingMode.HALF_UP);
        String orderNumber = "ORD-" + UUID.randomUUID().toString().replace("-", "")
                .substring(0, 12).toUpperCase(Locale.ROOT);

        CustomerOrder order = new CustomerOrder(
                orderNumber, createdAt, user, request.randomOrder(), subtotal, total, shippingCost, total
        );
        orderRepository.saveAndFlush(order);

        List<OrderItem> items = new ArrayList<>();
        for (OrderItemRequest itemRequest : orderItems) {
            Inventory inventory = inventories.get(itemRequest.variantId());
            inventory.setStock(inventory.getStock() - itemRequest.quantity());
            Variant variant = inventory.getVariant();
            items.add(new OrderItem(order, variant, itemRequest.quantity(), variant.getProduct().getPrice()));
        }
        orderItemRepository.saveAllAndFlush(items);

        BigDecimal discountAmount = updateDiscount(order, total);
        order.updateAmounts(subtotal, total, shippingCost, total.subtract(discountAmount));
        orderRepository.flush();
        return toResponse(getDetailedOrder(order.getId()));
    }

    public OrderResponse update(Long id, UpdateOrderRequest request) {
        CustomerOrder order = getOrderForUpdate(id);
        requirePending(order);
        validateUniqueVariants(request.items());

        List<OrderItem> existingItems = orderItemRepository.findByOrder_IdOrderByIdAsc(id);
        Map<Long, OrderItem> existingByVariant = new HashMap<>();
        existingItems.forEach(item -> existingByVariant.put(item.getVariant().getId(), item));

        Set<Long> variantIdSet = new HashSet<>(existingByVariant.keySet());
        request.items().forEach(item -> variantIdSet.add(item.variantId()));
        List<Long> variantIds = variantIdSet.stream().sorted().toList();
        Map<Long, Inventory> inventories = lockInventories(variantIds);

        Map<Long, Integer> requestedQuantity = new HashMap<>();
        request.items().forEach(item -> requestedQuantity.put(item.variantId(), item.quantity()));
        for (Long variantId : variantIds) {
            int previous = existingByVariant.containsKey(variantId)
                    ? existingByVariant.get(variantId).getQuantity() : 0;
            int next = requestedQuantity.getOrDefault(variantId, 0);
            int delta = next - previous;
            Inventory inventory = inventories.get(variantId);
            if (inventory == null) {
                throw missingInventory(variantId);
            }
            if (delta > inventory.getStock()) {
                throw insufficientStock(variantId, inventory.getStock());
            }
            inventory.setStock(inventory.getStock() - delta);
        }

        for (OrderItem oldItem : existingItems) {
            Integer nextQuantity = requestedQuantity.get(oldItem.getVariant().getId());
            if (nextQuantity == null) {
                orderItemRepository.delete(oldItem);
            } else {
                oldItem.updateQuantity(nextQuantity);
            }
        }

        List<OrderItem> addedItems = request.items().stream()
                .filter(item -> !existingByVariant.containsKey(item.variantId()))
                .map(item -> {
                    Variant variant = inventories.get(item.variantId()).getVariant();
                    return new OrderItem(order, variant, item.quantity(), variant.getProduct().getPrice());
                })
                .toList();
        orderItemRepository.saveAll(addedItems);
        orderItemRepository.flush();

        List<OrderItem> currentItems = orderItemRepository.findByOrder_IdOrderByIdAsc(id);
        BigDecimal subtotal = subtotalForExistingItems(currentItems);
        BigDecimal shippingCost = request.shippingCost().setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(shippingCost).setScale(2, RoundingMode.HALF_UP);
        order.updateRandomOrder(request.randomOrder());
        BigDecimal discountAmount = updateDiscount(order, total);
        order.updateAmounts(subtotal, total, shippingCost, total.subtract(discountAmount));
        orderRepository.flush();
        return toResponse(getDetailedOrder(order.getId()));
    }

    public OrderResponse updateStatus(Long id, OrderStatus newStatus) {
        CustomerOrder order = getOrderForUpdate(id);
        if (order.getStatus() == newStatus) {
            return toResponse(getDetailedOrder(id));
        }
        if (order.getStatus() != OrderStatus.PENDING
                || (newStatus != OrderStatus.COMPLETED && newStatus != OrderStatus.CANCELLED)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Solo se puede cambiar una orden pendiente a completada o cancelada."
            );
        }

        if (newStatus == OrderStatus.CANCELLED) {
            restoreInventory(id);
        }
        order.updateStatus(newStatus);
        orderRepository.flush();
        if (newStatus == OrderStatus.COMPLETED) {
            refreshFrequentCustomerFlag(order.getUser().getId(), now());
        }
        return toResponse(getDetailedOrder(id));
    }

    public void delete(Long id) {
        CustomerOrder order = getOrderForUpdate(id);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            return;
        }
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Una orden completada no se puede eliminar ni cancelar."
            );
        }
        restoreInventory(id);
        order.updateStatus(OrderStatus.CANCELLED);
        orderRepository.flush();
    }

    private void restoreInventory(Long orderId) {
        List<OrderItem> items = orderItemRepository.findByOrder_IdOrderByIdAsc(orderId);
        List<Long> variantIds = items.stream().map(item -> item.getVariant().getId()).distinct().sorted().toList();
        Map<Long, Inventory> inventories = lockInventories(variantIds);
        for (OrderItem item : items) {
            Inventory inventory = inventories.get(item.getVariant().getId());
            if (inventory == null) {
                throw missingInventory(item.getVariant().getId());
            }
            inventory.setStock(Math.addExact(inventory.getStock(), item.getQuantity()));
        }
    }

    private BigDecimal updateDiscount(CustomerOrder order, BigDecimal orderTotal) {
        boolean inTimeWindow = isWithinTimeWindow(order.getCreateDate());
        boolean randomDiscount = inTimeWindow && order.isRandomOrder();
        Long userId = order.getUser().getId();
        boolean frequentCustomer = hasFrequentOrders(userId, order.getCreateDate());
        refreshFrequentCustomerFlag(userId, now());

        BigDecimal percentage = BigDecimal.ZERO;
        DiscountType type = null;
        if (randomDiscount) {
            percentage = FIFTY_PERCENT;
            type = DiscountType.RANDOM_ORDER;
        } else if (inTimeWindow) {
            percentage = TEN_PERCENT;
            type = DiscountType.TIME_WINDOW;
        }
        if (frequentCustomer) {
            percentage = percentage.add(FIVE_PERCENT);
            if (type == null) {
                type = DiscountType.FREQUENT_CUSTOMER;
            }
        }

        BigDecimal amount = orderTotal.multiply(percentage)
                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        var existing = discountRepository.findByOrder_Id(order.getId());
        if (percentage.signum() == 0) {
            existing.ifPresent(discount -> {
                order.setDiscount(null);
                discountRepository.delete(discount);
            });
            return ZERO;
        }

        OrderDiscount discount;
        if (existing.isPresent()) {
            discount = existing.get();
            discount.update(type, percentage, amount, randomDiscount, frequentCustomer);
        } else {
            discount = new OrderDiscount(order, type, percentage, amount, randomDiscount, frequentCustomer);
        }
        discountRepository.saveAndFlush(discount);
        order.setDiscount(discount);
        return amount;
    }

    private boolean hasFrequentOrders(Long userId, LocalDateTime referenceTime) {
        LocalDateTime threeMonthsAgo = referenceTime.minusMonths(3);
        return orderRepository.countByUser_IdAndStatusAndCreateDateGreaterThanEqualAndCreateDateLessThanEqual(
                userId, OrderStatus.COMPLETED, threeMonthsAgo, referenceTime
        ) >= 5;
    }

    private void refreshFrequentCustomerFlag(Long userId, LocalDateTime referenceTime) {
        boolean frequent = hasFrequentOrders(userId, referenceTime);
        customerRepository.findByUser_Id(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT, "El usuario de la orden no tiene un perfil de cliente."
                ))
                .refreshFrequentCustomer(frequent);
    }

    private boolean isWithinTimeWindow(LocalDateTime dateTime) {
        ZonedDateTime localDateTime = dateTime.atZone(businessZone);
        LocalTime localTime = localDateTime.toLocalTime();
        return timeWindowDays.contains(localDateTime.getDayOfWeek())
                && !localTime.isBefore(timeWindowStart)
                && localTime.isBefore(timeWindowEnd);
    }

    private BigDecimal subtotalForNewItems(List<OrderItemRequest> items, Map<Long, Inventory> inventories) {
        BigDecimal subtotal = BigDecimal.ZERO;
        for (OrderItemRequest item : items) {
            BigDecimal unitPrice = inventories.get(item.variantId()).getVariant().getProduct().getPrice();
            subtotal = subtotal.add(unitPrice.multiply(BigDecimal.valueOf(item.quantity())));
        }
        return subtotal.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal subtotalForExistingItems(List<OrderItem> items) {
        return items.stream()
                .map(item -> item.getUnitPriceAtPurchase().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private Map<Long, Inventory> lockInventories(List<Long> variantIds) {
        if (variantIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Inventory> inventories = new HashMap<>();
        inventoryRepository.findByVariantIdsForUpdate(variantIds)
                .forEach(inventory -> inventories.put(inventory.getVariant().getId(), inventory));
        for (Long variantId : variantIds) {
            if (!inventories.containsKey(variantId)) {
                if (!variantRepository.existsById(variantId)) {
                    throw new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "No se encontró la variante con id " + variantId
                    );
                }
                throw missingInventory(variantId);
            }
        }
        return inventories;
    }

    private void validateStock(List<OrderItemRequest> items, Map<Long, Inventory> inventories) {
        for (OrderItemRequest item : items) {
            Inventory inventory = inventories.get(item.variantId());
            if (inventory.getStock() < item.quantity()) {
                throw insufficientStock(item.variantId(), inventory.getStock());
            }
        }
    }

    private void validateUniqueVariants(List<OrderItemRequest> items) {
        Set<Long> variants = new HashSet<>();
        for (OrderItemRequest item : items) {
            if (!variants.add(item.variantId())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Una variante solo puede aparecer una vez en la lista de ítems; ajusta su cantidad."
                );
            }
        }
    }

    private List<OrderItemRequest> resolveOrderItems(CreateOrderRequest request) {
        if (request.randomOrder()) {
            if (request.items() != null && !request.items().isEmpty()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "No envíes ítems cuando randomOrder sea true; el servidor selecciona cuatro variantes."
                );
            }
            List<Long> randomVariantIds = inventoryRepository.findFourRandomAvailableVariantIdsForUpdate();
            if (randomVariantIds.size() < RANDOM_ORDER_ITEM_COUNT) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "No hay cuatro variantes diferentes con stock para generar el pedido aleatorio."
                );
            }
            return randomVariantIds.stream()
                    .limit(RANDOM_ORDER_ITEM_COUNT)
                    .map(variantId -> new OrderItemRequest(variantId, 1))
                    .toList();
        }

        if (request.items() == null || request.items().isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Debes enviar al menos un ítem cuando randomOrder sea false."
            );
        }
        return request.items();
    }

    private User getPurchasingCustomer(Long userId) {
        User user = userRepository.findDetailedById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró el usuario con id " + userId
                ));
        if (user.getRole() != UserRole.CUSTOMER || !customerRepository.existsByUser_Id(userId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Las órdenes solo pueden pertenecer a clientes.");
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El usuario está inactivo y no puede comprar.");
        }
        return user;
    }

    private CustomerOrder getOrderForUpdate(Long id) {
        return orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró la orden con id " + id
                ));
    }

    private CustomerOrder getDetailedOrder(Long id) {
        return orderRepository.findDetailedById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró la orden con id " + id
                ));
    }

    private void requirePending(CustomerOrder order) {
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Solo se pueden editar órdenes pendientes.");
        }
    }

    private ResponseStatusException insufficientStock(Long variantId, Integer available) {
        return new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Stock insuficiente para la variante " + variantId + ". Disponible: " + available
        );
    }

    private ResponseStatusException missingInventory(Long variantId) {
        return new ResponseStatusException(
                HttpStatus.CONFLICT, "La variante " + variantId + " no tiene un registro de inventario."
        );
    }

    private OrderResponse toResponse(CustomerOrder order) {
        OrderDiscount discount = order.getDiscount();
        OrderDiscountResponse discountResponse = discount == null ? null : new OrderDiscountResponse(
                discount.getId(), discount.getDiscountType(), discount.getDiscountPercentage(),
                discount.getDiscountAmount(), discount.isRandomOrderDiscount(),
                discount.isAdditionalDiscount(), discount.getCreatedAt()
        );
        List<OrderItemResponse> items = order.getItems().stream().map(item -> {
            Variant variant = item.getVariant();
            BigDecimal lineTotal = item.getUnitPriceAtPurchase()
                    .multiply(BigDecimal.valueOf(item.getQuantity())).setScale(2, RoundingMode.HALF_UP);
            return new OrderItemResponse(
                    item.getId(), variant.getId(), variant.getSku(), variant.getProduct().getName(),
                    item.getQuantity(), item.getUnitPriceAtPurchase(), lineTotal
            );
        }).toList();
        BigDecimal discountPercentage = discount == null ? ZERO : discount.getDiscountPercentage();
        BigDecimal discountAmount = discount == null ? ZERO : discount.getDiscountAmount();
        return new OrderResponse(
                order.getId(), order.getOrderNumber(), order.getCreateDate(), order.getStatus(),
                order.getUser().getId(), order.getUser().getFirstName() + " " + order.getUser().getLastName(),
                order.getSubtotal(), order.getTotal(), order.getShippingCost(), discountPercentage,
                discountAmount, order.getFinalAmount(), order.isRandomOrder(), discountResponse, items
        );
    }

    private Set<DayOfWeek> parseDays(String value) {
        if (value == null || value.isBlank()) {
            return Set.of();
        }
        EnumSet<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(day -> !day.isEmpty())
                .map(day -> DayOfWeek.valueOf(day.toUpperCase(Locale.ROOT)))
                .forEach(days::add);
        return Set.copyOf(days);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock.withZone(businessZone));
    }
}
