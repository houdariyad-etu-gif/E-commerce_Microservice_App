package net.riyad.customerservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
// @RefreshScope : le bean est recree quand on appelle actuator/refresh
// (mise a jour de la configuration sans redemarrer le service).
@RefreshScope
public class ConfigTestRestController {

    // @Value : injecte une propriete de configuration (global.params.p1)
    @Value("${global.params.p1:456}")
    private String p1;
    @Value("${global.params.p2:224}")
    private String p2;

    private final CustomerConfigParams customerConfigParams;

    public ConfigTestRestController(CustomerConfigParams customerConfigParams) {
        this.customerConfigParams = customerConfigParams;
    }

    @GetMapping("/testConfig1")
    public Map<String, String> configTest() {
        return Map.of("p1", p1, "p2", p2);
    }

    @GetMapping("/testConfig2")
    public CustomerConfigParams configTest2() {
        return customerConfigParams;
    }
}
