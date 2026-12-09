package ecommerce.pruebaTecnicaTGS.service;

import ecommerce.pruebaTecnicaTGS.dto.variant.CreateVariantRequest;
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
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró el producto con id " + productId
                ));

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

    private String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
