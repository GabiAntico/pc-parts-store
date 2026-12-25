package io.github.gabiantico.pcpartsstore.shared.web;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import org.springframework.context.annotation.Configuration;

/** The API's description at {@code /v3/api-docs}, browsable at {@code /swagger-ui.html} (D-013). */
@Configuration(proxyBeanMethods = false)
@OpenAPIDefinition(
        info =
                @Info(
                        title = "PC Parts Store API",
                        version = "v1",
                        description =
                                "The store's catalog, cart, orders and back office. Payments go through the payment"
                                        + " orchestrator. The texts of the catalog and the test cards come in English or"
                                        + " Spanish, by Accept-Language.",
                        license = @License(name = "MIT", url = "https://opensource.org/license/mit")))
class OpenApiConfiguration {}
