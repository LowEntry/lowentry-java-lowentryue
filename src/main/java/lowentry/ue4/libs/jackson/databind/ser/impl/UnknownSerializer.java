package lowentry.ue4.libs.jackson.databind.ser.impl;


import lowentry.ue4.libs.jackson.core.JsonGenerator;
import lowentry.ue4.libs.jackson.core.JsonToken;
import lowentry.ue4.libs.jackson.core.type.WritableTypeId;
import lowentry.ue4.libs.jackson.databind.JavaType;
import lowentry.ue4.libs.jackson.databind.JsonMappingException;
import lowentry.ue4.libs.jackson.databind.JsonNode;
import lowentry.ue4.libs.jackson.databind.SerializationFeature;
import lowentry.ue4.libs.jackson.databind.SerializerProvider;
import lowentry.ue4.libs.jackson.databind.jsonFormatVisitors.JsonFormatVisitorWrapper;
import lowentry.ue4.libs.jackson.databind.jsontype.TypeSerializer;
import lowentry.ue4.libs.jackson.databind.ser.std.StdSerializer;

import java.io.IOException;
import java.lang.reflect.Type;


@SuppressWarnings("serial")
public class UnknownSerializer extends StdSerializer<Object>
{
	public UnknownSerializer()
	{
		super(Object.class);
	}

	/**
	 * @since 2.6
	 */
	public UnknownSerializer(Class<?> cls)
	{
		super(cls, false);
	}

	@Override
	public void serialize(Object value, JsonGenerator gen, SerializerProvider provider) throws IOException
	{
		// 27-Nov-2009, tatu: As per [JACKSON-201] may or may not fail...
		if(provider.isEnabled(SerializationFeature.FAIL_ON_EMPTY_BEANS))
		{
			failForEmpty(provider, value);
		}
		// But if it's fine, we'll just output empty JSON Object:
		gen.writeStartObject();
		gen.writeEndObject();
	}

	@Override
	public final void serializeWithType(Object value, JsonGenerator gen, SerializerProvider provider, TypeSerializer typeSer) throws IOException
	{
		if(provider.isEnabled(SerializationFeature.FAIL_ON_EMPTY_BEANS))
		{
			failForEmpty(provider, value);
		}
		WritableTypeId typeIdDef = typeSer.writeTypePrefix(gen, typeSer.typeId(value, JsonToken.START_OBJECT));
		typeSer.writeTypeSuffix(gen, typeIdDef);
	}

	@Override
	public boolean isEmpty(SerializerProvider provider, Object value)
	{
		return true;
	}

	@Override
	public JsonNode getSchema(SerializerProvider provider, Type typeHint) throws JsonMappingException
	{
		return null;
	}

	@Override
	public void acceptJsonFormatVisitor(JsonFormatVisitorWrapper visitor, JavaType typeHint) throws JsonMappingException
	{
		visitor.expectAnyFormat(typeHint);
	}

	protected void failForEmpty(SerializerProvider prov, Object value) throws JsonMappingException
	{
		prov.reportBadDefinition(handledType(), String.format("No serializer found for class %s and no properties discovered to create BeanSerializer (to avoid exception, disable SerializationFeature.FAIL_ON_EMPTY_BEANS)", value.getClass().getName()));
	}
}
