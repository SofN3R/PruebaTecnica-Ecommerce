package ecommerce.pruebaTecnicaTGS.service;

import ecommerce.pruebaTecnicaTGS.dto.variant.CreateVariantRequest;
import ecommerce.pruebaTecnicaTGS.dto.variant.UpdateVariantRequest;
import ecommerce.pruebaTecnicaTGS.dto.variant.VariantResponse;
import ecommerce.pruebaTecnicaTGS.model.Inventory;
import ecommerce.pruebaTecnicaTGS.model.Product;
import ecommerce.pruebaTecnicaTGS.model.Variant;
import ecommerce.pruebaTecnicaTGS.repository.InventoryRepository;
import ecommerce.pruebaTecnicaTGS.repository.ProductRepository;
import ecommerce.pruebaTecnicaTGS.repository.VariantRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Transactional
public class VariantService {

    private final ProductRepository productRepository;
    private final VariantRepository variantRepository;
    private final InventoryRepository inventoryRepository;

    public VariantService(
            ProductRepository productRepository,
            VariantRepository variantRepository,
            InventoryRepository inventoryRepository
    ) {
        this.productRepository = productRepository;
        this.variantRepository = variantRepository;
        this.inventoryRepository = inventoryRepository;
    }

    public VariantResponse create(Long productId, CreateVariantRequest request) {
        Product product = getProduct(productId);

        Variant variant = variantRepository.saveAndFlush(
                new Variant(
                        product,
                        SkuGenerator.temporarySku(productId),
                        normalize(request.type()),
                        normalize(request.color()),
                        normalize(request.size())
                )
        );
        variant.updateSku(SkuGenerator.variantSku(productId, variant.getId()));
        Variant savedVariant = variantRepository.saveAndFlush(variant);
        Inventory inventory = inventoryRepository.saveAndFlush(
                new Inventory(savedVariant, request.initialStock())
        );

        return new VariantResponse(
                savedVariant.getId(), productId, savedVariant.getSku(), savedVariant.getType(),
                savedVariant.getColor(), savedVariant.getSize(), inventory.getStock()
        );
    }

    @Transactional(readOnly = true)
    public List<VariantResponse> findByProduct(Long productId) {
        requireProduct(productId);
        return variantRepository.findVariantViewsByProductId(productId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public VariantResponse findById(Long productId, Long variantId) {
        Variant variant = getVariant(productId, variantId);
        return toResponse(variant);
    }

    public VariantResponse update(Long productId, Long variantId, UpdateVariantRequest request) {
        Variant variant = getVariant(productId, variantId);
        variant.updateAttributes(
                normalize(request.type()),
                normalize(request.color()),
                normalize(request.size())
        );
        Variant savedVariant = variantRepository.saveAndFlush(variant);
        return toResponse(savedVariant);
    }

    public void delete(Long productId, Long variantId) {
        Variant variant = getVariant(productId, variantId);
        if (variantRepository.countOrderItemReferences(variantId) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "No se puede eliminar la variante porque está asociada a órdenes existentes."
            );
        }

        inventoryRepository.findByVariant_Id(variantId).ifPresent(inventory -> {
            variant.setInventory(null);
            inventoryRepository.delete(inventory);
            inventoryRepository.flush();
        });

        variantRepository.delete(variant);
        variantRepository.flush();
    }

    private Product getProduct(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró el producto con id " + productId
                ));
    }

    private void requireProduct(Long productId) {
        if (!productRepository.existsById(productId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "No se encontró el producto con id " + productId
            );
        }
    }

    private Variant getVariant(Long productId, Long variantId) {
        requireProduct(productId);
        return variantRepository.findByIdAndProduct_Id(variantId, productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No se encontró la variante " + variantId + " para el producto " + productId
                ));
    }

    private VariantResponse toResponse(Variant variant) {
        Integer stock = inventoryRepository.findByVariant_Id(variant.getId())
                .map(Inventory::getStock)
                .orElse(0);
        return new VariantResponse(
                variant.getId(), variant.getProduct().getId(), variant.getSku(), variant.getType(),
                variant.getColor(), variant.getSize(), stock
        );
    }

    private VariantResponse toResponse(VariantRepository.VariantView view) {
        return new VariantResponse(
                view.getId(), view.getProductId(), view.getSku(), view.getType(), view.getColor(),
                view.getSize(), view.getStock()
        );
    }

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
