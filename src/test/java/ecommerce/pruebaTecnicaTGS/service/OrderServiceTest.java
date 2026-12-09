package ecommerce.pruebaTecnicaTGS.service;

import ecommerce.pruebaTecnicaTGS.dto.order.CreateOrderRequest;
import ecommerce.pruebaTecnicaTGS.dto.order.OrderItemRequest;
import ecommerce.pruebaTecnicaTGS.dto.order.OrderResponse;
import ecommerce.pruebaTecnicaTGS.dto.order.UpdateOrderRequest;
import ecommerce.pruebaTecnicaTGS.model.Category;
import ecommerce.pruebaTecnicaTGS.model.Customer;
import ecommerce.pruebaTecnicaTGS.model.CustomerOrder;
import ecommerce.pruebaTecnicaTGS.model.DiscountType;
import ecommerce.pruebaTecnicaTGS.model.Inventory;
import ecommerce.pruebaTecnicaTGS.model.OrderItem;
import ecommerce.pruebaTecnicaTGS.model.OrderStatus;
import ecommerce.pruebaTecnicaTGS.model.Product;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    private static final Long USER_ID = 10L;
    private static final Long VARIANT_ID = 20L;
    private static final Long ORDER_ID = 30L;
    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");
    private static final BigDecimal UNIT_PRICE = new BigDecimal("2500.00");
    private static final BigDecimal SHIPPING = new BigDecimal("5000.00");

    @Mock
    private CustomerOrderRepository orderRepository;
    @Mock
    private OrderItemRepository orderItemRepository;
    @Mock
    private OrderDiscountRepository discountRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CustomerRepository customerRepository;
    @Mock
    private VariantRepository variantRepository;
    @Mock
    private InventoryRepository inventoryRepository;

    private OrderService orderService;
    private User user;
    private Customer customer;
    private Product product;
    private Variant variant;
    private Inventory inventory;
    private AtomicReference<CustomerOrder> savedOrder;
    private Clock testClock;

    @BeforeEach
    void setUp() {
        useClock(LocalDateTime.of(2026, 12, 8, 18, 30));
    }

    @Test
    void createInWindowAppliesTenPercentForNonRandomOrder() {
        prepareCreate(0, 10);

        OrderResponse result = orderService.create(request(false));

        assertEquals(OrderStatus.PENDING, result.status());
        assertEquals(new BigDecimal("5000.00"), result.subtotal());
        assertEquals(new BigDecimal("10000.00"), result.total());
        assertEquals(new BigDecimal("10.00"), result.discountPercentage());
        assertEquals(new BigDecimal("1000.00"), result.discountAmount());
        assertEquals(new BigDecimal("9000.00"), result.finalAmount());
        assertEquals(8, inventory.getStock());
        assertEquals(DiscountType.TIME_WINDOW, result.discount().discountType());
        verify(orderItemRepository).saveAllAndFlush(anyIterable());
        verify(discountRepository).saveAndFlush(any());
    }

    @Test
    void createInWindowAppliesFiftyPercentForRandomOrder() {
        useClock(LocalDateTime.of(2026, 12, 10, 20, 59, 59));
        prepareRandomCreate(0, 10);

        OrderResponse result = orderService.create(request(true));

        assertEquals(new BigDecimal("50.00"), result.discountPercentage());
        assertEquals(new BigDecimal("7500.00"), result.discountAmount());
        assertEquals(new BigDecimal("7500.00"), result.finalAmount());
        assertTrue(result.discount().randomOrderDiscount());
        assertFalse(result.discount().additionalDiscount());
    }

    @Test
    void createInWindowAddsFrequentCustomerDiscountToFiftyPercent() {
        prepareRandomCreate(5, 10);

        OrderResponse result = orderService.create(request(true));

        assertEquals(new BigDecimal("55.00"), result.discountPercentage());
        assertEquals(new BigDecimal("8250.00"), result.discountAmount());
        assertEquals(new BigDecimal("6750.00"), result.finalAmount());
        assertTrue(result.discount().additionalDiscount());
        assertTrue(customer.isFrequentCustomer());
    }

    @Test
    void createInWindowAddsFrequentCustomerDiscountToTenPercent() {
        prepareCreate(5, 10);

        OrderResponse result = orderService.create(request(false));

        assertEquals(new BigDecimal("15.00"), result.discountPercentage());
        assertEquals(new BigDecimal("1500.00"), result.discountAmount());
        assertEquals(new BigDecimal("8500.00"), result.finalAmount());
        assertEquals(DiscountType.TIME_WINDOW, result.discount().discountType());
        assertTrue(result.discount().additionalDiscount());
    }

    @Test
    void createOutsideWindowAppliesOnlyFrequentCustomerDiscount() {
        useClock(LocalDateTime.of(2026, 12, 9, 19, 0));
        prepareRandomCreate(5, 10);

        OrderResponse result = orderService.create(request(true));

        assertEquals(new BigDecimal("5.00"), result.discountPercentage());
        assertEquals(new BigDecimal("750.00"), result.discountAmount());
        assertEquals(new BigDecimal("14250.00"), result.finalAmount());
        assertEquals(DiscountType.FREQUENT_CUSTOMER, result.discount().discountType());
        assertFalse(result.discount().randomOrderDiscount());
    }

    @Test
    void createWithFourCompletedOrdersDoesNotSetFrequentCustomerFlag() {
        prepareCreate(4, 10);

        OrderResponse result = orderService.create(request(false));

        assertEquals(new BigDecimal("10.00"), result.discountPercentage());
        assertFalse(customer.isFrequentCustomer());
        assertFalse(result.discount().additionalDiscount());
    }

    @Test
    void createOutsideWindowWithoutFrequentCustomerHasNoDiscount() {
        useClock(LocalDateTime.of(2026, 12, 9, 19, 0));
        prepareCreate(0, 10);

        OrderResponse result = orderService.create(request(false));

        assertNull(result.discount());
        assertEquals(new BigDecimal("0.00"), result.discountPercentage());
        assertEquals(new BigDecimal("0.00"), result.discountAmount());
        assertEquals(new BigDecimal("10000.00"), result.finalAmount());
        verify(discountRepository, never()).saveAndFlush(any());
    }

    @ParameterizedTest
    @MethodSource("outsideWindowTimes")
    void createOutsideTheConfiguredDayOrHoursDoesNotApplyTimeDiscount(LocalDateTime dateTime) {
        useClock(dateTime);
        prepareCreate(0, 10);

        OrderResponse result = orderService.create(request(false));

        assertNull(result.discount());
        assertEquals(new BigDecimal("10000.00"), result.finalAmount());
    }

    static Stream<LocalDateTime> outsideWindowTimes() {
        return Stream.of(
                LocalDateTime.of(2026, 12, 8, 17, 59, 59),
                LocalDateTime.of(2026, 12, 8, 21, 0),
                LocalDateTime.of(2026, 12, 9, 19, 0)
        );
    }

    @Test
    void createAtTheStartOfTuesdayWindowAppliesDiscount() {
        useClock(LocalDateTime.of(2026, 12, 8, 18, 0));
        prepareCreate(0, 10);

        OrderResponse result = orderService.create(request(false));

        assertEquals(new BigDecimal("10.00"), result.discountPercentage());
    }

    @Test
    void createRejectsInsufficientStockWithoutSavingOrderOrChangingInventory() {
        prepareCustomer();
        product = product();
        variant = variant(product);
        inventory = new Inventory(variant, 1);
        when(inventoryRepository.findByVariantIdsForUpdate(List.of(VARIANT_ID)))
                .thenReturn(List.of(inventory));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> orderService.create(request(false))
        );

        assertEquals(HttpStatus.CONFLICT.value(), exception.getStatusCode().value());
        assertEquals(1, inventory.getStock());
        verify(orderRepository, never()).saveAndFlush(any(CustomerOrder.class));
        verify(orderItemRepository, never()).saveAllAndFlush(anyIterable());
    }

    @Test
    void createRejectsRepeatedVariantInItems() {
        prepareCustomer();
        CreateOrderRequest request = new CreateOrderRequest(
                USER_ID, false, SHIPPING,
                List.of(new OrderItemRequest(VARIANT_ID, 1), new OrderItemRequest(VARIANT_ID, 1))
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> orderService.create(request)
        );

        assertEquals(HttpStatus.BAD_REQUEST.value(), exception.getStatusCode().value());
        verify(inventoryRepository, never()).findByVariantIdsForUpdate(any());
        verify(orderRepository, never()).saveAndFlush(any(CustomerOrder.class));
    }

    @Test
    void createRandomOrderSelectsFourDistinctAvailableVariantsWithOneUnitEach() {
        prepareRandomCreate(0, 3);

        OrderResponse result = orderService.create(request(true));

        assertEquals(new BigDecimal("10000.00"), result.subtotal());
        assertEquals(new BigDecimal("15000.00"), result.total());
        assertEquals(new BigDecimal("7500.00"), result.finalAmount());
        verify(inventoryRepository).findFourRandomAvailableVariantIdsForUpdate();
        verify(orderItemRepository).saveAllAndFlush(org.mockito.ArgumentMatchers.argThat(items -> {
            List<OrderItem> savedItems = new java.util.ArrayList<>();
            items.forEach(savedItems::add);
            return savedItems.size() == 4
                    && savedItems.stream().allMatch(item -> item.getQuantity() == 1)
                    && savedItems.stream().map(item -> item.getVariant().getId()).distinct().count() == 4;
        }));
    }

    @Test
    void createRandomOrderRejectsManualItems() {
        prepareCustomer();
        CreateOrderRequest request = new CreateOrderRequest(
                USER_ID, true, SHIPPING, List.of(new OrderItemRequest(VARIANT_ID, 1))
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> orderService.create(request)
        );

        assertEquals(HttpStatus.BAD_REQUEST.value(), exception.getStatusCode().value());
        verify(inventoryRepository, never()).findFourRandomAvailableVariantIdsForUpdate();
    }

    @Test
    void createRandomOrderRequiresFourVariantsInStock() {
        prepareCustomer();
        when(inventoryRepository.findFourRandomAvailableVariantIdsForUpdate())
                .thenReturn(List.of(20L, 21L, 22L));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> orderService.create(request(true))
        );

        assertEquals(HttpStatus.CONFLICT.value(), exception.getStatusCode().value());
        verify(inventoryRepository, never()).findByVariantIdsForUpdate(any());
        verify(orderRepository, never()).saveAndFlush(any(CustomerOrder.class));
    }

    @Test
    void createNonRandomOrderRequiresAtLeastOneItem() {
        prepareCustomer();
        CreateOrderRequest request = new CreateOrderRequest(USER_ID, false, SHIPPING, null);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> orderService.create(request)
        );

        assertEquals(HttpStatus.BAD_REQUEST.value(), exception.getStatusCode().value());
        verify(inventoryRepository, never()).findByVariantIdsForUpdate(any());
    }

    @Test
    void createRejectsInactiveCustomer() {
        user = user(UserStatus.INACTIVE);
        when(userRepository.findDetailedById(USER_ID)).thenReturn(Optional.of(user));
        when(customerRepository.existsByUser_Id(USER_ID)).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> orderService.create(request(false))
        );

        assertEquals(HttpStatus.CONFLICT.value(), exception.getStatusCode().value());
        verify(inventoryRepository, never()).findByVariantIdsForUpdate(any());
    }

    @Test
    void updatePendingOrderAdjustsStockAndRecalculatesTotals() {
        useClock(LocalDateTime.of(2026, 12, 7, 12, 0));
        ExistingOrder fixture = existingOrder(2, 3, OrderStatus.PENDING);
        stubExistingOrder(fixture);

        OrderResponse result = orderService.update(ORDER_ID, new UpdateOrderRequest(
                false, new BigDecimal("3000.00"), List.of(new OrderItemRequest(VARIANT_ID, 1))
        ));

        assertEquals(4, fixture.inventory().getStock());
        assertEquals(1, fixture.item().getQuantity());
        assertEquals(UNIT_PRICE, fixture.item().getUnitPriceAtPurchase());
        assertEquals(new BigDecimal("2500.00"), result.subtotal());
        assertEquals(new BigDecimal("5500.00"), result.total());
        assertEquals(new BigDecimal("5500.00"), result.finalAmount());
    }

    @Test
    void updatePendingOrderRejectsIncreaseBeyondAvailableStock() {
        ExistingOrder fixture = existingOrder(2, 1, OrderStatus.PENDING);
        stubExistingOrderBase(fixture);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> orderService.update(ORDER_ID, new UpdateOrderRequest(
                        false, BigDecimal.ZERO, List.of(new OrderItemRequest(VARIANT_ID, 4))
                ))
        );

        assertEquals(HttpStatus.CONFLICT.value(), exception.getStatusCode().value());
        assertEquals(1, fixture.inventory().getStock());
        assertEquals(2, fixture.item().getQuantity());
        verify(orderItemRepository, never()).flush();
    }

    @Test
    void completingFifthRecentOrderRefreshesFrequentCustomerFlag() {
        useClock(LocalDateTime.of(2026, 12, 8, 19, 0));
        ExistingOrder fixture = existingOrder(1, 4, OrderStatus.PENDING);
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(fixture.order()));
        when(orderRepository.findDetailedById(ORDER_ID)).thenReturn(Optional.of(fixture.order()));
        when(orderRepository.countByUser_IdAndStatusAndCreateDateGreaterThanEqualAndCreateDateLessThanEqual(
                eq(USER_ID), eq(OrderStatus.COMPLETED), any(LocalDateTime.class), any(LocalDateTime.class)
        )).thenReturn(5L);
        when(customerRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(fixture.customer()));

        OrderResponse result = orderService.updateStatus(ORDER_ID, OrderStatus.COMPLETED);

        assertEquals(OrderStatus.COMPLETED, result.status());
        assertTrue(fixture.customer().isFrequentCustomer());
        verify(orderRepository).flush();
    }

    @Test
    void deletingPendingOrderCancelsItAndRestoresStockOnlyOnce() {
        ExistingOrder fixture = existingOrder(2, 3, OrderStatus.PENDING);
        fixture.order().getItems().add(fixture.item());
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(fixture.order()));
        when(orderItemRepository.findByOrder_IdOrderByIdAsc(ORDER_ID)).thenReturn(List.of(fixture.item()));
        when(inventoryRepository.findByVariantIdsForUpdate(List.of(VARIANT_ID)))
                .thenReturn(List.of(fixture.inventory()));

        orderService.delete(ORDER_ID);
        orderService.delete(ORDER_ID);

        assertEquals(OrderStatus.CANCELLED, fixture.order().getStatus());
        assertEquals(5, fixture.inventory().getStock());
        verify(inventoryRepository).findByVariantIdsForUpdate(List.of(VARIANT_ID));
    }

    @Test
    void deletingCompletedOrderIsRejected() {
        ExistingOrder fixture = existingOrder(1, 4, OrderStatus.COMPLETED);
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(fixture.order()));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> orderService.delete(ORDER_ID)
        );

        assertEquals(HttpStatus.CONFLICT.value(), exception.getStatusCode().value());
        verify(inventoryRepository, never()).findByVariantIdsForUpdate(any());
    }

    private void prepareCreate(long completedOrders, int availableStock) {
        prepareCustomer();
        product = product();
        variant = variant(product);
        inventory = new Inventory(variant, availableStock);
        stubCreateOrder(completedOrders, List.of(VARIANT_ID), List.of(inventory));
    }

    private void prepareRandomCreate(long completedOrders, int availableStock) {
        prepareCustomer();
        List<Long> randomIds = List.of(20L, 21L, 22L, 23L);
        List<Inventory> randomInventories = randomIds.stream()
                .map(id -> {
                    Product randomProduct = product(id - 15);
                    Variant randomVariant = variant(randomProduct, id);
                    return new Inventory(randomVariant, availableStock);
                })
                .toList();
        when(inventoryRepository.findFourRandomAvailableVariantIdsForUpdate()).thenReturn(randomIds);
        stubCreateOrder(completedOrders, randomIds, randomInventories);
    }

    private void stubCreateOrder(long completedOrders, List<Long> variantIds, List<Inventory> inventories) {
        savedOrder = new AtomicReference<>();
        when(customerRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(customer));
        when(inventoryRepository.findByVariantIdsForUpdate(variantIds)).thenReturn(inventories);
        when(orderRepository.countByUser_IdAndStatusAndCreateDateGreaterThanEqualAndCreateDateLessThanEqual(
                eq(USER_ID), eq(OrderStatus.COMPLETED), any(LocalDateTime.class), any(LocalDateTime.class)
        )).thenReturn(completedOrders);
        when(discountRepository.findByOrder_Id(ORDER_ID)).thenReturn(Optional.empty());
        doAnswer(invocation -> {
            CustomerOrder order = invocation.getArgument(0);
            ReflectionTestUtils.setField(order, "id", ORDER_ID);
            savedOrder.set(order);
            return order;
        }).when(orderRepository).saveAndFlush(any(CustomerOrder.class));
        when(orderRepository.findDetailedById(ORDER_ID)).thenAnswer(invocation -> Optional.of(savedOrder.get()));
        orderService = new OrderService(
                orderRepository, orderItemRepository, discountRepository, userRepository,
                customerRepository, variantRepository, inventoryRepository,
                "TUESDAY,THURSDAY", "18:00", "21:00", "America/Bogota", testClock
        );
    }

    private void prepareCustomer() {
        user = user(UserStatus.ACTIVE);
        customer = new Customer(user, "Bogotá", "Calle 1");
        user.setCustomer(customer);
        when(userRepository.findDetailedById(USER_ID)).thenReturn(Optional.of(user));
        when(customerRepository.existsByUser_Id(USER_ID)).thenReturn(true);
    }

    private void stubExistingOrder(ExistingOrder fixture) {
        stubExistingOrderBase(fixture);
        when(orderRepository.findDetailedById(ORDER_ID)).thenReturn(Optional.of(fixture.order()));
        when(orderRepository.countByUser_IdAndStatusAndCreateDateGreaterThanEqualAndCreateDateLessThanEqual(
                eq(USER_ID), eq(OrderStatus.COMPLETED), any(LocalDateTime.class), any(LocalDateTime.class)
        )).thenReturn(0L);
        when(customerRepository.findByUser_Id(USER_ID)).thenReturn(Optional.of(fixture.customer()));
        when(discountRepository.findByOrder_Id(ORDER_ID)).thenReturn(Optional.empty());
    }

    private void stubExistingOrderBase(ExistingOrder fixture) {
        when(orderRepository.findByIdForUpdate(ORDER_ID)).thenReturn(Optional.of(fixture.order()));
        when(orderItemRepository.findByOrder_IdOrderByIdAsc(ORDER_ID))
                .thenReturn(List.of(fixture.item()));
        when(inventoryRepository.findByVariantIdsForUpdate(List.of(VARIANT_ID)))
                .thenReturn(List.of(fixture.inventory()));
    }

    private ExistingOrder existingOrder(int quantity, int availableStock, OrderStatus status) {
        User existingUser = user(UserStatus.ACTIVE);
        Customer existingCustomer = new Customer(existingUser, "Bogotá", "Calle 1");
        existingUser.setCustomer(existingCustomer);
        Product existingProduct = product();
        Variant existingVariant = variant(existingProduct);
        Inventory existingInventory = new Inventory(existingVariant, availableStock);
        LocalDateTime created = LocalDateTime.of(2026, 12, 7, 12, 0);
        CustomerOrder order = new CustomerOrder(
                "ORD-TEST", created, existingUser, false,
                UNIT_PRICE.multiply(BigDecimal.valueOf(quantity)),
                UNIT_PRICE.multiply(BigDecimal.valueOf(quantity)), BigDecimal.ZERO,
                UNIT_PRICE.multiply(BigDecimal.valueOf(quantity))
        );
        ReflectionTestUtils.setField(order, "id", ORDER_ID);
        order.updateStatus(status);
        OrderItem item = new OrderItem(order, existingVariant, quantity, UNIT_PRICE);
        ReflectionTestUtils.setField(item, "id", 40L);
        order.getItems().add(item);
        return new ExistingOrder(order, item, existingInventory, existingCustomer);
    }

    private void useClock(LocalDateTime now) {
        testClock = Clock.fixed(now.atZone(BOGOTA).toInstant(), BOGOTA);
        orderService = new OrderService(
                orderRepository, orderItemRepository, discountRepository, userRepository,
                customerRepository, variantRepository, inventoryRepository,
                "TUESDAY,THURSDAY", "18:00", "21:00", "America/Bogota",
                testClock
        );
    }

    private CreateOrderRequest request(boolean randomOrder) {
        return new CreateOrderRequest(
                USER_ID, randomOrder, SHIPPING,
                randomOrder ? null : List.of(new OrderItemRequest(VARIANT_ID, 2))
        );
    }

    private User user(UserStatus status) {
        User user = new User("10203040", "Ana", "Pérez", "hash", null,
                "ana@example.com", UserRole.CUSTOMER);
        ReflectionTestUtils.setField(user, "id", USER_ID);
        user.update("Ana", "Pérez", null, null, "ana@example.com", status);
        return user;
    }

    private Product product() {
        return product(5L);
    }

    private Product product(Long productId) {
        Category category = new Category("PAPELERIA", "Papelería", null);
        ReflectionTestUtils.setField(category, "id", 1L);
        Product product = new Product("Marcador", category, "Sharpie", null, UNIT_PRICE);
        ReflectionTestUtils.setField(product, "id", productId);
        return product;
    }

    private Variant variant(Product parent) {
        return variant(parent, VARIANT_ID);
    }

    private Variant variant(Product parent, Long variantId) {
        Variant variant = new Variant(parent, "P000" + parent.getId() + "-DEF", "DEFAULT", null, null);
        ReflectionTestUtils.setField(variant, "id", variantId);
        return variant;
    }

    private record ExistingOrder(
            CustomerOrder order,
            OrderItem item,
            Inventory inventory,
            Customer customer
    ) {
    }
}
