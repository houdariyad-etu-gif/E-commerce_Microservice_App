package net.riyad.customerservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

// Record : objet immuable qui recoit les proprietes qui commencent par customer.params
@ConfigurationProperties(prefix = "customer.params")
public record CustomerConfigParams(int x, int y) {
}
