package ecommerce.pruebaTecnicaTGS.controller;

import ecommerce.pruebaTecnicaTGS.dto.report.ActiveProductReportResponse;
import ecommerce.pruebaTecnicaTGS.dto.report.FrequentCustomerReportResponse;
import ecommerce.pruebaTecnicaTGS.dto.report.TopSellingProductReportResponse;
import ecommerce.pruebaTecnicaTGS.service.ReportService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/active-products")
    public List<ActiveProductReportResponse> findActiveProducts() {
        return reportService.findActiveProducts();
    }

    @GetMapping("/top-selling-products")
    public List<TopSellingProductReportResponse> findTopSellingProducts() {
        return reportService.findTopSellingProducts();
    }

    @GetMapping("/frequent-customers")
    public List<FrequentCustomerReportResponse> findTopFrequentCustomers() {
        return reportService.findTopFrequentCustomers();
    }
}
