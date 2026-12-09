package ecommerce.pruebaTecnicaTGS.service;

import java.util.UUID;

/** Generates internal SKUs after the relevant database identifiers are available. */
public final class SkuGenerator {

    private SkuGenerator() {
    }

    public static String defaultVariantSku(Long productId) {
        return productPrefix(productId) + "-DEF";
    }

    public static String variantSku(Long productId, Long variantId) {
        return productPrefix(productId) + "-V00" + variantId;
    }

    public static String temporarySku(Long productId) {
        return productPrefix(productId) + "-TMP-" + UUID.randomUUID();
    }

    private static String productPrefix(Long productId) {
        return "P000" + productId;
    }
}
