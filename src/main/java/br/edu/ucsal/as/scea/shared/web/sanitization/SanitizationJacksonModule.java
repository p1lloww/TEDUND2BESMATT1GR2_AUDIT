package br.edu.ucsal.as.scea.shared.web.sanitization;

import org.springframework.stereotype.Component;
import tools.jackson.databind.module.SimpleModule;

/**
 * Registers {@link SanitizingStringDeserializer} in Spring's JSON mapper (GES-06).
 * Spring Boot adds every {@code JacksonModule} bean automatically.
 */
@Component
public class SanitizationJacksonModule extends SimpleModule {

    public SanitizationJacksonModule() {
        super("scea-text-sanitization");
        addDeserializer(String.class, new SanitizingStringDeserializer());
    }
}
