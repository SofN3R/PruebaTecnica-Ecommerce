package ecommerce.pruebaTecnicaTGS.service;

import ecommerce.pruebaTecnicaTGS.dto.report.ActiveProductReportResponse;
import ecommerce.pruebaTecnicaTGS.dto.report.FrequentCustomerReportResponse;
import ecommerce.pruebaTecnicaTGS.dto.report.TopSellingProductReportResponse;
import ecommerce.pruebaTecnicaTGS.model.OrderStatus;
import ecommerce.pruebaTecnicaTGS.repository.CustomerRepository;
import ecommerce.pruebaTecnicaTGS.repository.OrderItemRepository;
import ecommerce.pruebaTecnicaTGS.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ReportService {

    private static final int TOP_REPORT_SIZE = 5;
    private static final int FREQUENT_CUSTOMER_MINIMUM_ORDERS = 5;

    private final ProductRepository productRepository;
    private final OrderItemRepository orderItemRepository;
    private final CustomerRepository customerRepository;
    private final Clock clock;
    private final ZoneId businessZone;

    public ReportService(
            ProductRepository productRepository,
            OrderItemRepository orderItemRepository,
            CustomerRepository customerRepository,
            @Value("${app.discounts.zone:America/Bogota}") String businessZone,
            Clock clock
    ) {
        this.productRepository = productRepository;
        this.orderItemRepository = orderItemRepository;
        this.customerRepository = customerRepository;
        this.businessZone = ZoneId.of(businessZone.trim());
        this.clock = clock;
    }

    public List<ActiveProductReportResponse> findActiveProducts() {
        return productRepository.findActiveProductsReport();
    }

    public List<TopSellingProductReportResponse> findTopSellingProducts() {
        return orderItemRepository.findTopSellingProducts(
                OrderStatus.COMPLETED,
                PageRequest.of(0, TOP_REPORT_SIZE)
        );
    }

    public List<FrequentCustomerReportResponse> findTopFrequentCustomers() {
        LocalDateTime now = LocalDateTime.now(clock.withZone(businessZone));
        LocalDateTime threeMonthsAgo = now.minusMonths(3);
        return customerRepository.findTopFrequentCustomers(
                OrderStatus.COMPLETED,
                threeMonthsAgo,
                now,
                FREQUENT_CUSTOMER_MINIMUM_ORDERS,
                PageRequest.of(0, TOP_REPORT_SIZE)
        );
    }
}
