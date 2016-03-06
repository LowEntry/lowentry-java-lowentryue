package lowentry.ue4.classes;


import java.io.ByteArrayOutputStream;
import java.util.Collection;
import java.util.Iterator;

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
	
	
	/**
	 * Makes it possible to reuse a ByteDataWriter's allocated buffer.
	 */
	public ByteDataWriter reset()
	{
		bytes.reset();
		return this;
	}
	
	
	protected void addRawByte(byte value)
	{
		try
		{
			bytes.write(value);
		}
		catch(Throwable e)
		{
		}
	}
	protected void addRawBytes(byte[] value)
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
	
	/**
	 * It is highly recommended to use the fully named functions (like addByteArray(), addIntegerArray(), etc) for adding Collections.<br>
	 * <br>
	 * The reason for this is because of Java's type erasure, see this function's code to see what I mean.<br>
	 * <br>
	 * This function gets the type of the given Collection by retrieving the items and by then trying to identify what type it is.<br>
	 * <br>
	 * This method will perform unexpected behavior if the given Collection only contains null values, it will treat the Collection as empty then.
	 */
	@SuppressWarnings("unchecked")
	public ByteDataWriter add(Collection<?> value)
	{
		if(value == null)
		{
			addUinteger(0);
			return this;
		}
		
		Iterator<?> iterator = value.iterator();
		while(iterator.hasNext())
		{
			Object object = iterator.next();
			if(object == null)
			{
				continue;
			}
			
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
				addUinteger(0);
			}
			return this;
		}
		
		addUinteger(0);
		return this;
	}
	
	
	public ByteDataWriter addByte(byte value)
	{
		addRawByte(value);
		return this;
	}
	public ByteDataWriter addInteger(int value)
	{
		addRawByte((byte) (value >> 24));
		addRawByte((byte) (value >> 16));
		addRawByte((byte) (value >> 8));
		addRawByte((byte) (value));
		return this;
	}
	protected ByteDataWriter addUinteger(int value)
	{
		if(value <= 127)
		{
			addRawByte((byte) (value));
		}
		else
		{
			addRawByte((byte) ((value >> 24) | (1 << 7)));
			addRawByte((byte) (value >> 16));
			addRawByte((byte) (value >> 8));
			addRawByte((byte) (value));
		}
		return this;
	}
	public ByteDataWriter addLong(long value)
	{
		addRawByte((byte) (value >> 56));
		addRawByte((byte) (value >> 48));
		addRawByte((byte) (value >> 40));
		addRawByte((byte) (value >> 32));
		addRawByte((byte) (value >> 24));
		addRawByte((byte) (value >> 16));
		addRawByte((byte) (value >> 8));
		addRawByte((byte) (value));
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
		if(value)
		{
			addRawByte(LowEntry.BOOLEAN_TRUE_BYTE);
		}
		else
		{
			addRawByte(LowEntry.BOOLEAN_FALSE_BYTE);
		}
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
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.length);
		addRawBytes(value);
		return this;
	}
	public ByteDataWriter addIntegerArray(int[] value)
	{
		if(value == null)
		{
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.length);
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
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.length);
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
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.length);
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
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.length);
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
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.length);
		byte b = 0;
		int bIndex = 0;
		for(boolean v : value)
		{
			if(v)
			{
				b |= (1 << (7 - bIndex));
			}
			bIndex++;
			if(bIndex == 8)
			{
				addRawByte(b);
				b = 0;
				bIndex = 0;
			}
		}
		if(bIndex > 0)
		{
			addRawByte(b);
		}
		return this;
	}
	public ByteDataWriter addStringUtf8Array(String[] value)
	{
		if(value == null)
		{
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.length);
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
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.size());
		for(Byte v : value)
		{
			if(v == null)
			{
				addByte((byte) 0);
			}
			else
			{
				addByte(v);
			}
		}
		return this;
	}
	public ByteDataWriter addIntegerArray(Collection<Integer> value)
	{
		if(value == null)
		{
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.size());
		for(Integer v : value)
		{
			if(v == null)
			{
				addInteger(0);
			}
			else
			{
				addInteger(v);
			}
		}
		return this;
	}
	public ByteDataWriter addLongArray(Collection<Long> value)
	{
		if(value == null)
		{
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.size());
		for(Long v : value)
		{
			if(v == null)
			{
				addLong(0);
			}
			else
			{
				addLong(v);
			}
		}
		return this;
	}
	public ByteDataWriter addFloatArray(Collection<Float> value)
	{
		if(value == null)
		{
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.size());
		for(Float v : value)
		{
			if(v == null)
			{
				addFloat(0);
			}
			else
			{
				addFloat(v);
			}
		}
		return this;
	}
	public ByteDataWriter addDoubleArray(Collection<Double> value)
	{
		if(value == null)
		{
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.size());
		for(Double v : value)
		{
			if(v == null)
			{
				addDouble(0);
			}
			else
			{
				addDouble(v);
			}
		}
		return this;
	}
	public ByteDataWriter addBooleanArray(Collection<Boolean> value)
	{
		if(value == null)
		{
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.size());
		byte b = 0;
		int bIndex = 0;
		for(Boolean v : value)
		{
			if(v)
			{
				b |= (1 << (7 - bIndex));
			}
			bIndex++;
			if(bIndex == 8)
			{
				addRawByte(b);
				b = 0;
				bIndex = 0;
			}
		}
		if(bIndex > 0)
		{
			addRawByte(b);
		}
		return this;
	}
	public ByteDataWriter addStringUtf8Array(Collection<String> value)
	{
		if(value == null)
		{
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.size());
		for(String v : value)
		{
			addStringUtf8(v);
		}
		return this;
	}
}
