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
	
	
	/**
	 * Returns the bytes of the data that has been stored so far.
	 */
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
	
	
	/**
	 * Adds a byte.
	 */
	public ByteDataWriter add(byte value)
	{
		addByte(value);
		return this;
	}
	/**
	 * Adds an integer.
	 */
	public ByteDataWriter add(int value)
	{
		addInteger(value);
		return this;
	}
	/**
	 * Adds a long.
	 */
	public ByteDataWriter add(long value)
	{
		addLong(value);
		return this;
	}
	/**
	 * Adds a float.
	 */
	public ByteDataWriter add(float value)
	{
		addFloat(value);
		return this;
	}
	/**
	 * Adds a double.
	 */
	public ByteDataWriter add(double value)
	{
		addDouble(value);
		return this;
	}
	/**
	 * Adds a boolean.
	 */
	public ByteDataWriter add(boolean value)
	{
		addBoolean(value);
		return this;
	}
	/**
	 * Adds a String (UTF-8).
	 */
	public ByteDataWriter add(String value)
	{
		addStringUtf8(value);
		return this;
	}
	
	/**
	 * Adds a byte array.
	 */
	public ByteDataWriter add(byte[] value)
	{
		addByteArray(value);
		return this;
	}
	/**
	 * Adds an integer array.
	 */
	public ByteDataWriter add(int[] value)
	{
		addIntegerArray(value);
		return this;
	}
	/**
	 * Adds a long array.
	 */
	public ByteDataWriter add(long[] value)
	{
		addLongArray(value);
		return this;
	}
	/**
	 * Adds a float array.
	 */
	public ByteDataWriter add(float[] value)
	{
		addFloatArray(value);
		return this;
	}
	/**
	 * Adds a double array.
	 */
	public ByteDataWriter add(double[] value)
	{
		addDoubleArray(value);
		return this;
	}
	/**
	 * Adds a boolean array.
	 */
	public ByteDataWriter add(boolean[] value)
	{
		addBooleanArray(value);
		return this;
	}
	/**
	 * Adds a String (UTF-8) array.
	 */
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
	
	
	/**
	 * Adds a byte.
	 */
	public ByteDataWriter addByte(byte value)
	{
		addRawByte(value);
		return this;
	}
	/**
	 * Adds an integer.
	 */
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
		if(value <= 0)
		{
			addRawByte((byte) 0);
		}
		else if(value < 128)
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
	/**
	 * Adds a positive integer.<br>
	 * <br>
	 * Will store values below 128 in 1 byte, higher values will be stored in 4 bytes.<br>
	 * <br>
	 * The given integer has to be 0 or higher, values under 0 will be changed to 0.
	 */
	public ByteDataWriter addPositiveInteger1(int value)
	{
		if(value <= 0)
		{
			addRawByte((byte) 0);
		}
		else if(value < 128)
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
	/**
	 * Adds a positive integer.<br>
	 * <br>
	 * Will store values below 32.768 in 2 bytes, higher values will be stored in 4 bytes.<br>
	 * <br>
	 * The given integer has to be 0 or higher, values under 0 will be changed to 0.
	 */
	public ByteDataWriter addPositiveInteger2(int value)
	{
		if(value <= 0)
		{
			addRawByte((byte) 0);
		}
		else if(value < 32768)
		{
			addRawByte((byte) (value >> 8));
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
	/**
	 * Adds a positive integer.<br>
	 * <br>
	 * Will store values below 8.388.608 in 3 bytes, higher values will be stored in 4 bytes.<br>
	 * <br>
	 * The given integer has to be 0 or higher, values under 0 will be changed to 0.
	 */
	public ByteDataWriter addPositiveInteger3(int value)
	{
		if(value <= 0)
		{
			addRawByte((byte) 0);
		}
		else if(value < 8388608)
		{
			addRawByte((byte) (value >> 16));
			addRawByte((byte) (value >> 8));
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
	/**
	 * Adds a long.
	 */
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
	/**
	 * Adds a float.
	 */
	public ByteDataWriter addFloat(float value)
	{
		addRawBytes(LowEntry.floatToBytes(value));
		return this;
	}
	/**
	 * Adds a double.
	 */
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
	/**
	 * Adds a String (UTF-8).
	 */
	public ByteDataWriter addStringUtf8(String value)
	{
		addByteArray(LowEntry.stringToBytesUtf8(value));
		return this;
	}
	/**
	 * Adds a String (Latin-1, ISO-8859-1).
	 */
	public ByteDataWriter addStringLatin1(String value)
	{
		addByteArray(LowEntry.stringToBytesLatin1(value));
		return this;
	}
	
	
	/**
	 * Adds a byte array.
	 */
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
	/**
	 * Adds an integer array.
	 */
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
	/**
	 * Adds a positive integer array.<br>
	 * <br>
	 * Will store values below 128 in 1 byte, higher values will be stored in 4 bytes.<br>
	 * <br>
	 * The given integers have to be 0 or higher, values under 0 will be changed to 0.
	 */
	public ByteDataWriter addPositiveInteger1Array(int[] value)
	{
		if(value == null)
		{
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.length);
		for(int v : value)
		{
			addPositiveInteger1(v);
		}
		return this;
	}
	/**
	 * Adds a positive integer array.<br>
	 * <br>
	 * Will store values below 32.768 in 2 bytes, higher values will be stored in 4 bytes.<br>
	 * <br>
	 * The given integers have to be 0 or higher, values under 0 will be changed to 0.
	 */
	public ByteDataWriter addPositiveInteger2Array(int[] value)
	{
		if(value == null)
		{
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.length);
		for(int v : value)
		{
			addPositiveInteger2(v);
		}
		return this;
	}
	/**
	 * Adds a positive integer array.<br>
	 * <br>
	 * Will store values below 8.388.608 in 3 bytes, higher values will be stored in 4 bytes.<br>
	 * <br>
	 * The given integers have to be 0 or higher, values under 0 will be changed to 0.
	 */
	public ByteDataWriter addPositiveInteger3Array(int[] value)
	{
		if(value == null)
		{
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.length);
		for(int v : value)
		{
			addPositiveInteger3(v);
		}
		return this;
	}
	/**
	 * Adds a long array.
	 */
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
	/**
	 * Adds a float array.
	 */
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
	/**
	 * Adds a double array.
	 */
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
	/**
	 * Adds a boolean array.
	 */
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
	/**
	 * Adds a String (UTF-8) array.
	 */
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
	/**
	 * Adds a String (Latin-1, ISO-8859-1) array.
	 */
	public ByteDataWriter addStringLatin1Array(String[] value)
	{
		if(value == null)
		{
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.length);
		for(String v : value)
		{
			addStringLatin1(v);
		}
		return this;
	}
	
	
	/**
	 * Adds a byte array.
	 */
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
	/**
	 * Adds an integer array.
	 */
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
	/**
	 * Adds a positive integer array.<br>
	 * <br>
	 * Will store values below 128 in 1 byte, higher values will be stored in 4 bytes.<br>
	 * <br>
	 * The given integers have to be 0 or higher, values under 0 will be changed to 0.
	 */
	public ByteDataWriter addPositiveInteger1Array(Collection<Integer> value)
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
				addPositiveInteger1(0);
			}
			else
			{
				addPositiveInteger1(v);
			}
		}
		return this;
	}
	/**
	 * Adds a positive integer array.<br>
	 * <br>
	 * Will store values below 32.768 in 2 bytes, higher values will be stored in 4 bytes.<br>
	 * <br>
	 * The given integers have to be 0 or higher, values under 0 will be changed to 0.
	 */
	public ByteDataWriter addPositiveInteger2Array(Collection<Integer> value)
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
				addPositiveInteger2(0);
			}
			else
			{
				addPositiveInteger2(v);
			}
		}
		return this;
	}
	/**
	 * Adds a positive integer array.<br>
	 * <br>
	 * Will store values below 8.388.608 in 3 bytes, higher values will be stored in 4 bytes.<br>
	 * <br>
	 * The given integers have to be 0 or higher, values under 0 will be changed to 0.
	 */
	public ByteDataWriter addPositiveInteger3Array(Collection<Integer> value)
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
				addPositiveInteger3(0);
			}
			else
			{
				addPositiveInteger3(v);
			}
		}
		return this;
	}
	/**
	 * Adds a long array.
	 */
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
	/**
	 * Adds a float array.
	 */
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
	/**
	 * Adds a double array.
	 */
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
	/**
	 * Adds a boolean array.
	 */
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
	/**
	 * Adds a String (UTF-8) array.
	 */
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
	/**
	 * Adds a String (Latin-1, ISO-8859-1) array.
	 */
	public ByteDataWriter addStringLatin1Array(Collection<String> value)
	{
		if(value == null)
		{
			addUinteger(0);
			return this;
		}
		
		addUinteger(value.size());
		for(String v : value)
		{
			addStringLatin1(v);
		}
		return this;
	}
}
