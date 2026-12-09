export type UserRole = 'CUSTOMER' | 'EMPLOYEE';
export type UserStatus = 'ACTIVE' | 'INACTIVE';

export interface LoginRequest {
  username: string;
  password: string;
}

export interface LoginResponse {
  userId: number;
  email: string;
  numberIdentification: string;
  firstName: string;
  lastName: string;
  role: UserRole;
}

export interface ProductResponse {
  id: number;
  name: string;
  categoryId: number;
  categoryName: string;
  brand: string | null;
  description: string | null;
  price: number;
  availableStock: number;
  active: boolean;
}

export interface ProductRequest {
  name: string;
  categoryId: number;
  brand: string | null;
  description: string | null;
  price: number;
}

export interface CreateProductRequest extends ProductRequest {
  initialStock: number;
}

export interface CategoryResponse {
  id: number;
  code: string;
  name: string;
  description: string | null;
}

export interface CategoryRequest {
  code: string;
  name: string;
  description: string | null;
}

export interface VariantResponse {
  id: number;
  productId: number;
  sku: string;
  type: string | null;
  color: string | null;
  size: string | null;
  stock: number | null;
}

export interface VariantRequest {
  type: string | null;
  color: string | null;
  size: string | null;
}

export interface CreateVariantRequest extends VariantRequest {
  initialStock: number;
}

export interface CustomerProfileRequest {
  city: string | null;
  address: string | null;
}

export interface EmployeeProfileRequest {
  position: string;
  permissions: string | null;
}

export interface CustomerProfileResponse extends CustomerProfileRequest {
  frequentCustomer: boolean;
}

export interface EmployeeProfileResponse {
  position: string;
  permissions: string | null;
}

export interface UserResponse {
  id: number;
  numberIdentification: string;
  firstName: string;
  lastName: string;
  phoneNumber: string | null;
  email: string;
  status: UserStatus;
  role: UserRole;
  customerProfile: CustomerProfileResponse | null;
  employeeProfile: EmployeeProfileResponse | null;
  createdAt: string;
  updatedAt: string;
}

export interface CreateUserRequest {
  numberIdentification: string;
  firstName: string;
  lastName: string;
  password: string;
  phoneNumber: string | null;
  email: string;
  role: UserRole;
  customerProfile: CustomerProfileRequest | null;
  employeeProfile: EmployeeProfileRequest | null;
}

export interface UpdateUserRequest {
  firstName: string;
  lastName: string;
  password: string | null;
  phoneNumber: string | null;
  email: string;
  status: UserStatus;
  customerProfile: CustomerProfileRequest | null;
  employeeProfile: EmployeeProfileRequest | null;
}

export interface InventoryRow {
  productId: number;
  productName: string;
  sku: string;
  type: string | null;
  color: string | null;
  size: string | null;
  stock: number;
}

export interface CreateOrderItemRequest {
  variantId: number;
  quantity: number;
}

export interface CreateOrderRequest {
  userId: number;
  randomOrder: boolean;
  shippingCost: number;
  items?: CreateOrderItemRequest[];
}

export type OrderStatus = 'PENDING' | 'COMPLETED' | 'CANCELLED';

export interface UpdateOrderRequest {
  randomOrder: boolean;
  shippingCost: number;
  items: CreateOrderItemRequest[];
}

export interface OrderItemResponse {
  id: number;
  variantId: number;
  sku: string;
  productName: string;
  quantity: number;
  unitPriceAtPurchase: number;
  lineTotal: number;
}

export interface OrderResponse {
  id: number;
  orderNumber: string;
  createDate: string;
  status: string;
  userId: number;
  customerName: string;
  subtotal: number;
  total: number;
  shippingCost: number;
  discountPercentage: number;
  discountAmount: number;
  finalAmount: number;
  randomOrder: boolean;
  discount: OrderDiscountResponse | null;
  items: OrderItemResponse[];
}

export interface OrderDiscountResponse {
  id: number;
  discountType: string;
  discountPercentage: number;
  discountAmount: number;
  randomOrderDiscount: boolean;
  additionalDiscount: boolean;
  createdAt: string;
}

export interface AuditLogResponse {
  id: number;
  userId: number | null;
  userName: string | null;
  userEmail: string | null;
  action: string;
  entityName: string;
  entityId: number;
  createdAt: string;
  details: Record<string, unknown> | null;
}

export interface ActiveProductReportResponse {
  productId: number;
  productName: string;
  brand: string | null;
  price: number;
  categoryId: number;
  categoryName: string;
  totalStock: number;
}

export interface TopSellingProductReportResponse {
  productId: number;
  productName: string;
  brand: string | null;
  unitsSold: number;
  salesRevenue: number;
}

export interface FrequentCustomerReportResponse {
  userId: number;
  fullName: string;
  email: string;
  completedOrdersInLastThreeMonths: number;
}

export interface CartItem {
  variantId: number;
  productName: string;
  sku: string;
  variantLabel: string;
  unitPrice: number;
  quantity: number;
  stock: number;
}
