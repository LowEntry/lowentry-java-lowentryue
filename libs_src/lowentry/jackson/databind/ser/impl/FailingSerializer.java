package lowentry.jackson.databind.ser.impl;

import java.io.IOException;
import java.lang.reflect.Type;

import lowentry.jackson.core.*;
import lowentry.jackson.databind.JavaType;
import lowentry.jackson.databind.JsonMappingException;
import lowentry.jackson.databind.JsonNode;
import lowentry.jackson.databind.SerializerProvider;
import lowentry.jackson.databind.jsonFormatVisitors.JsonFormatVisitorWrapper;
import lowentry.jackson.databind.ser.std.StdSerializer;

/**
 * Special bogus "serializer" that will throw
 * {@link JsonGenerationException} if its {@link #serialize}
 * gets invoked. Most commonly registered as handler for unknown types,
 * as well as for catching unintended usage (like trying to use null
 * as Map/Object key).
 */
@SuppressWarnings("serial")
public class FailingSerializer
    extends StdSerializer<Object>
{
    protected final String _msg;
    
    public FailingSerializer(String msg) {
        super(Object.class);
        _msg = msg;
    }
    
    @Override
    public void serialize(Object value, JsonGenerator jgen, SerializerProvider provider) throws IOException
    {
        throw new JsonGenerationException(_msg);
    }

    @Override
    public JsonNode getSchema(SerializerProvider provider, Type typeHint) throws JsonMappingException {
        return null;
    }
    
    @Override
    public void acceptJsonFormatVisitor(JsonFormatVisitorWrapper visitor, JavaType typeHint)
    {
        ;
    }
}
