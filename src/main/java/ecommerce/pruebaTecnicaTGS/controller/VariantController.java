package ecommerce.pruebaTecnicaTGS.controller;

import ecommerce.pruebaTecnicaTGS.dto.variant.CreateVariantRequest;
import ecommerce.pruebaTecnicaTGS.dto.variant.VariantResponse;
import ecommerce.pruebaTecnicaTGS.service.VariantService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequestMapping("/api/products/{productId}/variants")
public class VariantController {

    private final VariantService variantService;

    public VariantController(VariantService variantService) {
        this.variantService = variantService;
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
}
