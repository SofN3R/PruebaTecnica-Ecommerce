import { CurrencyPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, signal } from '@angular/core';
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

type AppSection = 'shop' | 'users' | 'products' | 'inventory' | 'variants' | 'categories';
type Notice = { kind: 'success' | 'error' | 'info'; text: string };

@Component({
  selector: 'app-root',
  imports: [ReactiveFormsModule, CurrencyPipe],
  templateUrl: './app.html',
})
export class App implements OnInit {
  readonly user = signal<LoginResponse | null>(null);
  readonly activeSection = signal<AppSection>('shop');
  readonly notice = signal<Notice | null>(null);
  readonly loading = signal(false);
  readonly searchTerm = signal('');
  readonly products = signal<ProductResponse[]>([]);
  readonly storeVariants = signal<Record<number, VariantResponse[]>>({});
  readonly cart = signal<CartItem[]>([]);
  readonly orderConfirmation = signal<OrderResponse | null>(null);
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

  readonly checkoutForm = new FormGroup({
    shippingCost: new FormControl(0, {
      nonNullable: true,
      validators: [Validators.required, Validators.min(0)],
    }),
  });

  constructor(private readonly api: ApiService) {}

  ngOnInit(): void {
    this.api.currentUser().subscribe({
      next: (user) => {
        this.user.set(user);
        this.loadShopProducts();
      },
      error: () => this.user.set(null),
    });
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
    this.notice.set(null);
  }

  goTo(section: AppSection): void {
    if (section !== 'shop' && this.user()?.role !== 'EMPLOYEE') {
      this.activeSection.set('shop');
      return;
    }
    this.activeSection.set(section);
    this.notice.set(null);
    switch (section) {
      case 'shop':
        this.loadShopProducts();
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
      shop: 'Tienda', users: 'Usuarios', products: 'Productos', inventory: 'Inventario',
      variants: 'Variantes', categories: 'Categorías',
    };
    return titles[this.activeSection()];
  }

  setSearch(event: Event): void {
    this.searchTerm.set((event.target as HTMLInputElement).value);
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
    this.checkoutForm.markAllAsTouched();
    if (!user || this.cart().length === 0 || this.checkoutForm.invalid) return;

    const request: CreateOrderRequest = {
      userId: user.userId,
      randomOrder: false,
      shippingCost: this.checkoutForm.controls.shippingCost.value,
      items: this.cart().map((item) => ({ variantId: item.variantId, quantity: item.quantity })),
    };
    this.loading.set(true);
    this.notice.set(null);
    this.api.createOrder(request).subscribe({
      next: (order) => {
        this.loading.set(false);
        this.cart.set([]);
        this.orderConfirmation.set(order);
        this.setNotice('success', `Pedido ${order.orderNumber} creado correctamente.`);
        this.loadShopProducts();
      },
      error: (error: unknown) => this.operationFailed(error, 'No se pudo crear el pedido. Revisa las existencias e inténtalo de nuevo.'),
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
