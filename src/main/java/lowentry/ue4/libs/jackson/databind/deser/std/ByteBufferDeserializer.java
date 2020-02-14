package lowentry.ue4.libs.jackson.databind.deser.std;


import lowentry.ue4.libs.jackson.core.JsonParser;
import lowentry.ue4.libs.jackson.databind.DeserializationContext;
import lowentry.ue4.libs.jackson.databind.util.ByteBufferBackedOutputStream;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;


public class ByteBufferDeserializer extends StdScalarDeserializer<ByteBuffer>
{
	private static final long serialVersionUID = 1L;

	protected ByteBufferDeserializer()
	{
		super(ByteBuffer.class);
	}

	@Override
	public ByteBuffer deserialize(JsonParser parser, DeserializationContext cx) throws IOException
	{
		byte[] b = parser.getBinaryValue();
		return ByteBuffer.wrap(b);
	}

	@Override
	public ByteBuffer deserialize(JsonParser jp, DeserializationContext ctxt, ByteBuffer intoValue) throws IOException
	{
		// Let's actually read in streaming manner...
		@SuppressWarnings("resource")
		OutputStream out = new ByteBufferBackedOutputStream(intoValue);
		jp.readBinaryValue(ctxt.getBase64Variant(), out);
		out.close();
		return intoValue;
	}
}
