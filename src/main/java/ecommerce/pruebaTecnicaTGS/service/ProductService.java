package ecommerce.pruebaTecnicaTGS.service;

import ecommerce.pruebaTecnicaTGS.dto.product.UpdateProductRequest;
import ecommerce.pruebaTecnicaTGS.dto.product.ProductResponse;
import ecommerce.pruebaTecnicaTGS.dto.product.CreateProductRequest;
import ecommerce.pruebaTecnicaTGS.model.Category;
import ecommerce.pruebaTecnicaTGS.model.Inventory;
import ecommerce.pruebaTecnicaTGS.model.Product;
import ecommerce.pruebaTecnicaTGS.model.Variant;
import ecommerce.pruebaTecnicaTGS.repository.CategoryRepository;
import ecommerce.pruebaTecnicaTGS.repository.InventoryRepository;
import ecommerce.pruebaTecnicaTGS.repository.ProductRepository;
import ecommerce.pruebaTecnicaTGS.repository.VariantRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final VariantRepository variantRepository;
    private final InventoryRepository inventoryRepository;

    public ProductService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository,
            VariantRepository variantRepository,
            InventoryRepository inventoryRepository
    ) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.variantRepository = variantRepository;
        this.inventoryRepository = inventoryRepository;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> findAll(String name, String brand, Long categoryId, Boolean active) {
        List<Product> products = productRepository.search(
                normalize(name), normalize(brand), categoryId
        );
        Map<Long, Long> stockByProductId = loadStock(products);

        return products.stream()
                .map(product -> toResponse(product, stockByProductId.getOrDefault(product.getId(), 0L)))
                .filter(response -> active == null || response.active() == active)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse findById(Long id) {
        Product product = getProduct(id);
        long stock = loadStock(List.of(product)).getOrDefault(product.getId(), 0L);
        return toResponse(product, stock);
    }

    public ProductResponse create(CreateProductRequest request) {
        Category category = getCategory(request.categoryId());
        Product product = new Product(
                request.name().trim(), category, normalize(request.brand()),
                normalize(request.description()), request.price()
        );

        Product savedProduct = productRepository.saveAndFlush(product);
        Variant defaultVariant = variantRepository.saveAndFlush(
                new Variant(savedProduct, SkuGenerator.defaultVariantSku(savedProduct.getId()), "DEFAULT", null, null)
        );
        inventoryRepository.saveAndFlush(new Inventory(defaultVariant, request.initialStock()));

        long stock = loadStock(List.of(savedProduct)).getOrDefault(savedProduct.getId(), 0L);
        return toResponse(savedProduct, stock);
    }

    public ProductResponse update(Long id, UpdateProductRequest request) {
        Product product = getProduct(id);
        Category category = getCategory(request.categoryId());
        product.update(
                request.name().trim(), category, normalize(request.brand()),
                normalize(request.description()), request.price()
        );

        Product savedProduct = productRepository.saveAndFlush(product);
        long stock = loadStock(List.of(savedProduct)).getOrDefault(savedProduct.getId(), 0L);
        return toResponse(savedProduct, stock);
    }

    public void delete(Long id) {
        Product product = getProduct(id);
        if (variantRepository.existsByProduct_Id(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El producto no se puede eliminar porque tiene variantes asociadas."
            );
        }
        productRepository.delete(product);
    }

    private Product getProduct(Long id) {
        return productRepository.findDetailedById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró el producto con id " + id
                ));
    }

    private Category getCategory(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró la categoría con id " + id
                ));
    }

    private Map<Long, Long> loadStock(Collection<Product> products) {
        if (products.isEmpty()) {
            return Map.of();
        }
        List<Long> productIds = products.stream().map(Product::getId).toList();
        Map<Long, Long> stockByProductId = new HashMap<>();
        inventoryRepository.sumStockByProductIds(productIds).forEach(
                result -> stockByProductId.put(result.getProductId(), result.getAvailableStock())
        );
        return stockByProductId;
    }

    private ProductResponse toResponse(Product product, long availableStock) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getCategory().getId(),
                product.getCategory().getName(),
                product.getBrand(),
                product.getDescription(),
                product.getPrice(),
                availableStock,
                availableStock > 0
        );
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
