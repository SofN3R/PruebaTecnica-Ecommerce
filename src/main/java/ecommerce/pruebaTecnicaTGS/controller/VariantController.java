package ecommerce.pruebaTecnicaTGS.controller;

import ecommerce.pruebaTecnicaTGS.dto.variant.CreateVariantRequest;
import ecommerce.pruebaTecnicaTGS.dto.variant.UpdateVariantRequest;
import ecommerce.pruebaTecnicaTGS.dto.variant.VariantResponse;
import ecommerce.pruebaTecnicaTGS.service.VariantService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/products/{productId}/variants")
public class VariantController {

    private final VariantService variantService;

    public VariantController(VariantService variantService) {
        this.variantService = variantService;
    }

    @GetMapping
    public List<VariantResponse> findByProduct(@PathVariable Long productId) {
        return variantService.findByProduct(productId);
    }

    @GetMapping("/{variantId}")
    public VariantResponse findById(
            @PathVariable Long productId,
            @PathVariable Long variantId
    ) {
        return variantService.findById(productId, variantId);
    }

    @PostMapping
    public ResponseEntity<VariantResponse> create(
            @PathVariable Long productId,
            @Valid @RequestBody CreateVariantRequest request
    ) {
        VariantResponse created = variantService.create(productId, request);
        URI location = URI.create("/api/products/" + productId + "/variants/" + created.id());
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{variantId}")
    public VariantResponse update(
            @PathVariable Long productId,
            @PathVariable Long variantId,
            @Valid @RequestBody UpdateVariantRequest request
    ) {
        return variantService.update(productId, variantId, request);
    }

    @DeleteMapping("/{variantId}")
    public ResponseEntity<Void> delete(
            @PathVariable Long productId,
            @PathVariable Long variantId
    ) {
        variantService.delete(productId, variantId);
        return ResponseEntity.noContent().build();
    }
}
