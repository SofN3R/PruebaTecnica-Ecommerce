import { CurrencyPipe, DatePipe, JsonPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnDestroy, OnInit, computed, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { forkJoin, map, of, switchMap } from 'rxjs';
import { ApiService } from './api.service';
import {
  CategoryRequest,
  CategoryResponse,
  AuditLogResponse,
  ActiveProductReportResponse,
  CartItem,
  CreateOrderItemRequest,
  CreateOrderRequest,
  CreateUserRequest,
  CreateVariantRequest,
  FrequentCustomerReportResponse,
  InventoryRow,
  LoginResponse,
  OrderStatus,
  OrderResponse,
  ProductRequest,
  ProductResponse,
  UpdateUserRequest,
  TopSellingProductReportResponse,
  UpdateOrderRequest,
  UserResponse,
  UserRole,
  UserStatus,
  VariantRequest,
  VariantResponse,
} from './api.models';

type AppSection = 'shop' | 'profile' | 'my-orders' | 'admin-orders' | 'users' | 'products' | 'inventory' | 'variants' | 'categories' | 'reports' | 'audit';
type ProductSort = 'featured' | 'price-asc' | 'price-desc' | 'name-asc';
type AdminOrderItemDraft = { variantId: number | null; quantity: number };
type AdminOrderVariantOption = VariantResponse & { productName: string };
type Notice = { kind: 'success' | 'error' | 'info'; text: string };

@Component({
  selector: 'app-root',
  imports: [ReactiveFormsModule, CurrencyPipe, DatePipe, JsonPipe],
  templateUrl: './app.html',
})
export class App implements OnInit, OnDestroy {
  private readonly businessTimeZone = 'America/Bogota';
  private promoClockTimer: number | null = null;

  readonly shippingCost = 2000;

  private readonly productImages: Record<string, string> = {
    carro: '/carro_img.jpg',
    cuaderno: '/cuaderno_img.jpg',
    marcador: '/marcador_img.jpg',
    pista: '/pista_img.jpg',
  };

  readonly user = signal<LoginResponse | null>(null);
  readonly activeSection = signal<AppSection>('shop');
  readonly notice = signal<Notice | null>(null);
  readonly loading = signal(false);
  readonly searchTerm = signal('');
  readonly selectedShopCategory = signal<number | null>(null);
  readonly minimumPrice = signal<number | null>(null);
  readonly maximumPrice = signal<number | null>(null);
  readonly productSort = signal<ProductSort>('featured');
  readonly products = signal<ProductResponse[]>([]);
  readonly storeVariants = signal<Record<number, VariantResponse[]>>({});
  readonly cart = signal<CartItem[]>([]);
  readonly orderConfirmation = signal<OrderResponse | null>(null);
  readonly orders = signal<OrderResponse[]>([]);
  readonly adminOrders = signal<OrderResponse[]>([]);
  readonly selectedOrder = signal<OrderResponse | null>(null);
  readonly selectedOrderId = signal<number | null>(null);
  readonly selectedAdminOrder = signal<OrderResponse | null>(null);
  readonly editingAdminOrderId = signal<number | null>(null);
  readonly adminOrderListLoading = signal(false);
  readonly adminOrderDetailLoading = signal(false);
  readonly adminOrderResourcesLoading = signal(false);
  readonly adminOrderSaving = signal(false);
  readonly adminOrderStatusFilter = signal<OrderStatus | ''>('');
  readonly adminOrderUserFilter = signal<number | null>(null);
  readonly adminOrderCustomerId = signal<number | null>(null);
  readonly adminOrderRandom = signal(false);
  readonly adminOrderShipping = signal<number | null>(2000);
  readonly adminOrderItems = signal<AdminOrderItemDraft[]>([{ variantId: null, quantity: 1 }]);
  readonly orderVariantOptions = signal<AdminOrderVariantOption[]>([]);
  readonly orderDetailsLoading = signal(false);
  readonly frequentOrdersInLastThreeMonths = signal<number | null>(null);
  readonly frequentStatusLoading = signal(false);
  readonly promoClock = signal(Date.now());
  readonly isPromotionActive = computed(() => this.isPromotionActiveAt(this.promoClock()));
  readonly isFrequentCustomer = computed(() => (this.frequentOrdersInLastThreeMonths() ?? 0) >= 5);
  readonly normalDiscountPercent = computed(() => (this.isPromotionActive() ? 10 : 0) + (this.isFrequentCustomer() ? 5 : 0));
  readonly randomDiscountPercent = computed(() => (this.isPromotionActive() ? 50 : 0) + (this.isFrequentCustomer() ? 5 : 0));
  readonly categories = signal<CategoryResponse[]>([]);
  readonly users = signal<UserResponse[]>([]);
  readonly adminCustomers = computed(() => this.users().filter(
    (user) => user.role === 'CUSTOMER' && user.status === 'ACTIVE',
  ));
  readonly auditLogs = signal<AuditLogResponse[]>([]);
  readonly activeProductsReport = signal<ActiveProductReportResponse[]>([]);
  readonly topSellingProductsReport = signal<TopSellingProductReportResponse[]>([]);
  readonly frequentCustomersReport = signal<FrequentCustomerReportResponse[]>([]);
  readonly reportsLoading = signal(false);
  readonly reportsGenerated = signal(false);
  readonly variants = signal<VariantResponse[]>([]);
  readonly inventoryRows = signal<InventoryRow[]>([]);
  readonly selectedProductId = signal<number | null>(null);
  readonly editingUserId = signal<number | null>(null);
  readonly editingProductId = signal<number | null>(null);
  readonly editingCategoryId = signal<number | null>(null);
  readonly editingVariantId = signal<number | null>(null);
  readonly cartSubtotal = computed(() => this.cart().reduce(
    (subtotal, item) => subtotal + item.unitPrice * item.quantity,
    0,
  ));
  readonly cartTotalBeforeDiscount = computed(() => this.cartSubtotal() + this.shippingCost);

  readonly shopCategories = computed(() => {
    const categories = new Map<number, string>();
    this.products().forEach((product) => categories.set(product.categoryId, product.categoryName));
    return [...categories.entries()]
      .map(([id, name]) => ({ id, name }))
      .sort((first, second) => first.name.localeCompare(second.name, 'es-CO'));
  });
  readonly priceRangeInvalid = computed(() =>
    this.minimumPrice() !== null && this.maximumPrice() !== null
      && this.minimumPrice()! > this.maximumPrice()!,
  );
  readonly hasShopFilters = computed(() =>
    this.searchTerm().trim().length > 0
      || this.selectedShopCategory() !== null
      || this.minimumPrice() !== null
      || this.maximumPrice() !== null
      || this.productSort() !== 'featured',
  );
  readonly shopProducts = computed(() => {
    if (this.priceRangeInvalid()) return [];
    const term = this.searchTerm().trim().toLocaleLowerCase();
    const categoryId = this.selectedShopCategory();
    const minimum = this.minimumPrice();
    const maximum = this.maximumPrice();
    const filtered = this.products().filter((product) => {
      const matchesText = !term
        || `${product.name} ${product.brand ?? ''} ${product.categoryName}`.toLocaleLowerCase().includes(term);
      const matchesCategory = categoryId === null || product.categoryId === categoryId;
      const matchesMinimum = minimum === null || product.price >= minimum;
      const matchesMaximum = maximum === null || product.price <= maximum;
      return matchesText && matchesCategory && matchesMinimum && matchesMaximum;
    });

    switch (this.productSort()) {
      case 'price-asc':
        return filtered.sort((first, second) => first.price - second.price);
      case 'price-desc':
        return filtered.sort((first, second) => second.price - first.price);
      case 'name-asc':
        return filtered.sort((first, second) => first.name.localeCompare(second.name, 'es-CO'));
      default:
        return filtered;
    }
  });

  readonly loginForm = new FormGroup({
    username: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    password: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
  });

  readonly userForm = new FormGroup({
    numberIdentification: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    firstName: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    lastName: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    password: new FormControl('', [Validators.minLength(8), Validators.maxLength(72)]),
    phoneNumber: new FormControl('', { nonNullable: true }),
    email: new FormControl('', { nonNullable: true, validators: [Validators.required, Validators.email] }),
    role: new FormControl<UserRole>('CUSTOMER', { nonNullable: true }),
    status: new FormControl<UserStatus>('ACTIVE', { nonNullable: true }),
    city: new FormControl('', { nonNullable: true }),
    address: new FormControl('', { nonNullable: true }),
    position: new FormControl('', { nonNullable: true }),
    permissions: new FormControl('', { nonNullable: true }),
  });

  readonly productForm = new FormGroup({
    name: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    categoryId: new FormControl<number | null>(null, Validators.required),
    brand: new FormControl('', { nonNullable: true }),
    description: new FormControl('', { nonNullable: true }),
    price: new FormControl<number | null>(null, [Validators.required, Validators.min(0)]),
    initialStock: new FormControl(0, { nonNullable: true, validators: [Validators.required, Validators.min(0)] }),
  });

  readonly categoryForm = new FormGroup({
    code: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    name: new FormControl('', { nonNullable: true, validators: [Validators.required] }),
    description: new FormControl('', { nonNullable: true }),
  });

  readonly variantForm = new FormGroup({
    type: new FormControl('', { nonNullable: true }),
    color: new FormControl('', { nonNullable: true }),
    size: new FormControl('', { nonNullable: true }),
    initialStock: new FormControl(0, { nonNullable: true, validators: [Validators.required, Validators.min(0)] }),
  });

  constructor(private readonly api: ApiService) {}

  ngOnInit(): void {
    this.promoClockTimer = window.setInterval(() => this.promoClock.set(Date.now()), 60_000);
    this.api.currentUser().subscribe({
      next: (user) => {
        this.user.set(user);
        this.loadShopProducts();
        this.loadFrequentCustomerStatus();
      },
      error: () => this.user.set(null),
    });
  }

  ngOnDestroy(): void {
    if (this.promoClockTimer !== null) window.clearInterval(this.promoClockTimer);
  }

  login(): void {
    this.loginForm.markAllAsTouched();
    if (this.loginForm.invalid) return;

    this.loading.set(true);
    this.notice.set(null);
    this.api.login(this.loginForm.getRawValue()).subscribe({
      next: (user) => {
        this.user.set(user);
        this.activeSection.set('shop');
        this.loginForm.reset();
        this.loading.set(false);
        this.loadShopProducts();
        this.loadFrequentCustomerStatus();
      },
      error: (error: unknown) => {
        this.loading.set(false);
        this.showError(error, 'No se pudo iniciar sesión. Verifica tus credenciales y que el backend esté activo.');
      },
    });
  }

  logout(): void {
    this.api.logout().subscribe({
      next: () => this.finishLogout(),
      error: () => this.finishLogout(),
    });
  }

  finishLogout(): void {
    this.user.set(null);
    this.activeSection.set('shop');
    this.products.set([]);
    this.storeVariants.set({});
    this.cart.set([]);
    this.orderConfirmation.set(null);
    this.orders.set([]);
    this.adminOrders.set([]);
    this.selectedOrder.set(null);
    this.selectedOrderId.set(null);
    this.selectedAdminOrder.set(null);
    this.editingAdminOrderId.set(null);
    this.adminOrderItems.set([{ variantId: null, quantity: 1 }]);
    this.orderVariantOptions.set([]);
    this.frequentOrdersInLastThreeMonths.set(null);
    this.frequentStatusLoading.set(false);
    this.notice.set(null);
  }

  goTo(section: AppSection): void {
    const employeeSections: AppSection[] = ['admin-orders', 'users', 'products', 'inventory', 'variants', 'categories', 'reports', 'audit'];
    if (employeeSections.includes(section) && this.user()?.role !== 'EMPLOYEE') {
      this.activeSection.set('shop');
      return;
    }
    this.activeSection.set(section);
    this.notice.set(null);
    switch (section) {
      case 'shop':
        this.loadShopProducts();
        this.loadFrequentCustomerStatus();
        break;
      case 'profile':
        break;
      case 'my-orders':
        this.loadMyOrders();
        this.loadFrequentCustomerStatus();
        break;
      case 'admin-orders':
        this.loadAdminOrders();
        this.loadAdminOrderResources();
        break;
      case 'users':
        this.loadUsers();
        break;
      case 'products':
        this.loadProducts();
        this.loadCategories();
        break;
      case 'inventory':
        this.loadInventory();
        break;
      case 'variants':
        this.loadProductsThenVariants();
        break;
      case 'categories':
        this.loadCategories();
        break;
      case 'audit':
        this.loadAuditLogs();
        break;
      case 'reports':
        this.loadReports();
        break;
    }
  }

  sectionTitle(): string {
    const titles: Record<AppSection, string> = {
      shop: 'Tienda', profile: 'Mi perfil', 'my-orders': 'Mis pedidos', 'admin-orders': 'Pedidos', users: 'Usuarios', products: 'Productos', inventory: 'Inventario',
      variants: 'Variantes', categories: 'Categorías',
      audit: 'Auditoría',
      reports: 'Reportes',
    };
    return titles[this.activeSection()];
  }

  setSearch(event: Event): void {
    this.searchTerm.set((event.target as HTMLInputElement).value);
  }

  setShopCategory(event: Event): void {
    const value = (event.target as HTMLSelectElement).value;
    this.selectedShopCategory.set(value ? Number(value) : null);
  }

  setMinimumPrice(event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    this.minimumPrice.set(value === '' ? null : Math.max(0, Number(value)));
  }

  setMaximumPrice(event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    this.maximumPrice.set(value === '' ? null : Math.max(0, Number(value)));
  }

  setProductSort(event: Event): void {
    this.productSort.set((event.target as HTMLSelectElement).value as ProductSort);
  }

  clearShopFilters(): void {
    this.searchTerm.set('');
    this.selectedShopCategory.set(null);
    this.minimumPrice.set(null);
    this.maximumPrice.set(null);
    this.productSort.set('featured');
  }

  productImage(product: ProductResponse): string | null {
    const name = product.name.trim().toLocaleLowerCase('es-CO');
    const prefix = Object.keys(this.productImages).find((key) => name.startsWith(key));
    return prefix ? this.productImages[prefix] : null;
  }

  loadMyOrders(): void {
    const user = this.user();
    if (!user) return;
    this.loading.set(true);
    this.selectedOrder.set(null);
    this.selectedOrderId.set(null);
    this.api.orders(user.userId).subscribe({
      next: (orders) => {
        this.orders.set(orders);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.loading.set(false);
        this.showError(error, 'No se pudieron cargar tus pedidos.');
      },
    });
  }

  loadAdminOrders(): void {
    this.adminOrderListLoading.set(true);
    const status = this.adminOrderStatusFilter();
    const userId = this.adminOrderUserFilter();
    this.api.orders(userId ?? undefined, status || undefined).subscribe({
      next: (orders) => {
        this.adminOrders.set(orders);
        this.adminOrderListLoading.set(false);
        const selectedId = this.selectedAdminOrder()?.id;
        if (selectedId !== undefined && !orders.some((order) => order.id === selectedId)) {
          this.selectedAdminOrder.set(null);
          this.editingAdminOrderId.set(null);
        }
      },
      error: (error: unknown) => {
        this.adminOrderListLoading.set(false);
        this.showError(error, 'No se pudieron cargar los pedidos.');
      },
    });
  }

  loadAdminOrderResources(): void {
    this.adminOrderResourcesLoading.set(true);
    forkJoin({ users: this.api.users(), products: this.api.products() }).pipe(
      switchMap(({ users, products }) => {
        this.users.set(users);
        if (products.length === 0) return of({ products, variants: [] as VariantResponse[][] });
        return forkJoin(products.map((product) => this.api.variants(product.id))).pipe(
          map((variants) => ({ products, variants })),
        );
      }),
    ).subscribe({
      next: ({ products, variants }) => {
        this.orderVariantOptions.set(products.flatMap((product, index) =>
          (variants[index] ?? []).map((variant) => ({ ...variant, productName: product.name })),
        ));
        this.adminOrderResourcesLoading.set(false);
      },
      error: (error: unknown) => {
        this.adminOrderResourcesLoading.set(false);
        this.showError(error, 'No se pudieron cargar los clientes y variantes para pedidos.');
      },
    });
  }

  setAdminOrderStatusFilter(event: Event): void {
    const value = (event.target as HTMLSelectElement).value;
    this.adminOrderStatusFilter.set(value as OrderStatus | '');
    this.loadAdminOrders();
  }

  setAdminOrderUserFilter(event: Event): void {
    const value = (event.target as HTMLSelectElement).value;
    this.adminOrderUserFilter.set(value ? Number(value) : null);
    this.loadAdminOrders();
  }

  selectAdminOrder(orderId: number): void {
    this.editingAdminOrderId.set(null);
    this.adminOrderDetailLoading.set(true);
    this.selectedAdminOrder.set(null);
    this.api.order(orderId).subscribe({
      next: (order) => {
        this.selectedAdminOrder.set(order);
        this.adminOrderDetailLoading.set(false);
      },
      error: (error: unknown) => {
        this.adminOrderDetailLoading.set(false);
        this.showError(error, 'No se pudo cargar el detalle del pedido.');
      },
    });
  }

  startEditingAdminOrder(): void {
    const order = this.selectedAdminOrder();
    if (!order || order.status !== 'PENDING') return;
    this.editingAdminOrderId.set(order.id);
    this.adminOrderCustomerId.set(order.userId);
    this.adminOrderRandom.set(order.randomOrder);
    this.adminOrderShipping.set(order.shippingCost);
    this.adminOrderItems.set(order.items.map((item) => ({
      variantId: item.variantId,
      quantity: item.quantity,
    })));
  }

  cancelAdminOrderEdit(): void {
    this.editingAdminOrderId.set(null);
    this.resetAdminOrderDraft();
  }

  setAdminOrderCustomer(event: Event): void {
    const value = (event.target as HTMLSelectElement).value;
    this.adminOrderCustomerId.set(value ? Number(value) : null);
  }

  setAdminOrderRandom(event: Event): void {
    this.adminOrderRandom.set((event.target as HTMLInputElement).checked);
  }

  setAdminOrderShipping(event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    this.adminOrderShipping.set(value === '' ? null : Number(value));
  }

  addAdminOrderItem(): void {
    this.adminOrderItems.update((items) => [...items, { variantId: null, quantity: 1 }]);
  }

  removeAdminOrderItem(index: number): void {
    this.adminOrderItems.update((items) => items.length > 1 ? items.filter((_, itemIndex) => itemIndex !== index) : items);
  }

  setAdminOrderItemVariant(index: number, event: Event): void {
    const value = (event.target as HTMLSelectElement).value;
    this.adminOrderItems.update((items) => items.map((item, itemIndex) =>
      itemIndex === index ? { ...item, variantId: value ? Number(value) : null } : item,
    ));
  }

  setAdminOrderItemQuantity(index: number, event: Event): void {
    const value = (event.target as HTMLInputElement).value;
    const quantity = value === '' ? 0 : Number(value);
    this.adminOrderItems.update((items) => items.map((item, itemIndex) =>
      itemIndex === index ? { ...item, quantity } : item,
    ));
  }

  isCurrentAdminOrderVariant(variantId: number): boolean {
    return this.editingAdminOrderId() !== null
      && (this.selectedAdminOrder()?.items.some((item) => item.variantId === variantId) ?? false);
  }

  submitAdminOrder(): void {
    const editingId = this.editingAdminOrderId();
    const randomOrder = this.adminOrderRandom();
    const customerId = this.adminOrderCustomerId();
    const shippingCost = this.adminOrderShipping();
    if (editingId === null && customerId === null) {
      this.setNotice('error', 'Selecciona el cliente para el pedido.');
      return;
    }
    if (shippingCost === null || !Number.isFinite(shippingCost) || shippingCost < 0) {
      this.setNotice('error', 'El costo de envío debe ser un valor igual o mayor que cero.');
      return;
    }

    const requiresItems = editingId !== null || !randomOrder;
    let items: CreateOrderItemRequest[] = [];
    if (requiresItems) {
      const draftItems = this.adminOrderItems();
      if (draftItems.length === 0 || draftItems.some((item) => item.variantId === null || !Number.isInteger(item.quantity) || item.quantity < 1)) {
        this.setNotice('error', 'Selecciona una variante y una cantidad válida para cada ítem.');
        return;
      }
      items = draftItems.map((item) => ({ variantId: item.variantId!, quantity: item.quantity }));
      if (new Set(items.map((item) => item.variantId)).size !== items.length) {
        this.setNotice('error', 'Cada variante debe aparecer una sola vez; ajusta su cantidad en la misma fila.');
        return;
      }
    }

    this.adminOrderSaving.set(true);
    this.notice.set(null);
    if (editingId !== null) {
      const request: UpdateOrderRequest = { randomOrder, shippingCost, items };
      this.api.updateOrder(editingId, request).subscribe({
        next: (order) => {
          this.adminOrderSaving.set(false);
          this.selectedAdminOrder.set(order);
          this.editingAdminOrderId.set(null);
          this.resetAdminOrderDraft();
          this.setNotice('success', `Pedido ${order.orderNumber} actualizado.`);
          this.loadAdminOrders();
        },
        error: (error: unknown) => {
          this.adminOrderSaving.set(false);
          this.showError(error, 'No se pudo actualizar el pedido. Verifica el stock y que siga pendiente.');
        },
      });
      return;
    }

    const request: CreateOrderRequest = {
      userId: customerId!,
      randomOrder,
      shippingCost,
      ...(randomOrder ? {} : { items }),
    };
    this.api.createOrder(request).subscribe({
      next: (order) => {
        this.adminOrderSaving.set(false);
        this.selectedAdminOrder.set(order);
        this.resetAdminOrderDraft();
        this.setNotice('success', `Pedido ${order.orderNumber} creado para ${order.customerName}.`);
        this.loadAdminOrders();
      },
      error: (error: unknown) => {
        this.adminOrderSaving.set(false);
        this.showError(error, 'No se pudo crear el pedido. Verifica el cliente y el stock de las variantes.');
      },
    });
  }

  completeAdminOrder(orderId: number): void {
    this.adminOrderSaving.set(true);
    this.api.updateOrderStatus(orderId, 'COMPLETED').subscribe({
      next: (order) => {
        this.adminOrderSaving.set(false);
        this.selectedAdminOrder.set(order);
        this.setNotice('success', `Pedido ${order.orderNumber} marcado como completado.`);
        this.loadAdminOrders();
      },
      error: (error: unknown) => {
        this.adminOrderSaving.set(false);
        this.showError(error, 'No se pudo completar el pedido.');
      },
    });
  }

  cancelAdminOrder(order: OrderResponse): void {
    if (!window.confirm(`¿Cancelar el pedido ${order.orderNumber}? Se devolverán las unidades al inventario.`)) return;
    this.adminOrderSaving.set(true);
    this.api.cancelOrder(order.id).subscribe({
      next: () => {
        this.adminOrderSaving.set(false);
        this.selectedAdminOrder.set({ ...order, status: 'CANCELLED' });
        this.editingAdminOrderId.set(null);
        this.resetAdminOrderDraft();
        this.setNotice('success', `Pedido ${order.orderNumber} cancelado y stock restituido.`);
        this.loadAdminOrders();
      },
      error: (error: unknown) => {
        this.adminOrderSaving.set(false);
        this.showError(error, 'No se pudo cancelar el pedido.');
      },
    });
  }

  private resetAdminOrderDraft(): void {
    this.adminOrderCustomerId.set(null);
    this.adminOrderRandom.set(false);
    this.adminOrderShipping.set(2000);
    this.adminOrderItems.set([{ variantId: null, quantity: 1 }]);
  }

  loadFrequentCustomerStatus(): void {
    const user = this.user();
    if (!user || user.role !== 'CUSTOMER') {
      this.frequentOrdersInLastThreeMonths.set(null);
      this.frequentStatusLoading.set(false);
      return;
    }

    this.frequentStatusLoading.set(true);
    this.api.orders(user.userId, 'COMPLETED').subscribe({
      next: (orders) => {
        const now = this.businessCalendarNow();
        const threeMonthsAgo = this.subtractCalendarMonths(now, 3);
        const count = orders.filter((order) => {
          const createdAt = this.parseBusinessDateTime(order.createDate);
          return createdAt !== null && createdAt >= threeMonthsAgo && createdAt <= now;
        }).length;
        this.frequentOrdersInLastThreeMonths.set(count);
        this.frequentStatusLoading.set(false);
      },
      error: () => {
        this.frequentOrdersInLastThreeMonths.set(null);
        this.frequentStatusLoading.set(false);
      },
    });
  }

  loadOrderDetails(orderId: number): void {
    this.selectedOrderId.set(orderId);
    this.selectedOrder.set(null);
    this.orderDetailsLoading.set(true);
    this.api.order(orderId).subscribe({
      next: (order) => {
        this.selectedOrder.set(order);
        this.orderDetailsLoading.set(false);
      },
      error: (error: unknown) => {
        this.orderDetailsLoading.set(false);
        this.showError(error, 'No se pudieron cargar los detalles de este pedido.');
      },
    });
  }

  orderStatusLabel(status: string): string {
    const labels: Record<string, string> = {
      PENDING: 'Pendiente', COMPLETED: 'Completado', CANCELLED: 'Cancelado',
    };
    return labels[status] ?? status;
  }

  private isPromotionActiveAt(timestamp: number): boolean {
    const parts = new Intl.DateTimeFormat('en-US', {
      timeZone: this.businessTimeZone,
      weekday: 'short',
      hour: '2-digit',
      minute: '2-digit',
      hourCycle: 'h23',
    }).formatToParts(new Date(timestamp));
    const part = (type: string) => parts.find((value) => value.type === type)?.value;
    const weekday = part('weekday');
    const minuteOfDay = Number(part('hour')) * 60 + Number(part('minute'));
    return (weekday === 'Wed' || weekday === 'Thu') && minuteOfDay >= 17 * 60 && minuteOfDay < 20 * 60;
  }

  private businessCalendarNow(): Date {
    const parts = new Intl.DateTimeFormat('en-CA', {
      timeZone: this.businessTimeZone,
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      second: '2-digit',
      hourCycle: 'h23',
    }).formatToParts(new Date());
    const part = (type: string) => Number(parts.find((value) => value.type === type)?.value);
    return new Date(Date.UTC(
      part('year'), part('month') - 1, part('day'), part('hour'), part('minute'), part('second'),
    ));
  }

  private parseBusinessDateTime(value: string): Date | null {
    const match = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})(?:\.(\d+))?$/.exec(value);
    if (!match) return null;
    const [, year, month, day, hour, minute, second, fractionalSecond = '0'] = match;
    const milliseconds = Math.floor(Number(`0.${fractionalSecond}`) * 1000);
    return new Date(Date.UTC(
      Number(year), Number(month) - 1, Number(day), Number(hour), Number(minute), Number(second), milliseconds,
    ));
  }

  private subtractCalendarMonths(date: Date, months: number): Date {
    const targetDay = date.getUTCDate();
    const result = new Date(date);
    result.setUTCDate(1);
    result.setUTCMonth(result.getUTCMonth() - months);
    const lastDayOfTargetMonth = new Date(Date.UTC(
      result.getUTCFullYear(), result.getUTCMonth() + 1, 0,
    )).getUTCDate();
    result.setUTCDate(Math.min(targetDay, lastDayOfTargetMonth));
    return result;
  }

  loadShopProducts(): void {
    this.loading.set(true);
    this.api.products(true).pipe(
      switchMap((products) => {
        this.products.set(products);
        if (products.length === 0) return of({ products, variants: [] as VariantResponse[][] });
        return forkJoin(products.map((product) => this.api.variants(product.id))).pipe(
          map((variants) => ({ products, variants })),
        );
      }),
    ).subscribe({
      next: ({ products, variants }) => {
        this.storeVariants.set(Object.fromEntries(
          products.map((product, index) => [product.id, variants[index] ?? []]),
        ));
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.loading.set(false);
        this.showError(error, 'No se pudieron cargar los productos.');
      },
    });
  }

  variantLabel(variant: VariantResponse): string {
    const labels = [variant.color, variant.size, variant.type === 'DEFAULT' ? null : variant.type]
      .filter((value): value is string => Boolean(value));
    return labels.length > 0 ? labels.join(' · ') : 'Variante base';
  }

  addToCart(product: ProductResponse, variant: VariantResponse): void {
    const stock = variant.stock ?? 0;
    if (stock < 1) return;

    const current = this.cart().find((item) => item.variantId === variant.id);
    if (current && current.quantity >= stock) {
      this.setNotice('info', `No hay más unidades disponibles de ${this.variantLabel(variant)}.`);
      return;
    }

    this.cart.update((items) => current
      ? items.map((item) => item.variantId === variant.id ? { ...item, quantity: item.quantity + 1 } : item)
      : [...items, {
          variantId: variant.id,
          productName: product.name,
          sku: variant.sku,
          variantLabel: this.variantLabel(variant),
          unitPrice: product.price,
          quantity: 1,
          stock,
        }],
    );
    this.orderConfirmation.set(null);
    this.setNotice('success', `${product.name} · ${this.variantLabel(variant)} agregado al pedido.`);
  }

  changeCartQuantity(variantId: number, delta: number): void {
    const item = this.cart().find((line) => line.variantId === variantId);
    if (!item) return;
    const quantity = item.quantity + delta;
    if (quantity < 1) {
      this.removeFromCart(variantId);
      return;
    }
    if (quantity > item.stock) {
      this.setNotice('info', `Solo hay ${item.stock} unidades disponibles de ${item.productName}.`);
      return;
    }
    this.cart.update((items) => items.map((line) => line.variantId === variantId ? { ...line, quantity } : line));
    this.orderConfirmation.set(null);
  }

  removeFromCart(variantId: number): void {
    this.cart.update((items) => items.filter((item) => item.variantId !== variantId));
    this.orderConfirmation.set(null);
  }

  createOrder(): void {
    const user = this.user();
    if (!user || this.cart().length === 0) return;

    const request: CreateOrderRequest = {
      userId: user.userId,
      randomOrder: false,
      shippingCost: this.shippingCost,
      items: this.cart().map((item) => ({ variantId: item.variantId, quantity: item.quantity })),
    };
    this.submitOrder(request, 'No se pudo crear el pedido. Revisa las existencias e inténtalo de nuevo.');
  }

  createRandomOrder(): void {
    const user = this.user();
    if (!user) return;

    const request: CreateOrderRequest = {
      userId: user.userId,
      randomOrder: true,
      shippingCost: this.shippingCost,
    };
    this.submitOrder(
      request,
      'No se pudo crear el pedido aleatorio. Se necesitan cuatro variantes con stock disponible.',
    );
  }

  private submitOrder(request: CreateOrderRequest, fallbackMessage: string): void {
    this.loading.set(true);
    this.notice.set(null);
    this.api.createOrder(request).subscribe({
      next: (order) => {
        this.loading.set(false);
        if (!order.randomOrder) this.cart.set([]);
        this.orderConfirmation.set(order);
        this.setNotice('success', `Pedido ${order.orderNumber} creado correctamente.`);
        this.loadShopProducts();
      },
      error: (error: unknown) => this.operationFailed(error, fallbackMessage),
    });
  }

  loadProducts(): void {
    this.api.products().subscribe({
      next: (products) => this.products.set(products),
      error: (error: unknown) => this.showError(error, 'No se pudieron cargar los productos.'),
    });
  }

  loadCategories(): void {
    this.api.categories().subscribe({
      next: (categories) => this.categories.set(categories),
      error: (error: unknown) => this.showError(error, 'No se pudieron cargar las categorías.'),
    });
  }

  loadUsers(): void {
    this.loading.set(true);
    this.api.users().subscribe({
      next: (users) => {
        this.users.set(users);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.loading.set(false);
        this.showError(error, 'No se pudieron cargar los usuarios.');
      },
    });
  }

  loadAuditLogs(): void {
    this.loading.set(true);
    this.api.auditLogs().subscribe({
      next: (logs) => {
        this.auditLogs.set(logs);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.loading.set(false);
        this.showError(error, 'No se pudo cargar el historial de auditoría.');
      },
    });
  }

  loadReports(): void {
    this.reportsLoading.set(true);
    this.notice.set(null);
    forkJoin({
      activeProducts: this.api.activeProductsReport(),
      topSellingProducts: this.api.topSellingProductsReport(),
      frequentCustomers: this.api.frequentCustomersReport(),
    }).subscribe({
      next: (reports) => {
        this.activeProductsReport.set(reports.activeProducts);
        this.topSellingProductsReport.set(reports.topSellingProducts);
        this.frequentCustomersReport.set(reports.frequentCustomers);
        this.reportsGenerated.set(true);
        this.reportsLoading.set(false);
      },
      error: (error: unknown) => {
        this.reportsLoading.set(false);
        this.showError(error, 'No se pudieron generar los reportes.');
      },
    });
  }

  loadProductsThenVariants(): void {
    this.loading.set(true);
    this.api.products().subscribe({
      next: (products) => {
        this.products.set(products);
        const previousId = this.selectedProductId();
        const selectedId = products.some((product) => product.id === previousId)
          ? previousId
          : products[0]?.id ?? null;
        this.selectedProductId.set(selectedId);
        if (selectedId === null) {
          this.variants.set([]);
          this.loading.set(false);
          return;
        }
        this.loadVariants(selectedId);
      },
      error: (error: unknown) => {
        this.loading.set(false);
        this.showError(error, 'No se pudieron cargar los productos.');
      },
    });
  }

  loadVariants(productId: number): void {
    this.api.variants(productId).subscribe({
      next: (variants) => {
        this.variants.set(variants);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.loading.set(false);
        this.showError(error, 'No se pudieron cargar las variantes.');
      },
    });
  }

  selectVariantProduct(event: Event): void {
    const selectedValue = (event.target as HTMLSelectElement).value;
    const productId = selectedValue ? Number(selectedValue) : null;
    this.selectedProductId.set(productId);
    this.resetVariantForm();
    if (productId === null) {
      this.variants.set([]);
      return;
    }
    this.loadVariants(productId);
  }

  loadInventory(): void {
    this.loading.set(true);
    this.api.products().pipe(
      switchMap((products) => {
        this.products.set(products);
        if (!products.length) return of([] as InventoryRow[]);
        return forkJoin(products.map((product) =>
          this.api.variants(product.id).pipe(
            map((variants) => variants.map((variant) => ({
              productId: product.id,
              productName: product.name,
              sku: variant.sku,
              type: variant.type,
              color: variant.color,
              size: variant.size,
              stock: variant.stock ?? 0,
            }))),
          ),
        )).pipe(map((groups) => groups.flat()));
      }),
    ).subscribe({
      next: (rows) => {
        this.inventoryRows.set(rows);
        this.loading.set(false);
      },
      error: (error: unknown) => {
        this.loading.set(false);
        this.showError(error, 'No se pudo consultar el inventario.');
      },
    });
  }

  startNewUser(): void {
    this.editingUserId.set(null);
    this.userForm.enable();
    this.userForm.reset({
      numberIdentification: '', firstName: '', lastName: '', password: '', phoneNumber: '',
      email: '', role: 'CUSTOMER', status: 'ACTIVE', city: '', address: '', position: '', permissions: '',
    });
  }

  editUser(user: UserResponse): void {
    this.editingUserId.set(user.id);
    this.userForm.enable();
    this.userForm.reset({
      numberIdentification: user.numberIdentification,
      firstName: user.firstName,
      lastName: user.lastName,
      password: '',
      phoneNumber: user.phoneNumber ?? '',
      email: user.email,
      role: user.role,
      status: user.status,
      city: user.customerProfile?.city ?? '',
      address: user.customerProfile?.address ?? '',
      position: user.employeeProfile?.position ?? '',
      permissions: user.employeeProfile?.permissions ?? '',
    });
    this.userForm.controls.numberIdentification.disable();
    this.userForm.controls.role.disable();
  }

  saveUser(): void {
    this.userForm.markAllAsTouched();
    const editingId = this.editingUserId();
    const value = this.userForm.getRawValue();
    if (this.userForm.invalid || (!editingId && !value.password?.trim())) {
      if (!editingId && !value.password?.trim()) {
        this.setNotice('error', 'La contraseña es obligatoria al crear un usuario.');
      }
      return;
    }

    const commonProfile = value.role === 'CUSTOMER'
      ? { customerProfile: { city: this.nullIfBlank(value.city), address: this.nullIfBlank(value.address) }, employeeProfile: null }
      : { customerProfile: null, employeeProfile: {
          position: value.position.trim(), permissions: this.nullIfBlank(value.permissions),
        } };
    const common = {
      firstName: value.firstName.trim(),
      lastName: value.lastName.trim(),
      phoneNumber: this.nullIfBlank(value.phoneNumber),
      email: value.email.trim(),
    };

    this.loading.set(true);
    if (editingId !== null) {
      const request: UpdateUserRequest = {
        ...common,
        password: this.nullIfBlank(value.password ?? ''),
        status: value.status,
        ...commonProfile,
      };
      this.api.updateUser(editingId, request).subscribe({
        next: () => this.userSaved('Usuario actualizado.'),
        error: (error: unknown) => this.operationFailed(error, 'No se pudo actualizar el usuario.'),
      });
      return;
    }

    const request: CreateUserRequest = {
      numberIdentification: value.numberIdentification.trim(),
      ...common,
      password: value.password!.trim(),
      role: value.role,
      ...commonProfile,
    };
    this.api.createUser(request).subscribe({
      next: () => this.userSaved('Usuario creado.'),
      error: (error: unknown) => this.operationFailed(error, 'No se pudo crear el usuario.'),
    });
  }

  deleteUser(user: UserResponse): void {
    if (!window.confirm(`¿Eliminar a ${user.firstName} ${user.lastName}?`)) return;
    this.api.deleteUser(user.id).subscribe({
      next: () => {
        this.setNotice('success', 'Usuario eliminado.');
        this.loadUsers();
      },
      error: (error: unknown) => this.showError(error, 'No se pudo eliminar el usuario; puede tener órdenes asociadas.'),
    });
  }

  private userSaved(message: string): void {
    this.loading.set(false);
    this.startNewUser();
    this.setNotice('success', message);
    this.loadUsers();
  }

  startNewProduct(): void {
    this.editingProductId.set(null);
    this.productForm.reset({ name: '', categoryId: null, brand: '', description: '', price: null, initialStock: 0 });
  }

  editProduct(product: ProductResponse): void {
    this.editingProductId.set(product.id);
    this.productForm.reset({
      name: product.name,
      categoryId: product.categoryId,
      brand: product.brand ?? '',
      description: product.description ?? '',
      price: product.price,
      initialStock: 0,
    });
  }

  saveProduct(): void {
    this.productForm.markAllAsTouched();
    if (this.productForm.invalid) return;
    const value = this.productForm.getRawValue();
    const request: ProductRequest = {
      name: value.name.trim(),
      categoryId: value.categoryId!,
      brand: this.nullIfBlank(value.brand),
      description: this.nullIfBlank(value.description),
      price: value.price!,
    };
    this.loading.set(true);
    const editingId = this.editingProductId();
    const save = editingId === null
      ? this.api.createProduct({ ...request, initialStock: value.initialStock })
      : this.api.updateProduct(editingId, request);
    save.subscribe({
      next: () => {
        this.loading.set(false);
        this.startNewProduct();
        this.setNotice('success', editingId === null ? 'Producto creado.' : 'Producto actualizado.');
        this.loadProducts();
      },
      error: (error: unknown) => this.operationFailed(error, 'No se pudo guardar el producto.'),
    });
  }

  deleteProduct(product: ProductResponse): void {
    if (!window.confirm(`¿Eliminar el producto “${product.name}”?`)) return;
    this.api.deleteProduct(product.id).subscribe({
      next: () => {
        this.setNotice('success', 'Producto eliminado.');
        this.loadProducts();
      },
      error: (error: unknown) => this.showError(error, 'No se pudo eliminar; revisa si tiene variantes u órdenes asociadas.'),
    });
  }

  startNewCategory(): void {
    this.editingCategoryId.set(null);
    this.categoryForm.reset({ code: '', name: '', description: '' });
  }

  editCategory(category: CategoryResponse): void {
    this.editingCategoryId.set(category.id);
    this.categoryForm.reset({
      code: category.code,
      name: category.name,
      description: category.description ?? '',
    });
  }

  saveCategory(): void {
    this.categoryForm.markAllAsTouched();
    if (this.categoryForm.invalid) return;
    const value = this.categoryForm.getRawValue();
    const request: CategoryRequest = {
      code: value.code.trim(),
      name: value.name.trim(),
      description: this.nullIfBlank(value.description),
    };
    const editingId = this.editingCategoryId();
    const save = editingId === null
      ? this.api.createCategory(request)
      : this.api.updateCategory(editingId, request);
    save.subscribe({
      next: () => {
        this.startNewCategory();
        this.setNotice('success', editingId === null ? 'Categoría creada.' : 'Categoría actualizada.');
        this.loadCategories();
      },
      error: (error: unknown) => this.showError(error, 'No se pudo guardar la categoría.'),
    });
  }

  deleteCategory(category: CategoryResponse): void {
    if (!window.confirm(`¿Eliminar la categoría “${category.name}”?`)) return;
    this.api.deleteCategory(category.id).subscribe({
      next: () => {
        this.setNotice('success', 'Categoría eliminada.');
        this.loadCategories();
      },
      error: (error: unknown) => this.showError(error, 'No se pudo eliminar; puede tener productos asociados.'),
    });
  }

  editVariant(variant: VariantResponse): void {
    this.editingVariantId.set(variant.id);
    this.variantForm.reset({
      type: variant.type ?? '', color: variant.color ?? '', size: variant.size ?? '', initialStock: 0,
    });
  }

  resetVariantForm(): void {
    this.editingVariantId.set(null);
    this.variantForm.reset({ type: '', color: '', size: '', initialStock: 0 });
  }

  saveVariant(): void {
    this.variantForm.markAllAsTouched();
    const productId = this.selectedProductId();
    if (this.variantForm.invalid || productId === null) return;
    const value = this.variantForm.getRawValue();
    const attributes: VariantRequest = {
      type: this.nullIfBlank(value.type),
      color: this.nullIfBlank(value.color),
      size: this.nullIfBlank(value.size),
    };
    const editingId = this.editingVariantId();
    const save = editingId === null
      ? this.api.createVariant(productId, { ...attributes, initialStock: value.initialStock } as CreateVariantRequest)
      : this.api.updateVariant(productId, editingId, attributes);
    save.subscribe({
      next: () => {
        this.resetVariantForm();
        this.setNotice('success', editingId === null ? 'Variante creada.' : 'Variante actualizada.');
        this.loadVariants(productId);
      },
      error: (error: unknown) => this.showError(error, 'No se pudo guardar la variante.'),
    });
  }

  deleteVariant(variant: VariantResponse): void {
    const productId = this.selectedProductId();
    if (productId === null || !window.confirm(`¿Eliminar la variante ${variant.sku}?`)) return;
    this.api.deleteVariant(productId, variant.id).subscribe({
      next: () => {
        this.setNotice('success', 'Variante eliminada.');
        this.loadVariants(productId);
      },
      error: (error: unknown) => this.showError(error, 'No se pudo eliminar; puede aparecer en una orden.'),
    });
  }

  roleLabel(role: UserRole): string {
    return role === 'EMPLOYEE' ? 'Empleado' : 'Cliente';
  }

  statusLabel(status: UserStatus): string {
    return status === 'ACTIVE' ? 'Activo' : 'Inactivo';
  }

  private setNotice(kind: Notice['kind'], text: string): void {
    this.notice.set({ kind, text });
  }

  private operationFailed(error: unknown, fallback: string): void {
    this.loading.set(false);
    this.showError(error, fallback);
  }

  private showError(error: unknown, fallback: string): void {
    const response = error instanceof HttpErrorResponse ? error : null;
    if (response?.status === 401) {
      this.setNotice('error', 'La sesión expiró o las credenciales no son válidas.');
      return;
    }
    if (response?.status === 403) {
      this.setNotice('error', 'Tu usuario no tiene permisos para esta opción.');
      return;
    }
    const body = response?.error as { detail?: string; message?: string } | null;
    this.setNotice('error', body?.detail ?? body?.message ?? fallback);
  }

  private nullIfBlank(value: string | null): string | null {
    const trimmed = value?.trim() ?? '';
    return trimmed ? trimmed : null;
  }
}
