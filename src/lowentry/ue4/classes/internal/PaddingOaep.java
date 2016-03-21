package lowentry.ue4.classes.internal;


import java.security.SecureRandom;
import java.util.Random;

import lowentry.ue4.library.LowEntry;


public class PaddingOaep
{
	private static final Random			RANDOM			= new Random();
	private static final SecureRandom	SECURE_RANDOM	= new SecureRandom();
	
	
	private static byte[] hash(byte[] input)
	{
		return LowEntry.sha256(input);
	}
	
	private static int hashSize()
	{
		return 32;
	}
	
	
	private static void random(byte[] bytes)
	{
		RANDOM.nextBytes(bytes);
	}
	
	private static void randomSecure(byte[] bytes)
	{
		SECURE_RANDOM.nextBytes(bytes);
	}
	
	private static byte random()
	{
		return (byte) RANDOM.nextInt();
	}
	
	
	private static byte[] MGF1(byte[] seed, int seedOffset, int seedLength, int desiredLength)
	{
		int hLen = 32;
		int offset = 0;
		int i = 0;
		byte[] mask = new byte[desiredLength];
		byte[] temp = new byte[seedLength + 4];
		System.arraycopy(seed, seedOffset, temp, 4, seedLength);
		while(offset < desiredLength)
		{
			temp[0] = (byte) (i >>> 24);
			temp[1] = (byte) (i >>> 16);
			temp[2] = (byte) (i >>> 8);
			temp[3] = (byte) i;
			int remaining = desiredLength - offset;
			System.arraycopy(hash(temp), 0, mask, offset, ((remaining < hLen) ? remaining : hLen));
			offset = offset + hLen;
			i = i + 1;
		}
		return mask;
	}
	
	public static byte[] pad(byte[] message, int length)
	{
		length -= 1;
		int mLen = message.length;
		int hLen = hashSize();
		if(mLen > (length - hLen - 1))
		{
			mLen = length - hLen - 1;
		}
		if(mLen <= 0)
		{
			return new byte[0];
		}
		byte[] dataBlock = new byte[length - hLen];
		random(dataBlock);
		dataBlock[0] = (byte) (length - mLen - hLen - 1);
		System.arraycopy(message, 0, dataBlock, (dataBlock.length - mLen), mLen);
		byte[] seed = new byte[hLen];
		randomSecure(seed);
		byte[] dataBlockMask = MGF1(seed, 0, hLen, dataBlock.length);
		for(int i = 0; i < dataBlock.length; i++)
		{
			dataBlock[i] ^= dataBlockMask[i];
		}
		byte[] seedMask = MGF1(dataBlock, 0, dataBlock.length, hLen);
		for(int i = 0; i < hLen; i++)
		{
			seed[i] ^= seedMask[i];
		}
		byte[] padded = new byte[length + 1];
		padded[0] = (byte) ((random() | 0x01) & 0x39);
		System.arraycopy(seed, 0, padded, 1, hLen);
		System.arraycopy(dataBlock, 0, padded, 1 + hLen, dataBlock.length);
		return padded;
	}
	
	public static byte[] unpad(byte[] message)
	{
		int mLen = message.length - 1;
		int hLen = hashSize();
		if(mLen <= (hLen + 1))
		{
			return new byte[0];
		}
		if((message[0] == 0x00) || (message[0] > 0x39))
		{
			return new byte[0];
		}
		byte[] copy = new byte[mLen];
		System.arraycopy(message, 1, copy, 0, mLen);
		byte[] seedMask = MGF1(copy, hLen, mLen - hLen, hLen);
		for(int i = 0; i < hLen; i++)
		{
			copy[i] ^= seedMask[i];
		}
		byte[] dataBlockMask = MGF1(copy, 0, hLen, mLen - hLen);
		for(int i = hLen; i < mLen; i++)
		{
			copy[i] ^= dataBlockMask[i - hLen];
		}
		int padlength = copy[hLen] & 0xff;
		if(mLen <= (hLen + 1 + padlength))
		{
			return new byte[0];
		}
		byte[] unpadded = new byte[mLen - hLen - 1 - padlength];
		System.arraycopy(copy, (hLen + 1 + padlength), unpadded, 0, (mLen - hLen - 1 - padlength));
		return unpadded;
	}
}
