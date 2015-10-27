package lowentry.ue4.classes;


import java.io.ByteArrayOutputStream;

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
	
	
	public void add(byte value)
	{
		addByte(value);
	}
	public void add(int value)
	{
		addInteger(value);
	}
	public void add(long value)
	{
		addLong(value);
	}
	public void add(float value)
	{
		addFloat(value);
	}
	public void add(double value)
	{
		addDouble(value);
	}
	public void add(boolean value)
	{
		addBoolean(value);
	}
	public void add(String value)
	{
		addStringUtf8(value);
	}
	
	public void add(byte[] value)
	{
		addByteArray(value);
	}
	public void add(int[] value)
	{
		addIntegerArray(value);
	}
	public void add(long[] value)
	{
		addLongArray(value);
	}
	public void add(float[] value)
	{
		addFloatArray(value);
	}
	public void add(double[] value)
	{
		addDoubleArray(value);
	}
	public void add(boolean[] value)
	{
		addBooleanArray(value);
	}
	public void add(String[] value)
	{
		addStringUtf8Array(value);
	}
	
	
	public void addByte(byte value)
	{
		addRawBytes(value);
	}
	public void addInteger(int value)
	{
		addRawBytes(LowEntry.integerToBytes(value));
	}
	public void addLong(long value)
	{
		addRawBytes(LowEntry.longToBytes(value));
	}
	public void addFloat(float value)
	{
		addRawBytes(LowEntry.floatToBytes(value));
	}
	public void addDouble(double value)
	{
		addRawBytes(LowEntry.doubleToBytes(value));
	}
	public void addBoolean(boolean value)
	{
		addRawBytes(LowEntry.booleanToBytes(value));
	}
	public void addStringUtf8(String value)
	{
		addByteArray(LowEntry.stringToBytesUtf8(value));
	}
	
	
	public void addByteArray(byte[] value)
	{
		addInteger(value.length);
		addRawBytes(value);
	}
	public void addIntegerArray(int[] value)
	{
		addInteger(value.length);
		for(int v : value)
		{
			addInteger(v);
		}
	}
	public void addLongArray(long[] value)
	{
		addInteger(value.length);
		for(long v : value)
		{
			addLong(v);
		}
	}
	public void addFloatArray(float[] value)
	{
		addInteger(value.length);
		for(float v : value)
		{
			addFloat(v);
		}
	}
	public void addDoubleArray(double[] value)
	{
		addInteger(value.length);
		for(double v : value)
		{
			addDouble(v);
		}
	}
	public void addBooleanArray(boolean[] value)
	{
		addInteger(value.length);
		for(boolean v : value)
		{
			addBoolean(v);
		}
	}
	public void addStringUtf8Array(String[] value)
	{
		addInteger(value.length);
		for(String v : value)
		{
			addStringUtf8(v);
		}
	}
}
