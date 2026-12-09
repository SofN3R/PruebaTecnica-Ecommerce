import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  CategoryRequest,
  CategoryResponse,
  AuditLogResponse,
  ActiveProductReportResponse,
  CreateOrderRequest,
  OrderResponse,
  CreateProductRequest,
  CreateUserRequest,
  CreateVariantRequest,
  OrderStatus,
  UpdateOrderRequest,
  LoginRequest,
  LoginResponse,
  ProductRequest,
  ProductResponse,
  UpdateUserRequest,
  UserResponse,
  VariantRequest,
  VariantResponse,
  TopSellingProductReportResponse,
  FrequentCustomerReportResponse,
} from './api.models';

@Injectable({ providedIn: 'root' })
export class ApiService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api';

  login(request: LoginRequest): Observable<LoginResponse> {
    return this.http.post<LoginResponse>(`${this.baseUrl}/auth/login`, request, {
      withCredentials: true,
    });
  }

  currentUser(): Observable<LoginResponse> {
    return this.http.get<LoginResponse>(`${this.baseUrl}/auth/me`, {
      withCredentials: true,
    });
  }

  logout(): Observable<void> {
    return this.http.post<void>(`${this.baseUrl}/auth/logout`, {}, {
      withCredentials: true,
    });
  }

  products(active?: boolean): Observable<ProductResponse[]> {
    let params = new HttpParams();
    if (active !== undefined) {
      params = params.set('active', active);
    }
    return this.http.get<ProductResponse[]>(`${this.baseUrl}/products`, { params });
  }

  createOrder(request: CreateOrderRequest): Observable<OrderResponse> {
    return this.http.post<OrderResponse>(`${this.baseUrl}/orders`, request);
  }

  orders(userId?: number, status?: string): Observable<OrderResponse[]> {
    let params = new HttpParams();
    if (userId !== undefined) params = params.set('userId', userId);
    if (status) params = params.set('status', status);
    return this.http.get<OrderResponse[]>(`${this.baseUrl}/orders`, { params });
  }

  order(id: number): Observable<OrderResponse> {
    return this.http.get<OrderResponse>(`${this.baseUrl}/orders/${id}`);
  }

  updateOrder(id: number, request: UpdateOrderRequest): Observable<OrderResponse> {
    return this.http.put<OrderResponse>(`${this.baseUrl}/orders/${id}`, request);
  }

  updateOrderStatus(id: number, status: OrderStatus): Observable<OrderResponse> {
    return this.http.put<OrderResponse>(`${this.baseUrl}/orders/${id}/status`, { status });
  }

  cancelOrder(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/orders/${id}`);
  }

  createProduct(request: CreateProductRequest): Observable<ProductResponse> {
    return this.http.post<ProductResponse>(`${this.baseUrl}/products`, request);
  }

  updateProduct(id: number, request: ProductRequest): Observable<ProductResponse> {
    return this.http.put<ProductResponse>(`${this.baseUrl}/products/${id}`, request);
  }

  deleteProduct(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/products/${id}`);
  }

  categories(): Observable<CategoryResponse[]> {
    return this.http.get<CategoryResponse[]>(`${this.baseUrl}/categories`);
  }

  createCategory(request: CategoryRequest): Observable<CategoryResponse> {
    return this.http.post<CategoryResponse>(`${this.baseUrl}/categories`, request);
  }

  updateCategory(id: number, request: CategoryRequest): Observable<CategoryResponse> {
    return this.http.put<CategoryResponse>(`${this.baseUrl}/categories/${id}`, request);
  }

  deleteCategory(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/categories/${id}`);
  }

  variants(productId: number): Observable<VariantResponse[]> {
    return this.http.get<VariantResponse[]>(`${this.baseUrl}/products/${productId}/variants`);
  }

  createVariant(productId: number, request: CreateVariantRequest): Observable<VariantResponse> {
    return this.http.post<VariantResponse>(`${this.baseUrl}/products/${productId}/variants`, request);
  }

  updateVariant(productId: number, variantId: number, request: VariantRequest): Observable<VariantResponse> {
    return this.http.put<VariantResponse>(
      `${this.baseUrl}/products/${productId}/variants/${variantId}`,
      request,
    );
  }

  deleteVariant(productId: number, variantId: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/products/${productId}/variants/${variantId}`);
  }

  users(): Observable<UserResponse[]> {
    return this.http.get<UserResponse[]>(`${this.baseUrl}/users`);
  }

  auditLogs(): Observable<AuditLogResponse[]> {
    return this.http.get<AuditLogResponse[]>(`${this.baseUrl}/audit-logs`);
  }

  activeProductsReport(): Observable<ActiveProductReportResponse[]> {
    return this.http.get<ActiveProductReportResponse[]>(`${this.baseUrl}/reports/active-products`);
  }

  topSellingProductsReport(): Observable<TopSellingProductReportResponse[]> {
    return this.http.get<TopSellingProductReportResponse[]>(`${this.baseUrl}/reports/top-selling-products`);
  }

  frequentCustomersReport(): Observable<FrequentCustomerReportResponse[]> {
    return this.http.get<FrequentCustomerReportResponse[]>(`${this.baseUrl}/reports/frequent-customers`);
  }

  createUser(request: CreateUserRequest): Observable<UserResponse> {
    return this.http.post<UserResponse>(`${this.baseUrl}/users`, request);
  }

  updateUser(id: number, request: UpdateUserRequest): Observable<UserResponse> {
    return this.http.put<UserResponse>(`${this.baseUrl}/users/${id}`, request);
  }

  deleteUser(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/users/${id}`);
  }
}
