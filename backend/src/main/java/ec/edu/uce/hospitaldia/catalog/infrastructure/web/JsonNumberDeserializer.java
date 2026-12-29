package ec.edu.uce.hospitaldia.catalog.infrastructure.web;

import java.math.BigDecimal;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.std.StdDeserializer;

/** Reads a JSON number and rejects a text such as {@code "2500"}, which Jackson converts by default. */
class JsonNumberDeserializer extends StdDeserializer<BigDecimal> {

    JsonNumberDeserializer() {
        super(BigDecimal.class);
    }

    @Override
    public BigDecimal deserialize(JsonParser parser, DeserializationContext context) {
        if (!parser.currentToken().isNumeric()) {
            return (BigDecimal) context.handleUnexpectedToken(getValueType(context), parser);
        }
        return parser.getDecimalValue();
    }
}
