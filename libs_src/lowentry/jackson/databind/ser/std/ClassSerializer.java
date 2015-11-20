package lowentry.jackson.databind.ser.std;

import java.io.IOException;
import java.lang.reflect.Type;

import lowentry.jackson.core.JsonGenerationException;
import lowentry.jackson.core.JsonGenerator;
import lowentry.jackson.databind.JavaType;
import lowentry.jackson.databind.JsonMappingException;
import lowentry.jackson.databind.JsonNode;
import lowentry.jackson.databind.SerializerProvider;
import lowentry.jackson.databind.jsonFormatVisitors.JsonFormatVisitorWrapper;

/**
 * Also: default bean access will not do much good with Class.class. But
 * we can just serialize the class name and that should be enough.
 */
@SuppressWarnings("serial")
public class ClassSerializer
    extends StdScalarSerializer<Class<?>>
{
    public ClassSerializer() { super(Class.class, false); }

    @Override
    public void serialize(Class<?> value, JsonGenerator jgen, SerializerProvider provider)
        throws IOException, JsonGenerationException
    {
        jgen.writeString(value.getName());
    }

    @Override
    public JsonNode getSchema(SerializerProvider provider, Type typeHint)
    {
        return createSchemaNode("string", true);
    }
    
    @Override
    public void acceptJsonFormatVisitor(JsonFormatVisitorWrapper visitor, JavaType typeHint)
            throws JsonMappingException
    {
        visitor.expectStringFormat(typeHint);
    }
}