package ecommerce.pruebaTecnicaTGS.dto.variant;

public record VariantResponse(
        Long id,
        Long productId,
        String sku,
        String type,
        String color,
        String size,
        Integer stock
) {
}
