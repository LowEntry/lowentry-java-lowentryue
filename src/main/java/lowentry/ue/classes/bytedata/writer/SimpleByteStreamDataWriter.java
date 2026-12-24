package lowentry.ue.classes.bytedata.writer;


import lowentry.ue.classes.SimpleByteDataWriter;
import lowentry.ue.classes.internal.FastByteArrayOutputStream;


public class SimpleByteStreamDataWriter extends SimpleByteDataWriter
{
	protected final FastByteArrayOutputStream bytes = new FastByteArrayOutputStream();
	
	
	@Override
	public byte[] getBytes()
	{
		return bytes.toByteArray();
	}
	
	
	@Override
	public SimpleByteStreamDataWriter reset()
	{
		bytes.reset();
		return this;
	}
	
	
	@Override
	protected void addRawByte(byte value)
	{
		bytes.write(value);
	}
	
	@Override
	protected void addRawBytes(byte[] value)
	{
		if(value == null)
		{
			return;
		}
		bytes.write(value);
	}
	
	
	@Override
	protected void addingUnsafe(int count)
	{
		bytes.ensureAdditionalCapacity(count);
	}
	
	@Override
	protected void addRawByteUnsafe(byte value)
	{
		bytes.writeUnsafe(value);
	}
	
	@Override
	protected void addRawBytesUnsafe(byte[] value)
	{
		if(value == null)
		{
			return;
		}
		bytes.writeUnsafe(value);
	}
}
