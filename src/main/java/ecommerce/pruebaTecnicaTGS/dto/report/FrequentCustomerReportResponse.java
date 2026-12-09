package ecommerce.pruebaTecnicaTGS.dto.report;

public record FrequentCustomerReportResponse(
        Long userId,
        String fullName,
        String email,
        Long completedOrdersInLastThreeMonths
) {
}
