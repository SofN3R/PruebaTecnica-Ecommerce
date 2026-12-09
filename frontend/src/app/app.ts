import { CurrencyPipe, DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnDestroy, OnInit, computed, signal } from '@angular/core';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { forkJoin, map, of, switchMap } from 'rxjs';
import { ApiService } from './api.service';
import {
  CategoryRequest,
  CategoryResponse,
  CartItem,
  CreateOrderRequest,
  CreateUserRequest,
  CreateVariantRequest,
  InventoryRow,
  LoginResponse,
  OrderResponse,
  ProductRequest,
  ProductResponse,
  UpdateUserRequest,
  UserResponse,
  UserRole,
  UserStatus,
  VariantRequest,
  VariantResponse,
} from './api.models';

type AppSection = 'shop' | 'profile' | 'my-orders' | 'users' | 'products' | 'inventory' | 'variants' | 'categories';
type Notice = { kind: 'success' | 'error' | 'info'; text: string };

@Component({
  selector: 'app-root',
  imports: [ReactiveFormsModule, CurrencyPipe, DatePipe],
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
  readonly products = signal<ProductResponse[]>([]);
  readonly storeVariants = signal<Record<number, VariantResponse[]>>({});
  readonly cart = signal<CartItem[]>([]);
  readonly orderConfirmation = signal<OrderResponse | null>(null);
  readonly orders = signal<OrderResponse[]>([]);
  readonly selectedOrder = signal<OrderResponse | null>(null);
  readonly selectedOrderId = signal<number | null>(null);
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

  readonly shopProducts = computed(() => {
    const term = this.searchTerm().trim().toLocaleLowerCase();
    if (!term) return this.products();
    return this.products().filter((product) =>
      `${product.name} ${product.brand ?? ''} ${product.categoryName}`.toLocaleLowerCase().includes(term),
    );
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
    this.selectedOrder.set(null);
    this.selectedOrderId.set(null);
    this.frequentOrdersInLastThreeMonths.set(null);
    this.frequentStatusLoading.set(false);
    this.notice.set(null);
  }

  goTo(section: AppSection): void {
    const employeeSections: AppSection[] = ['users', 'products', 'inventory', 'variants', 'categories'];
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
    }
  }

  sectionTitle(): string {
    const titles: Record<AppSection, string> = {
      shop: 'Tienda', profile: 'Mi perfil', 'my-orders': 'Mis pedidos', users: 'Usuarios', products: 'Productos', inventory: 'Inventario',
      variants: 'Variantes', categories: 'Categorías',
    };
    return titles[this.activeSection()];
  }

  setSearch(event: Event): void {
    this.searchTerm.set((event.target as HTMLInputElement).value);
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
