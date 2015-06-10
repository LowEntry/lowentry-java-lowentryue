package lowentry.ue4.classes.internal;


public final class CompressionLzf
{
	private static final int	DEFAULT_STRENGTH	= 5;
	private static final int	SKIP_SIZE			= 30;
	private static final int	MAX_LITERAL			= 1 << 5;
	private static final int	MAX_OFF				= 1 << 13;
	private static final int	MAX_REF				= (1 << 8) + (1 << 3);
	
	
	private static void intToBytes(CompressionByteArrayBuffer array, int arrayOffset, int value)
	{
		array.set(arrayOffset + 0, (byte) (value >> 24));
		array.set(arrayOffset + 1, (byte) (value >> 16));
		array.set(arrayOffset + 2, (byte) (value >> 8));
		array.set(arrayOffset + 3, (byte) (value));
	}
	
	private static int bytesToInt(byte[] array, int arrayOffset)
	{
		return (array[arrayOffset + 0] << 24) | ((array[arrayOffset + 1] & 0xFF) << 16) | ((array[arrayOffset + 2] & 0xFF) << 8) | (array[arrayOffset + 3] & 0xFF);
	}
	
	
	public static byte[] compress(byte[] bytes)
	{
		return _compress(bytes, bytes.length, DEFAULT_STRENGTH);
	}
	
	public static byte[] compress(byte[] bytes, int strength)
	{
		return _compress(bytes, bytes.length, strength);
	}
	
	private static byte[] _compress(byte[] in, int inLen, int strength)
	{
		if(inLen <= 0)
		{
			return new byte[0];
		}
		CompressionByteArrayBuffer out = new CompressionByteArrayBuffer(inLen + 20, 512);
		intToBytes(out, 0, inLen);
		int outPos = 4;
		
		if(inLen <= SKIP_SIZE)
		{
			out.set(outPos, in, 0, inLen);
			return out.getData();
		}
		
		int inPos = 0;
		strength = (strength >= 1) ? strength : 1;
		strength = (strength <= 10) ? strength : 10;
		int hashSize = 1 << (strength + 5); // will be between 6 and 15
		int[] hashTab = new int[hashSize];
		int literals = 0;
		outPos++;
		int future = (in[0] << 8) | (in[0 + 1] & 255);
		while(inPos < (inLen - 4))
		{
			byte p2 = in[inPos + 2];
			future = (future << 8) + (p2 & 255);
			int off = ((future * 2777) >> 9) & (hashSize - 1);
			int ref = hashTab[off];
			hashTab[off] = inPos;
			if((ref < inPos) && (ref > 0) && ((off = inPos - ref - 1) < MAX_OFF) && (in[ref + 2] == p2) && (in[ref + 1] == (byte) (future >> 8)) && (in[ref] == (byte) (future >> 16)))
			{
				int maxLen = inLen - inPos - 2;
				if(maxLen > MAX_REF)
				{
					maxLen = MAX_REF;
				}
				if(literals == 0)
				{
					outPos--;
				}
				else
				{
					out.set(outPos - literals - 1, (byte) (literals - 1));
					literals = 0;
				}
				int len = 3;
				while((len < maxLen) && (in[ref + len] == in[inPos + len]))
				{
					len++;
				}
				len -= 2;
				if(len < 7)
				{
					out.set(outPos++, (byte) ((off >> 8) + (len << 5)));
				}
				else
				{
					out.set(outPos++, (byte) ((off >> 8) + (7 << 5)));
					out.set(outPos++, (byte) (len - 7));
				}
				out.set(outPos++, (byte) off);
				outPos++;
				inPos += len;
				future = (in[inPos] << 8) | (in[inPos + 1] & 255);
				future = (future << 8) | (in[inPos + 2] & 255);
				hashTab[((future * 2777) >> 9) & (hashSize - 1)] = inPos++;
				future = (future << 8) | (in[inPos + 2] & 255);
				hashTab[((future * 2777) >> 9) & (hashSize - 1)] = inPos++;
			}
			else
			{
				out.set(outPos++, in[inPos++]);
				literals++;
				if(literals == MAX_LITERAL)
				{
					out.set(outPos - literals - 1, (byte) (literals - 1));
					literals = 0;
					outPos++;
				}
			}
		}
		while(inPos < inLen)
		{
			out.set(outPos++, in[inPos++]);
			literals++;
			if(literals == MAX_LITERAL)
			{
				out.set(outPos - literals - 1, (byte) (literals - 1));
				literals = 0;
				outPos++;
			}
		}
		out.set(outPos - literals - 1, (byte) (literals - 1));
		if(literals == 0)
		{
			outPos--;
		}
		return out.getData(outPos);
	}
	
	
	public static byte[] decompress(byte[] bytes)
	{
		return _decompress(bytes, bytes.length);
	}
	
	private static byte[] _decompress(byte[] in, int inLen)
	{
		if(inLen <= 0)
		{
			return new byte[0];
		}
		int outLen = bytesToInt(in, 0);
		int inPos = 4;
		if(outLen <= 0)
		{
			return new byte[0];
		}
		CompressionByteArrayBuffer out = new CompressionByteArrayBuffer(outLen, 512);
		int outPos = 0;
		
		if(outLen <= SKIP_SIZE)
		{
			if((inLen - inPos) < outLen)
			{
				return new byte[0];
			}
			out.set(outPos, in, inPos, outLen);
			return out.getData();
		}
		
		do
		{
			if(inPos >= inLen)
			{
				return new byte[0];
			}
			int ctrl = in[inPos++] & 255;
			if(ctrl < MAX_LITERAL)
			{
				ctrl++;
				if((inLen - inPos) < ctrl)
				{
					return new byte[0];
				}
				out.set(outPos, in, inPos, ctrl);
				outPos += ctrl;
				inPos += ctrl;
			}
			else
			{
				int len = ctrl >> 5;
				if(len == 7)
				{
					if(inPos >= inLen)
					{
						return new byte[0];
					}
					len += in[inPos++] & 255;
				}
				len += 2;
				ctrl = -((ctrl & 0x1f) << 8) - 1;
				if(inPos >= inLen)
				{
					return new byte[0];
				}
				ctrl -= in[inPos++] & 255;
				ctrl += outPos;
				for(int i = 0; i < len; i++)
				{
					if((outPos < 0) || (outPos >= outLen))
					{
						return new byte[0];
					}
					if((ctrl < 0) || (ctrl >= outLen))
					{
						return new byte[0];
					}
					out.set(outPos++, out.get(ctrl++));
				}
			}
		}
		while(outPos < outLen);
		return out.getData();
	}
}
