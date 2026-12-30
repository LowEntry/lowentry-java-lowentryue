package lowentry.ue.classes.bitdata.reader;


import lowentry.ue.classes.BitDataReader;
import lowentry.ue.library.LowEntry;

import java.nio.ByteBuffer;


public class BitBufferDataReader extends BitDataReader
{
	protected final ByteBuffer bytes;
	
	protected final int subLength;
	
	
	public BitBufferDataReader(ByteBuffer bytes)
	{
		this.bytes = bytes;
		if(bytes == null)
		{
			this.subLength = 0;
		}
		else
		{
			this.subLength = bytes.remaining();
		}
	}
	public BitBufferDataReader(ByteBuffer bytes, int length)
	{
		this.bytes = bytes;
		if((bytes == null) || (length < 0))
		{
			this.subLength = 0;
		}
		else
		{
			this.subLength = length;
		}
	}
	
	
	protected BitBufferDataReader(ByteBuffer bytes, int subLength, int position, byte currentByte, int currentBytePosition)
	{
		this.bytes = bytes;
		this.subLength = subLength;
		this.position = position;
		this.currentByte = currentByte;
		this.currentBytePosition = currentBytePosition;
	}
	
	@Override
	public BitDataReader getClone()
	{
		return new BitBufferDataReader(bytes, subLength, position, currentByte, currentBytePosition);
	}
	
	
	@Override
	protected int getTotalCountImplementation()
	{
		return subLength;
	}
	
	@Override
	public byte getByteImplementation(int index)
	{
		return bytes.get(index);
	}
	
	
	@Override
	protected String getStringUtf8Implementation(int index, int length)
	{
		if(bytes.hasArray())
		{
			return LowEntry.bytesToStringUtf8(bytes.array(), bytes.arrayOffset() + index, length);
		}
		byte[] b = new byte[length];
		ByteBuffer copy = bytes.duplicate();
		copy.position(index);
		copy.get(b);
		return LowEntry.bytesToStringUtf8(b);
	}
	
	@Override
	protected String getStringLatin1Implementation(int index, int length)
	{
		if(bytes.hasArray())
		{
			return LowEntry.bytesToStringLatin1(bytes.array(), bytes.arrayOffset() + index, length);
		}
		byte[] b = new byte[length];
		ByteBuffer copy = bytes.duplicate();
		copy.position(index);
		copy.get(b);
		return LowEntry.bytesToStringLatin1(b);
	}
	
	@Override
	protected byte[] getByteArrayImplementation(int index, int length)
	{
		if(bytes.hasArray())
		{
			return LowEntry.bytesSubArray(bytes.array(), bytes.arrayOffset() + index, length);
		}
		byte[] b = new byte[length];
		ByteBuffer copy = bytes.duplicate();
		copy.position(index);
		copy.get(b);
		return b;
	}
}
