package es.safareyes.parkingapp.validaciones;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

public class DeserializadorIdUsuario extends ValueDeserializer<Long> {

    @Override
    public Long deserialize(JsonParser parser, DeserializationContext contexto) throws JacksonException {
        if (!parser.hasToken(JsonToken.VALUE_NUMBER_INT)) {
            return contexto.reportInputMismatch(Long.class, "El identificador del usuario debe ser un número entero");
        }
        return parser.getLongValue();
    }
}
