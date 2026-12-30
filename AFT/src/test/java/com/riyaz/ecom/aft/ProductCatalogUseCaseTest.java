package com.riyaz.ecom.aft;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;

import java.net.http.HttpResponse;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("product-catalog")
class ProductCatalogUseCaseTest {
    @Test
    void productsCanBeBrowsedWithPagingAndSorting() throws Exception {
        HttpResponse<String> response = HttpTestClient.get(
                AftConfig.CATALOG_URL, "/search/all?page=0&size=5&sortBy=id&ascending=true");

        assertEquals(200, response.statusCode());
        JsonNode page = HttpTestClient.parseJson(response.body());
        assertTrue(page.path("content").isArray(), "Paged browse response should contain product content");
        assertTrue(page.path("size").asInt() <= 5, "Browse endpoint should honor the requested page size");
    }

    @Test
    void productsCanBeSearchedByName() throws Exception {
        HttpResponse<String> response = HttpTestClient.get(
                AftConfig.CATALOG_URL, "/search?q=aft&page=0&size=5");

        assertEquals(200, response.statusCode());
        assertTrue(HttpTestClient.parseJson(response.body()).path("content").isArray(),
                "Search response should contain paged product content");
    }

    @Test
    void configuredProductCanBeOpenedForItsDetails() throws Exception {
        String productId = System.getProperty("aft.product.id");
        if (productId == null || productId.isBlank()) {
            productId = System.getenv("AFT_PRODUCT_ID");
        }
        Assumptions.assumeTrue(productId != null && !productId.isBlank(),
                "Set AFT_PRODUCT_ID to run the product details use case");

        HttpResponse<String> response = HttpTestClient.get(
                AftConfig.CATALOG_URL, "/products/" + productId);

        assertEquals(200, response.statusCode());
        assertTrue(HttpTestClient.parseJson(response.body()).path("name").isTextual(),
                "Product details should include a product name");
    }

    @Test
    void categoriesCanBeListed() throws Exception {
        HttpResponse<String> response = HttpTestClient.get(AftConfig.CATALOG_URL, "/categories");
        assertEquals(200, response.statusCode());
        assertTrue(HttpTestClient.parseJson(response.body()).isArray());
    }
}
