package ecommerce.pruebaTecnicaTGS.service;

import ecommerce.pruebaTecnicaTGS.dto.variant.CreateVariantRequest;
import ecommerce.pruebaTecnicaTGS.dto.variant.UpdateVariantRequest;
import ecommerce.pruebaTecnicaTGS.dto.variant.VariantResponse;
import ecommerce.pruebaTecnicaTGS.model.Category;
import ecommerce.pruebaTecnicaTGS.model.Inventory;
import ecommerce.pruebaTecnicaTGS.model.Product;
import ecommerce.pruebaTecnicaTGS.model.Variant;
import ecommerce.pruebaTecnicaTGS.repository.InventoryRepository;
import ecommerce.pruebaTecnicaTGS.repository.ProductRepository;
import ecommerce.pruebaTecnicaTGS.repository.VariantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VariantServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private VariantRepository variantRepository;

    @Mock
    private InventoryRepository inventoryRepository;

    private VariantService variantService;

    @BeforeEach
    void setUp() {
        variantService = new VariantService(productRepository, variantRepository, inventoryRepository);
    }

    @Test
    void createGeneratesSkuAndSavesInitialInventory() {
        Product product = product(3L);
        when(productRepository.findById(3L)).thenReturn(Optional.of(product));
        doAnswer(invocation -> {
            Variant saved = invocation.getArgument(0);
            if (saved.getId() == null) {
                ReflectionTestUtils.setField(saved, "id", 8L);
            }
            return saved;
        }).when(variantRepository).saveAndFlush(any(Variant.class));
        doAnswer(invocation -> invocation.getArgument(0))
                .when(inventoryRepository).saveAndFlush(any(Inventory.class));

        VariantResponse result = variantService.create(3L,
                new CreateVariantRequest(" COLOR ", " Verde ", "Grande", 6));

        assertEquals(8L, result.id());
        assertEquals(3L, result.productId());
        assertEquals("P0003-V008", result.sku());
        assertEquals("COLOR", result.type());
        assertEquals("Verde", result.color());
        assertEquals(6, result.stock());
        verify(variantRepository, org.mockito.Mockito.times(2)).saveAndFlush(any(Variant.class));
        verify(inventoryRepository).saveAndFlush(any(Inventory.class));
    }

    @Test
    void findByProductReturnsVariantsWithStock() {
        VariantRepository.VariantView view = org.mockito.Mockito.mock(VariantRepository.VariantView.class);
        when(view.getId()).thenReturn(8L);
        when(view.getProductId()).thenReturn(3L);
        when(view.getSku()).thenReturn("P0003-V008");
        when(view.getType()).thenReturn("COLOR");
        when(view.getColor()).thenReturn("Verde");
        when(view.getSize()).thenReturn("Grande");
        when(view.getStock()).thenReturn(6);
        when(productRepository.existsById(3L)).thenReturn(true);
        when(variantRepository.findVariantViewsByProductId(3L)).thenReturn(List.of(view));

        List<VariantResponse> result = variantService.findByProduct(3L);

        assertEquals(1, result.size());
        assertEquals("P0003-V008", result.getFirst().sku());
        assertEquals(6, result.getFirst().stock());
    }

    @Test
    void findByIdReturnsVariantAndInventoryStock() {
        Variant variant = variant(3L, 8L, "P0003-V008", "COLOR", "Verde", "Grande");
        Inventory inventory = new Inventory(variant, 6);
        when(productRepository.existsById(3L)).thenReturn(true);
        when(variantRepository.findByIdAndProduct_Id(8L, 3L)).thenReturn(Optional.of(variant));
        when(inventoryRepository.findByVariant_Id(8L)).thenReturn(Optional.of(inventory));

        VariantResponse result = variantService.findById(3L, 8L);

        assertEquals("P0003-V008", result.sku());
        assertEquals("Verde", result.color());
        assertEquals(6, result.stock());
    }

    @Test
    void updateChangesAttributesButPreservesSkuAndStock() {
        Variant variant = variant(3L, 8L, "P0003-V008", "COLOR", "Verde", "Grande");
        Inventory inventory = new Inventory(variant, 6);
        when(productRepository.existsById(3L)).thenReturn(true);
        when(variantRepository.findByIdAndProduct_Id(8L, 3L)).thenReturn(Optional.of(variant));
        when(variantRepository.saveAndFlush(variant)).thenReturn(variant);
        when(inventoryRepository.findByVariant_Id(8L)).thenReturn(Optional.of(inventory));

        VariantResponse result = variantService.update(3L, 8L,
                new UpdateVariantRequest(" COLOR ", " Azul ", "Mediana"));

        assertEquals("P0003-V008", result.sku());
        assertEquals("COLOR", result.type());
        assertEquals("Azul", result.color());
        assertEquals("Mediana", result.size());
        assertEquals(6, result.stock());
        verify(variantRepository).saveAndFlush(variant);
    }

    @Test
    void deleteRemovesInventoryAndVariantButKeepsProduct() {
        Variant variant = variant(3L, 8L, "P0003-V008", "COLOR", "Verde", "Grande");
        Inventory inventory = new Inventory(variant, 6);
        when(productRepository.existsById(3L)).thenReturn(true);
        when(variantRepository.findByIdAndProduct_Id(8L, 3L)).thenReturn(Optional.of(variant));
        when(variantRepository.countOrderItemReferences(8L)).thenReturn(0L);
        when(inventoryRepository.findByVariant_Id(8L)).thenReturn(Optional.of(inventory));

        variantService.delete(3L, 8L);

        assertNull(ReflectionTestUtils.getField(variant, "inventory"));
        verify(inventoryRepository).delete(inventory);
        verify(inventoryRepository).flush();
        verify(variantRepository).delete(variant);
        verify(variantRepository).flush();
        verify(productRepository, never()).delete(any(Product.class));
    }

    @Test
    void deleteRejectsVariantReferencedByOrders() {
        Variant variant = variant(3L, 8L, "P0003-V008", "COLOR", "Verde", "Grande");
        when(productRepository.existsById(3L)).thenReturn(true);
        when(variantRepository.findByIdAndProduct_Id(8L, 3L)).thenReturn(Optional.of(variant));
        when(variantRepository.countOrderItemReferences(8L)).thenReturn(1L);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class, () -> variantService.delete(3L, 8L)
        );

        assertEquals(HttpStatus.CONFLICT.value(), exception.getStatusCode().value());
        verify(inventoryRepository, never()).findByVariant_Id(8L);
        verify(variantRepository, never()).delete(variant);
    }

    private Product product(Long id) {
        Product product = new Product("Marcador", org.mockito.Mockito.mock(Category.class),
                "Sharpie", "Permanente", new java.math.BigDecimal("2500.00"));
        ReflectionTestUtils.setField(product, "id", id);
        return product;
    }

    private Variant variant(Long productId, Long variantId, String sku, String type, String color, String size) {
        Variant variant = new Variant(product(productId), sku, type, color, size);
        ReflectionTestUtils.setField(variant, "id", variantId);
        return variant;
    }
}
