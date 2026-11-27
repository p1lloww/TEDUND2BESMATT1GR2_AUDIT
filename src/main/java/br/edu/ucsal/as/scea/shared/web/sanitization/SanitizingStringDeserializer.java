package br.edu.ucsal.as.scea.shared.web.sanitization;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.BeanProperty;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.deser.jdk.StringDeserializer;
import tools.jackson.databind.deser.std.StdScalarDeserializer;

/**
 * Reads JSON strings applying {@link TextSanitizer}, except on fields marked with
 * {@link NoSanitization} (GES-06).
 */
public class SanitizingStringDeserializer extends StdScalarDeserializer<String> {

    private final boolean sanitize;

    public SanitizingStringDeserializer() {
        this(true);
    }

    private SanitizingStringDeserializer(boolean sanitize) {
        super(String.class);
        this.sanitize = sanitize;
    }

    @Override
    public String deserialize(JsonParser parser, DeserializationContext context) {
        String value = StringDeserializer.instance.deserialize(parser, context);
        return sanitize ? TextSanitizer.sanitize(value) : value;
    }

    @Override
    public ValueDeserializer<?> createContextual(DeserializationContext context, BeanProperty property) {
        if (property != null && property.getAnnotation(NoSanitization.class) != null) {
            return new SanitizingStringDeserializer(false);
        }
        return this;
    }
}
