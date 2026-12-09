package ecommerce.pruebaTecnicaTGS.service;

import ecommerce.pruebaTecnicaTGS.dto.report.ActiveProductReportResponse;
import ecommerce.pruebaTecnicaTGS.dto.report.FrequentCustomerReportResponse;
import ecommerce.pruebaTecnicaTGS.dto.report.TopSellingProductReportResponse;
import ecommerce.pruebaTecnicaTGS.model.OrderStatus;
import ecommerce.pruebaTecnicaTGS.repository.CustomerRepository;
import ecommerce.pruebaTecnicaTGS.repository.OrderItemRepository;
import ecommerce.pruebaTecnicaTGS.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

    @Mock
    private ProductRepository productRepository;
    @Mock
    private OrderItemRepository orderItemRepository;
    @Mock
    private CustomerRepository customerRepository;

    private ReportService reportService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-09T15:00:00Z"), ZoneOffset.UTC);
        reportService = new ReportService(
                productRepository, orderItemRepository, customerRepository, "America/Bogota", clock
        );
    }

    @Test
    void findActiveProductsReturnsProductRepositoryReport() {
        List<ActiveProductReportResponse> expected = List.of(new ActiveProductReportResponse(
                1L, "Marcador", "Sharpie", new BigDecimal("2500.00"), 3L, "Papelería", 6L
        ));
        when(productRepository.findActiveProductsReport()).thenReturn(expected);

        List<ActiveProductReportResponse> result = reportService.findActiveProducts();

        assertEquals(expected, result);
        verify(productRepository).findActiveProductsReport();
    }

    @Test
    void findTopSellingProductsRequestsFiveCompletedOrderResults() {
        List<TopSellingProductReportResponse> expected = List.of(new TopSellingProductReportResponse(
                2L, "Cuaderno", "Norma", 12L, new BigDecimal("36000.00")
        ));
        when(orderItemRepository.findTopSellingProducts(OrderStatus.COMPLETED, PageRequest.of(0, 5)))
                .thenReturn(expected);

        List<TopSellingProductReportResponse> result = reportService.findTopSellingProducts();

        assertEquals(expected, result);
        verify(orderItemRepository).findTopSellingProducts(OrderStatus.COMPLETED, PageRequest.of(0, 5));
    }

    @Test
    void findTopFrequentCustomersUsesThreeMonthWindowAndMinimumOfFiveOrders() {
        List<FrequentCustomerReportResponse> expected = List.of(
                new FrequentCustomerReportResponse(8L, "Ana Pérez", "ana@example.com", 6L)
        );
        LocalDateTime start = LocalDateTime.of(2026, 9, 9, 10, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 9, 10, 0);
        when(customerRepository.findTopFrequentCustomers(
                OrderStatus.COMPLETED, start, end, 5L, PageRequest.of(0, 5)
        )).thenReturn(expected);

        List<FrequentCustomerReportResponse> result = reportService.findTopFrequentCustomers();

        assertEquals(expected, result);
        verify(customerRepository).findTopFrequentCustomers(
                OrderStatus.COMPLETED, start, end, 5L, PageRequest.of(0, 5)
        );
    }
}
