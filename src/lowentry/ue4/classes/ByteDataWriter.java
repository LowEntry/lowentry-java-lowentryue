package lowentry.ue4.classes;


import java.io.ByteArrayOutputStream;
import java.util.Collection;

import lowentry.ue4.library.LowEntry;


/**
 * This class is NOT thread safe!
 */
public class ByteDataWriter
{
	protected final ByteArrayOutputStream	bytes	= new ByteArrayOutputStream();
	
	
	public byte[] getBytes()
	{
		return bytes.toByteArray();
	}
	
	
	protected void addRawBytes(byte... value)
	{
		if(value == null)
		{
			return;
		}
		
		try
		{
			bytes.write(value);
		}
		catch(Throwable e)
		{
		}
	}
	
	
	public ByteDataWriter add(byte value)
	{
		addByte(value);
		return this;
	}
	public ByteDataWriter add(int value)
	{
		addInteger(value);
		return this;
	}
	public ByteDataWriter add(long value)
	{
		addLong(value);
		return this;
	}
	public ByteDataWriter add(float value)
	{
		addFloat(value);
		return this;
	}
	public ByteDataWriter add(double value)
	{
		addDouble(value);
		return this;
	}
	public ByteDataWriter add(boolean value)
	{
		addBoolean(value);
		return this;
	}
	public ByteDataWriter add(String value)
	{
		addStringUtf8(value);
		return this;
	}
	
	public ByteDataWriter add(byte[] value)
	{
		addByteArray(value);
		return this;
	}
	public ByteDataWriter add(int[] value)
	{
		addIntegerArray(value);
		return this;
	}
	public ByteDataWriter add(long[] value)
	{
		addLongArray(value);
		return this;
	}
	public ByteDataWriter add(float[] value)
	{
		addFloatArray(value);
		return this;
	}
	public ByteDataWriter add(double[] value)
	{
		addDoubleArray(value);
		return this;
	}
	public ByteDataWriter add(boolean[] value)
	{
		addBooleanArray(value);
		return this;
	}
	public ByteDataWriter add(String[] value)
	{
		addStringUtf8Array(value);
		return this;
	}
	
	@SuppressWarnings("unchecked")
	public ByteDataWriter add(Collection<?> value)
	{
		if((value == null) || (value.size() <= 0))
		{
			addInteger(0);
		}
		
		Object object = value.iterator().next();
		if(object instanceof Byte)
		{
			addByteArray((Collection<Byte>) value);
		}
		else if(object instanceof Integer)
		{
			addIntegerArray((Collection<Integer>) value);
		}
		else if(object instanceof Long)
		{
			addLongArray((Collection<Long>) value);
		}
		else if(object instanceof Float)
		{
			addFloatArray((Collection<Float>) value);
		}
		else if(object instanceof Double)
		{
			addDoubleArray((Collection<Double>) value);
		}
		else if(object instanceof Boolean)
		{
			addBooleanArray((Collection<Boolean>) value);
		}
		else if(object instanceof String)
		{
			addStringUtf8Array((Collection<String>) value);
		}
		else
		{
			addInteger(0);
		}
		
		return this;
	}
	
	
	public ByteDataWriter addByte(byte value)
	{
		addRawBytes(value);
		return this;
	}
	public ByteDataWriter addInteger(int value)
	{
		addRawBytes(LowEntry.integerToBytes(value));
		return this;
	}
	public ByteDataWriter addLong(long value)
	{
		addRawBytes(LowEntry.longToBytes(value));
		return this;
	}
	public ByteDataWriter addFloat(float value)
	{
		addRawBytes(LowEntry.floatToBytes(value));
		return this;
	}
	public ByteDataWriter addDouble(double value)
	{
		addRawBytes(LowEntry.doubleToBytes(value));
		return this;
	}
	public ByteDataWriter addBoolean(boolean value)
	{
		addRawBytes(LowEntry.booleanToBytes(value));
		return this;
	}
	public ByteDataWriter addStringUtf8(String value)
	{
		addByteArray(LowEntry.stringToBytesUtf8(value));
		return this;
	}
	
	
	public ByteDataWriter addByteArray(byte[] value)
	{
		if(value == null)
		{
			addInteger(0);
			return this;
		}
		
		addInteger(value.length);
		addRawBytes(value);
		return this;
	}
	public ByteDataWriter addIntegerArray(int[] value)
	{
		if(value == null)
		{
			addInteger(0);
			return this;
		}
		
		addInteger(value.length);
		for(int v : value)
		{
			addInteger(v);
		}
		return this;
	}
	public ByteDataWriter addLongArray(long[] value)
	{
		if(value == null)
		{
			addInteger(0);
			return this;
		}
		
		addInteger(value.length);
		for(long v : value)
		{
			addLong(v);
		}
		return this;
	}
	public ByteDataWriter addFloatArray(float[] value)
	{
		if(value == null)
		{
			addInteger(0);
			return this;
		}
		
		addInteger(value.length);
		for(float v : value)
		{
			addFloat(v);
		}
		return this;
	}
	public ByteDataWriter addDoubleArray(double[] value)
	{
		if(value == null)
		{
			addInteger(0);
			return this;
		}
		
		addInteger(value.length);
		for(double v : value)
		{
			addDouble(v);
		}
		return this;
	}
	public ByteDataWriter addBooleanArray(boolean[] value)
	{
		if(value == null)
		{
			addInteger(0);
			return this;
		}
		
		addInteger(value.length);
		for(boolean v : value)
		{
			addBoolean(v);
		}
		return this;
	}
	public ByteDataWriter addStringUtf8Array(String[] value)
	{
		if(value == null)
		{
			addInteger(0);
			return this;
		}
		
		addInteger(value.length);
		for(String v : value)
		{
			addStringUtf8(v);
		}
		return this;
	}
	
	
	public ByteDataWriter addByteArray(Collection<Byte> value)
	{
		if(value == null)
		{
			addInteger(0);
			return this;
		}
		
		addInteger(value.size());
		for(byte v : value)
		{
			addByte(v);
		}
		return this;
	}
	public ByteDataWriter addIntegerArray(Collection<Integer> value)
	{
		if(value == null)
		{
			addInteger(0);
			return this;
		}
		
		addInteger(value.size());
		for(int v : value)
		{
			addInteger(v);
		}
		return this;
	}
	public ByteDataWriter addLongArray(Collection<Long> value)
	{
		if(value == null)
		{
			addInteger(0);
			return this;
		}
		
		addInteger(value.size());
		for(long v : value)
		{
			addLong(v);
		}
		return this;
	}
	public ByteDataWriter addFloatArray(Collection<Float> value)
	{
		if(value == null)
		{
			addInteger(0);
			return this;
		}
		
		addInteger(value.size());
		for(float v : value)
		{
			addFloat(v);
		}
		return this;
	}
	public ByteDataWriter addDoubleArray(Collection<Double> value)
	{
		if(value == null)
		{
			addInteger(0);
			return this;
		}
		
		addInteger(value.size());
		for(double v : value)
		{
			addDouble(v);
		}
		return this;
	}
	public ByteDataWriter addBooleanArray(Collection<Boolean> value)
	{
		if(value == null)
		{
			addInteger(0);
			return this;
		}
		
		addInteger(value.size());
		for(boolean v : value)
		{
			addBoolean(v);
		}
		return this;
	}
	public ByteDataWriter addStringUtf8Array(Collection<String> value)
	{
		if(value == null)
		{
			addInteger(0);
			return this;
		}
		
		addInteger(value.size());
		for(String v : value)
		{
			addStringUtf8(v);
		}
		return this;
	}
}
