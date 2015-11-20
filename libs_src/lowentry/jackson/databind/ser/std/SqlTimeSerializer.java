package lowentry.jackson.databind.ser.std;

import java.io.IOException;
import java.lang.reflect.Type;

import lowentry.jackson.core.JsonGenerator;
import lowentry.jackson.databind.JavaType;
import lowentry.jackson.databind.JsonMappingException;
import lowentry.jackson.databind.JsonNode;
import lowentry.jackson.databind.SerializerProvider;
import lowentry.jackson.databind.annotation.JacksonStdImpl;
import lowentry.jackson.databind.jsonFormatVisitors.JsonFormatVisitorWrapper;
import lowentry.jackson.databind.jsonFormatVisitors.JsonStringFormatVisitor;
import lowentry.jackson.databind.jsonFormatVisitors.JsonValueFormat;

@JacksonStdImpl
@SuppressWarnings("serial")
public class SqlTimeSerializer
    extends StdScalarSerializer<java.sql.Time>
{
    public SqlTimeSerializer() { super(java.sql.Time.class); }

    @Override
    public void serialize(java.sql.Time value, JsonGenerator jgen, SerializerProvider provider) throws IOException
    {
        jgen.writeString(value.toString());
    }

    @Override
    public JsonNode getSchema(SerializerProvider provider, Type typeHint) {
        return createSchemaNode("string", true);
    }
    
    @Override
    public void acceptJsonFormatVisitor(JsonFormatVisitorWrapper visitor, JavaType typeHint)
            throws JsonMappingException
    {
        JsonStringFormatVisitor v2 = (visitor == null) ? null : visitor.expectStringFormat(typeHint);
        if (v2 != null) {
            v2.format(JsonValueFormat.DATE_TIME);
        }
    }
}