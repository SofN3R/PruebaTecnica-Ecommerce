package ecommerce.pruebaTecnicaTGS.service;

import ecommerce.pruebaTecnicaTGS.dto.product.CreateProductRequest;
import ecommerce.pruebaTecnicaTGS.dto.product.ProductResponse;
import ecommerce.pruebaTecnicaTGS.dto.product.UpdateProductRequest;
import ecommerce.pruebaTecnicaTGS.model.Category;
import ecommerce.pruebaTecnicaTGS.model.Inventory;
import ecommerce.pruebaTecnicaTGS.model.Product;
import ecommerce.pruebaTecnicaTGS.model.Variant;
import ecommerce.pruebaTecnicaTGS.repository.CategoryRepository;
import ecommerce.pruebaTecnicaTGS.repository.InventoryRepository;
import ecommerce.pruebaTecnicaTGS.repository.ProductRepository;
import ecommerce.pruebaTecnicaTGS.repository.VariantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private VariantRepository variantRepository;

    @Mock
    private InventoryRepository inventoryRepository;

    private ProductService productService;

    @BeforeEach
    void setUp() {
        productService = new ProductService(
                productRepository, categoryRepository, variantRepository, inventoryRepository
        );
    }

    @Test
    void findAllFiltersByActiveAndAggregatesStock() {
        Category category = category(1L, "Papelería");
        Product inStock = product(10L, category, "Marcador", "Sharpie", "Permanente", "2500.00");
        Product outOfStock = product(11L, category, "Lápiz", "Faber", "Grafito", "800.00");
        when(productRepository.search("marc", "Sharpie", 1L)).thenReturn(List.of(inStock, outOfStock));
        when(inventoryRepository.sumStockByProductIds(List.of(10L, 11L)))
                .thenReturn(List.of(stock(10L, 4L)));

        List<ProductResponse> result = productService.findAll(" marc ", "Sharpie ", 1L, true);

        assertEquals(1, result.size());
        assertEquals(10L, result.getFirst().id());
        assertEquals(4L, result.getFirst().availableStock());
        assertTrue(result.getFirst().active());
        verify(productRepository).search("marc", "Sharpie", 1L);
    }

    @Test
    void findByIdReturnsProductWithCalculatedStock() {
        Category category = category(2L, "Oficina");
        Product product = product(20L, category, "Carpeta", "Norma", "Carpeta oficio", "5000.00");
        when(productRepository.findDetailedById(20L)).thenReturn(Optional.of(product));
        when(inventoryRepository.sumStockByProductIds(List.of(20L))).thenReturn(List.of(stock(20L, 0L)));

        ProductResponse result = productService.findById(20L);

        assertEquals(20L, result.id());
        assertEquals(0L, result.availableStock());
        assertFalse(result.active());
    }

    @Test
    void createPersistsProductDefaultVariantAndInitialInventory() {
        Category category = category(3L, "Papelería");
        when(categoryRepository.findById(3L)).thenReturn(Optional.of(category));
        doAnswer(invocation -> {
            Product saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 42L);
            return saved;
        }).when(productRepository).saveAndFlush(any(Product.class));
        doAnswer(invocation -> {
            Variant saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 7L);
            return saved;
        }).when(variantRepository).saveAndFlush(any(Variant.class));
        doAnswer(invocation -> invocation.getArgument(0))
                .when(inventoryRepository).saveAndFlush(any(Inventory.class));
        when(inventoryRepository.sumStockByProductIds(List.of(42L))).thenReturn(List.of(stock(42L, 5L)));

        ProductResponse result = productService.create(new CreateProductRequest(
                " Marcador ", 3L, " Sharpie ", " Permanente ", new BigDecimal("2500.00"), 5
        ));

        assertEquals(42L, result.id());
        assertEquals("Marcador", result.name());
        assertEquals(5L, result.availableStock());
        assertTrue(result.active());

        ArgumentCaptor<Variant> variantCaptor = ArgumentCaptor.forClass(Variant.class);
        verify(variantRepository).saveAndFlush(variantCaptor.capture());
        assertEquals("P00042-DEF", variantCaptor.getValue().getSku());
        assertEquals("DEFAULT", variantCaptor.getValue().getType());

        ArgumentCaptor<Inventory> inventoryCaptor = ArgumentCaptor.forClass(Inventory.class);
        verify(inventoryRepository).saveAndFlush(inventoryCaptor.capture());
        assertEquals(5, inventoryCaptor.getValue().getStock());
    }

    @Test
    void updateChangesEditableFieldsAndKeepsCalculatedStock() {
        Category oldCategory = category(1L, "Papelería");
        Category newCategory = category(2L, "Oficina");
        Product product = product(30L, oldCategory, "Cuaderno", "Norma", "Rayado", "4000.00");
        when(productRepository.findDetailedById(30L)).thenReturn(Optional.of(product));
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(newCategory));
        when(productRepository.saveAndFlush(product)).thenReturn(product);
        when(inventoryRepository.sumStockByProductIds(List.of(30L))).thenReturn(List.of(stock(30L, 8L)));

        ProductResponse result = productService.update(30L, new UpdateProductRequest(
                "Cuaderno universitario", 2L, "Norma", "100 hojas", new BigDecimal("6500.00")
        ));

        assertEquals("Cuaderno universitario", result.name());
        assertEquals(2L, result.categoryId());
        assertEquals("Oficina", result.categoryName());
        assertEquals(new BigDecimal("6500.00"), result.price());
        assertEquals(8L, result.availableStock());
        verify(productRepository).saveAndFlush(product);
    }

    @Test
    void deleteRejectsProductWithVariants() {
        Product product = product(40L, category(1L, "Papelería"), "Tijeras", "Maped", "Escolares", "3000.00");
        when(productRepository.findDetailedById(40L)).thenReturn(Optional.of(product));
        when(variantRepository.existsByProduct_Id(40L)).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> productService.delete(40L)
        );

        assertEquals(HttpStatus.CONFLICT.value(), exception.getStatusCode().value());
        verify(productRepository, never()).delete(product);
    }

    @Test
    void deleteRemovesProductWhenItHasNoVariants() {
        Product product = product(41L, category(1L, "Papelería"), "Borrador", "Pelikan", "Blanco", "500.00");
        when(productRepository.findDetailedById(41L)).thenReturn(Optional.of(product));
        when(variantRepository.existsByProduct_Id(41L)).thenReturn(false);

        productService.delete(41L);

        verify(productRepository).delete(product);
    }

    private Category category(Long id, String name) {
        Category category = new Category("TEST-" + id, name, null);
        ReflectionTestUtils.setField(category, "id", id);
        return category;
    }

    private Product product(Long id, Category category, String name, String brand, String description, String price) {
        Product product = new Product(name, category, brand, description, new BigDecimal(price));
        ReflectionTestUtils.setField(product, "id", id);
        return product;
    }

    private InventoryRepository.ProductStock stock(Long productId, Long availableStock) {
        return new InventoryRepository.ProductStock() {
            @Override
            public Long getProductId() {
                return productId;
            }

            @Override
            public Long getAvailableStock() {
                return availableStock;
            }
        };
    }
}
