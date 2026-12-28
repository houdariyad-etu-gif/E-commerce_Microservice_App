package net.riyad.billingservice.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

// Represente la reponse HAL de Spring Data REST :
// { "_embedded": { "products": [ ... ] }, "page": { ... } }
@Getter @Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class ProductCollection {

    @JsonProperty("_embedded")
    private Embedded embedded;

    public List<Product> getContent() {
        if (embedded == null || embedded.getProducts() == null) {
            return List.of();
        }
        return embedded.getProducts();
    }

    @Getter @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Embedded {
        private List<Product> products;
    }
}
