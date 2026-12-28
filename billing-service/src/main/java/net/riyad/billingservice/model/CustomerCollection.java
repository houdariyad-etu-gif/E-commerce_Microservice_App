package net.riyad.billingservice.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

// Represente la reponse HAL de Spring Data REST :
// { "_embedded": { "customers": [ ... ] }, "page": { ... } }
@Getter @Setter
@JsonIgnoreProperties(ignoreUnknown = true)
public class CustomerCollection {

    @JsonProperty("_embedded")
    private Embedded embedded;

    public List<Customer> getContent() {
        if (embedded == null || embedded.getCustomers() == null) {
            return List.of();
        }
        return embedded.getCustomers();
    }

    @Getter @Setter
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Embedded {
        private List<Customer> customers;
    }
}
