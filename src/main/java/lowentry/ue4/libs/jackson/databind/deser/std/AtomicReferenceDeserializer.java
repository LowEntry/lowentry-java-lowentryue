package lowentry.ue4.libs.jackson.databind.deser.std;


import lowentry.ue4.libs.jackson.databind.DeserializationConfig;
import lowentry.ue4.libs.jackson.databind.DeserializationContext;
import lowentry.ue4.libs.jackson.databind.JavaType;
import lowentry.ue4.libs.jackson.databind.JsonDeserializer;
import lowentry.ue4.libs.jackson.databind.deser.ValueInstantiator;
import lowentry.ue4.libs.jackson.databind.jsontype.TypeDeserializer;

import java.util.concurrent.atomic.AtomicReference;


public class AtomicReferenceDeserializer extends ReferenceTypeDeserializer<AtomicReference<Object>>
{
	private static final long serialVersionUID = 1L;

    /*
    /**********************************************************
    /* Life-cycle
    /**********************************************************
     */
	
	/**
	 * @since 2.9
	 */
	public AtomicReferenceDeserializer(JavaType fullType, ValueInstantiator inst, TypeDeserializer typeDeser, JsonDeserializer<?> deser)
	{
		super(fullType, inst, typeDeser, deser);
	}

    /*
    /**********************************************************
    /* Abstract method implementations
    /**********************************************************
     */
	
	@Override
	public AtomicReferenceDeserializer withResolved(TypeDeserializer typeDeser, JsonDeserializer<?> valueDeser)
	{
		return new AtomicReferenceDeserializer(_fullType, _valueInstantiator, typeDeser, valueDeser);
	}
	@Override
	public AtomicReference<Object> getNullValue(DeserializationContext ctxt)
	{
		return new AtomicReference<>();
	}
	
	@Override
	public Object getEmptyValue(DeserializationContext ctxt)
	{
		return new AtomicReference<>();
	}
	
	@Override
	public AtomicReference<Object> referenceValue(Object contents)
	{
		return new AtomicReference<>(contents);
	}
	
	@Override
	public Object getReferenced(AtomicReference<Object> reference)
	{
		return reference.get();
	}
	
	@Override // since 2.9
	public AtomicReference<Object> updateReference(AtomicReference<Object> reference, Object contents)
	{
		reference.set(contents);
		return reference;
	}
	
	@Override // since 2.9
	public Boolean supportsUpdate(DeserializationConfig config)
	{
		// yes; regardless of value deserializer reference itself may be updated
		return Boolean.TRUE;
	}
}
