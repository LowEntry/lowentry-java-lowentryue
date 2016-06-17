package lowentry.ue4.classes;


import lowentry.ue4.library.LowEntry;


/**
 * This class is NOT thread safe!
 */
public class ByteDataReader
{
	protected final byte[]	bytes;
	protected int			position	= 0;
	
	
	public ByteDataReader(byte[] bytes)
	{
		this.bytes = bytes;
	}
	public ByteDataReader(byte[] bytes, int index, int length)
	{
		this.bytes = LowEntry.bytesSubArray(bytes, index, length);
	}
	
	protected ByteDataReader(byte[] bytes, int position)
	{
		this.bytes = bytes;
		this.position = position;
	}
	protected ByteDataReader(byte[] bytes, int index, int length, int position)
	{
		this.bytes = LowEntry.bytesSubArray(bytes, index, length);
		this.position = position;
	}
	
	
	/**
	 * Clones the clone of this ByteDataReader.<br>
	 * <br>
	 * Allows you to easily read and revert the position (by cloning, reading data with the clone, and then throwing the clone away).
	 */
	public ByteDataReader getClone()
	{
		return new ByteDataReader(bytes, position);
	}
	
	
	/**
	 * Returns the current position.
	 */
	public int position()
	{
		return position;
	}
	
	/**
	 * Sets the current position.
	 */
	public ByteDataReader position(int position)
	{
		this.position = Math.max(0, position);
		return this;
	}
	
	/**
	 * Resets the current position to 0.
	 */
	public ByteDataReader reset()
	{
		position = 0;
		return this;
	}
	
	
	protected int getAndIncreasePosition(int increasement)
	{
		int pos = position;
		if((bytes.length - increasement) <= position)
		{
			position = bytes.length;
		}
		else
		{
			position += increasement;
		}
		return pos;
	}
	
	/**
	 * Returns the amount of bytes left.
	 */
	public int remaining()
	{
		return bytes.length - position;
	}
	
	protected int maxElementsRemaining(int minimumSizePerElement)
	{
		int remaining = remaining();
		if(remaining <= 0)
		{
			return 0;
		}
		if(minimumSizePerElement <= 1)
		{
			return remaining;
		}
		return (remaining / minimumSizePerElement) + 1;
	}
	
	
	/**
	 * Gets a byte.
	 */
	public byte getByte()
	{
		int pos = getAndIncreasePosition(1);
		if(bytes.length <= pos)
		{
			return 0;
		}
		return bytes[pos];
	}
	
	/**
	 * Gets an integer.
	 */
	public int getInteger()
	{
		int pos = getAndIncreasePosition(4);
		if(bytes.length <= pos)
		{
			return 0;
		}
		return LowEntry.bytesToInteger(bytes, pos, 4);
	}
	
	protected int getUinteger()
	{
		int pos = getAndIncreasePosition(1);
		if(bytes.length <= pos)
		{
			return 0;
		}
		byte b = bytes[pos];
		if(((b >> 7) & 1) == 0)
		{
			return (b & 0xFF);
		}
		
		pos = getAndIncreasePosition(3);
		if(bytes.length <= (pos + 2))
		{
			return 0;
		}
		int value = (((b & 0xFF) & ~(1 << 7)) << 24) | ((bytes[pos + 0] & 0xFF) << 16) | ((bytes[pos + 1] & 0xFF) << 8) | (bytes[pos + 2] & 0xFF);
		if(value < 128)
		{
			return 0;
		}
		return value;
	}
	
	/**
	 * Gets a positive integer.
	 */
	public int getPositiveInteger1()
	{
		int pos = getAndIncreasePosition(1);
		if(bytes.length <= pos)
		{
			return 0;
		}
		byte b = bytes[pos];
		if(((b >> 7) & 1) == 0)
		{
			return (b & 0xFF);
		}
		
		pos = getAndIncreasePosition(3);
		if(bytes.length <= (pos + 2))
		{
			return 0;
		}
		int value = (((b & 0xFF) & ~(1 << 7)) << 24) | ((bytes[pos + 0] & 0xFF) << 16) | ((bytes[pos + 1] & 0xFF) << 8) | (bytes[pos + 2] & 0xFF);
		if(value < 128)
		{
			return 0;
		}
		return value;
	}
	
	/**
	 * Gets a positive integer.
	 */
	public int getPositiveInteger2()
	{
		int pos = getAndIncreasePosition(2);
		if(bytes.length <= (pos + 1))
		{
			return 0;
		}
		byte b1 = bytes[pos + 0];
		byte b2 = bytes[pos + 1];
		if(((b1 >> 7) & 1) == 0)
		{
			return ((b1 & 0xFF) << 8) | (b2 & 0xFF);
		}
		
		pos = getAndIncreasePosition(2);
		if(bytes.length <= (pos + 1))
		{
			return 0;
		}
		int value = (((b1 & 0xFF) & ~(1 << 7)) << 24) | ((b2 & 0xFF) << 16) | ((bytes[pos + 0] & 0xFF) << 8) | (bytes[pos + 1] & 0xFF);
		if(value < 32768)
		{
			return 0;
		}
		return value;
	}
	
	/**
	 * Gets a positive integer.
	 */
	public int getPositiveInteger3()
	{
		int pos = getAndIncreasePosition(3);
		if(bytes.length <= (pos + 2))
		{
			return 0;
		}
		byte b1 = bytes[pos + 0];
		byte b2 = bytes[pos + 1];
		byte b3 = bytes[pos + 2];
		if(((b1 >> 7) & 1) == 0)
		{
			return ((b1 & 0xFF) << 16) | ((b2 & 0xFF) << 8) | (b3 & 0xFF);
		}
		
		pos = getAndIncreasePosition(1);
		if(bytes.length <= pos)
		{
			return 0;
		}
		int value = (((b1 & 0xFF) & ~(1 << 7)) << 24) | ((b2 & 0xFF) << 16) | ((b3 & 0xFF) << 8) | (bytes[pos] & 0xFF);
		if(value < 8388608)
		{
			return 0;
		}
		return value;
	}
	
	/**
	 * Gets a long.
	 */
	public long getLong()
	{
		int pos = getAndIncreasePosition(8);
		if(bytes.length <= pos)
		{
			return 0;
		}
		return LowEntry.bytesToLong(bytes, pos, 8);
	}
	
	/**
	 * Gets a float.
	 */
	public float getFloat()
	{
		int pos = getAndIncreasePosition(4);
		if(bytes.length <= pos)
		{
			return 0;
		}
		return LowEntry.bytesToFloat(bytes, pos, 4);
	}
	
	/**
	 * Gets a double.
	 */
	public double getDouble()
	{
		int pos = getAndIncreasePosition(8);
		if(bytes.length <= pos)
		{
			return 0;
		}
		return LowEntry.bytesToDouble(bytes, pos, 8);
	}
	
	/**
	 * Gets a boolean.
	 */
	public boolean getBoolean()
	{
		int pos = getAndIncreasePosition(1);
		if(bytes.length <= pos)
		{
			return false;
		}
		return LowEntry.bytesToBoolean(bytes, pos, 1);
	}
	
	/**
	 * Gets a String (UTF-8).
	 */
	public String getStringUtf8()
	{
		int length = getUinteger();
		if(length <= 0)
		{
			return "";
		}
		int pos = getAndIncreasePosition(length);
		if(bytes.length <= pos)
		{
			return "";
		}
		return LowEntry.bytesToStringUtf8(bytes, pos, length);
	}
	
	/**
	 * Gets a String (Latin-1, ISO-8859-1).
	 */
	public String getStringLatin1()
	{
		int length = getUinteger();
		if(length <= 0)
		{
			return "";
		}
		int pos = getAndIncreasePosition(length);
		if(bytes.length <= pos)
		{
			return "";
		}
		return LowEntry.bytesToStringLatin1(bytes, pos, length);
	}
	
	
	/**
	 * Gets a byte array.
	 */
	public byte[] getByteArray()
	{
		int length = getUinteger();
		if(length <= 0)
		{
			return new byte[0];
		}
		int pos = getAndIncreasePosition(length);
		if(bytes.length <= pos)
		{
			return new byte[0];
		}
		return LowEntry.bytesSubArray(bytes, pos, length);
	}
	
	/**
	 * Gets an integer array.
	 */
	public int[] getIntegerArray()
	{
		int length = getUinteger();
		length = Math.min(length, maxElementsRemaining(4));
		if(length <= 0)
		{
			return new int[0];
		}
		int[] array = new int[length];
		for(int i = 0; i < length; i++)
		{
			array[i] = getInteger();
		}
		return array;
	}
	
	/**
	 * Gets a positive integer array.
	 */
	public int[] getPositiveInteger1Array()
	{
		int length = getUinteger();
		length = Math.min(length, maxElementsRemaining(1));
		if(length <= 0)
		{
			return new int[0];
		}
		int[] array = new int[length];
		for(int i = 0; i < length; i++)
		{
			array[i] = getPositiveInteger1();
		}
		return array;
	}
	
	/**
	 * Gets a positive integer array.
	 */
	public int[] getPositiveInteger2Array()
	{
		int length = getUinteger();
		length = Math.min(length, maxElementsRemaining(2));
		if(length <= 0)
		{
			return new int[0];
		}
		int[] array = new int[length];
		for(int i = 0; i < length; i++)
		{
			array[i] = getPositiveInteger2();
		}
		return array;
	}
	
	/**
	 * Gets a positive integer array.
	 */
	public int[] getPositiveInteger3Array()
	{
		int length = getUinteger();
		length = Math.min(length, maxElementsRemaining(3));
		if(length <= 0)
		{
			return new int[0];
		}
		int[] array = new int[length];
		for(int i = 0; i < length; i++)
		{
			array[i] = getPositiveInteger3();
		}
		return array;
	}
	
	/**
	 * Gets a long array.
	 */
	public long[] getLongArray()
	{
		int length = getUinteger();
		length = Math.min(length, maxElementsRemaining(8));
		if(length <= 0)
		{
			return new long[0];
		}
		long[] array = new long[length];
		for(int i = 0; i < length; i++)
		{
			array[i] = getLong();
		}
		return array;
	}
	
	/**
	 * Gets a float array.
	 */
	public float[] getFloatArray()
	{
		int length = getUinteger();
		length = Math.min(length, maxElementsRemaining(4));
		if(length <= 0)
		{
			return new float[0];
		}
		float[] array = new float[length];
		for(int i = 0; i < length; i++)
		{
			array[i] = getFloat();
		}
		return array;
	}
	
	/**
	 * Gets a double array.
	 */
	public double[] getDoubleArray()
	{
		int length = getUinteger();
		length = Math.min(length, maxElementsRemaining(8));
		if(length <= 0)
		{
			return new double[0];
		}
		double[] array = new double[length];
		for(int i = 0; i < length; i++)
		{
			array[i] = getDouble();
		}
		return array;
	}
	
	/**
	 * Gets a boolean array.
	 */
	public boolean[] getBooleanArray()
	{
		int length = getUinteger();
		length = Math.min(length, safeMultiply(maxElementsRemaining(1), 8));
		if(length <= 0)
		{
			return new boolean[0];
		}
		boolean[] array = new boolean[length];
		for(int i = 0; i < length; i += 8)
		{
			byte b = getByte();
			for(int bIndex = 0; bIndex < 8; bIndex++)
			{
				int index = i + bIndex;
				if(index >= length)
				{
					return array;
				}
				array[index] = (((b >> (7 - bIndex)) & 1) != 0);
			}
		}
		return array;
	}
	
	/**
	 * Gets a String (UTF-8) array.
	 */
	public String[] getStringUtf8Array()
	{
		int length = getUinteger();
		length = Math.min(length, maxElementsRemaining(1));
		if(length <= 0)
		{
			return new String[0];
		}
		String[] array = new String[length];
		for(int i = 0; i < length; i++)
		{
			array[i] = getStringUtf8();
		}
		return array;
	}
	
	/**
	 * Gets a String (Latin-1, ISO-8859-1) array.
	 */
	public String[] getStringLatin1Array()
	{
		int length = getUinteger();
		length = Math.min(length, maxElementsRemaining(1));
		if(length <= 0)
		{
			return new String[0];
		}
		String[] array = new String[length];
		for(int i = 0; i < length; i++)
		{
			array[i] = getStringLatin1();
		}
		return array;
	}
	
	
	protected static int safeMultiply(int a, int b)
	{
		long result = (long) a * (long) b;
		if(result > Integer.MAX_VALUE)
		{
			return Integer.MAX_VALUE;
		}
		if(result < Integer.MIN_VALUE)
		{
			return Integer.MIN_VALUE;
		}
		return (int) result;
	}
}
