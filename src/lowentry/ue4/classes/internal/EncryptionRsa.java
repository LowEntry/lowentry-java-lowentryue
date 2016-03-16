package lowentry.ue4.classes.internal;


import lowentry.ue4.classes.RsaKeys;
import lowentry.ue4.classes.RsaPrivateKey;
import lowentry.ue4.classes.RsaPublicKey;
import lowentry.ue4.classes.internal.rsa.RsaBigInteger;


public abstract class EncryptionRsa
{
	public static RsaKeys generateKeys(int bits)
	{
		RsaBigInteger p = RsaBigInteger.probablePrime(bits);
		RsaBigInteger q = RsaBigInteger.probablePrime(bits);
		RsaBigInteger n = p.multiply(q);
		RsaBigInteger m = p.subtract(RsaBigInteger.ONE).multiply(q.subtract(RsaBigInteger.ONE));
		
		RsaBigInteger e = RsaBigInteger.probablePrime((bits / 2));
		while((m.gcd(e).compareTo(RsaBigInteger.ONE) > 0) && (e.compareTo(m) < 0))
		{
			e.add(RsaBigInteger.ONE);
		}
		RsaBigInteger d = e.modInverse(m);
		
		return new RsaKeys(new RsaPublicKey(n, e), new RsaPrivateKey(n, d));
	}
	
	
	public static byte[] encrypt(byte[] bytes, RsaPublicKey publicKey)
	{
		try
		{
			return (new RsaBigInteger(bytes)).modPow(publicKey.e, publicKey.n).toByteArray();
		}
		catch(Throwable e)
		{
			return new byte[0];
		}
	}
	
	public static byte[] decrypt(byte[] bytes, RsaPrivateKey privateKey)
	{
		try
		{
			return (new RsaBigInteger(bytes)).modPow(privateKey.d, privateKey.n).toByteArray();
		}
		catch(Throwable e)
		{
			return new byte[0];
		}
	}
	
	
	public static byte[] publicKeyToBytes(RsaPublicKey publicKey)
	{
		try
		{
			byte[] n = publicKey.n.toByteArray();
			byte[] e = publicKey.e.toByteArray();
			return mergeBytes(uintegerToBytes(n.length), n, e);
		}
		catch(Throwable e)
		{
			return new byte[0];
		}
	}
	
	public static RsaPublicKey bytesToPublicKey(byte[] bytes)
	{
		try
		{
			int n = bytesToUinteger(bytes);
			if(n <= 0)
			{
				return null;
			}
			int s = ((n <= 127) ? 1 : 4);
			int e = bytes.length - (s + n);
			return new RsaPublicKey(new RsaBigInteger(bytesSubArray(bytes, s, n)), new RsaBigInteger(bytesSubArray(bytes, s + n, e)));
		}
		catch(Throwable e)
		{
			return null;
		}
	}
	
	public static RsaPublicKey bytesToPublicKey(byte[] bytes, int index, int length)
	{
		try
		{
			int n = bytesToUinteger(bytes, index);
			if(n <= 0)
			{
				return null;
			}
			int s = ((n <= 127) ? 1 : 4);
			int e = length - (s + n);
			return new RsaPublicKey(new RsaBigInteger(bytesSubArray(bytes, index + s, n)), new RsaBigInteger(bytesSubArray(bytes, index + s + n, e)));
		}
		catch(Throwable e)
		{
			return null;
		}
	}
	
	
	public static byte[] privateKeyToBytes(RsaPrivateKey privateKey)
	{
		try
		{
			byte[] n = privateKey.n.toByteArray();
			byte[] d = privateKey.d.toByteArray();
			return mergeBytes(uintegerToBytes(n.length), n, d);
		}
		catch(Throwable e)
		{
			return new byte[0];
		}
	}
	
	public static RsaPrivateKey bytesToPrivateKey(byte[] bytes)
	{
		try
		{
			int n = bytesToUinteger(bytes);
			if(n <= 0)
			{
				return null;
			}
			int s = ((n <= 127) ? 1 : 4);
			int d = bytes.length - (s + n);
			return new RsaPrivateKey(new RsaBigInteger(bytesSubArray(bytes, s, n)), new RsaBigInteger(bytesSubArray(bytes, s + n, d)));
		}
		catch(Throwable e)
		{
			return null;
		}
	}
	
	public static RsaPrivateKey bytesToPrivateKey(byte[] bytes, int index, int length)
	{
		try
		{
			int n = bytesToUinteger(bytes, index);
			if(n <= 0)
			{
				return null;
			}
			int s = ((n <= 127) ? 1 : 4);
			int d = length - (s + n);
			return new RsaPrivateKey(new RsaBigInteger(bytesSubArray(bytes, index + s, n)), new RsaBigInteger(bytesSubArray(bytes, index + s + n, d)));
		}
		catch(Throwable e)
		{
			return null;
		}
	}
	
	
	private static byte[] uintegerToBytes(int value)
	{
		if(value <= 127)
		{
			return new byte[]{(byte) value};
		}
		else
		{
			return new byte[]{(byte) ((value >> 24) | (1 << 7)), (byte) (value >> 16), (byte) (value >> 8), (byte) (value)};
		}
	}
	
	private static int bytesToUinteger(byte[] bytes)
	{
		if(bytes.length <= 0)
		{
			return 0;
		}
		byte b = bytes[0];
		if(((b >> 7) & 1) == 0)
		{
			return (b & 0xFF);
		}
		
		if(bytes.length <= 3)
		{
			return 0;
		}
		int value = (((b & 0xFF) & ~(1 << 7)) << 24) | ((bytes[1] & 0xFF) << 16) | ((bytes[2] & 0xFF) << 8) | (bytes[3] & 0xFF);
		if(value <= 127)
		{
			return 0;
		}
		return value;
	}
	
	private static int bytesToUinteger(byte[] bytes, int offset)
	{
		if(bytes.length <= offset)
		{
			return 0;
		}
		byte b = bytes[offset];
		if(((b >> 7) & 1) == 0)
		{
			return (b & 0xFF);
		}
		
		if(bytes.length <= (offset + 3))
		{
			return 0;
		}
		int value = (((b & 0xFF) & ~(1 << 7)) << 24) | ((bytes[offset + 1] & 0xFF) << 16) | ((bytes[offset + 2] & 0xFF) << 8) | (bytes[offset + 3] & 0xFF);
		if(value <= 127)
		{
			return 0;
		}
		return value;
	}
	
	private static byte[] bytesSubArray(byte[] bytes, int index, int length)
	{
		if((bytes == null) || (bytes.length <= 0))
		{
			return new byte[0];
		}
		
		if(index < 0)
		{
			length += index;
			index = 0;
		}
		if(length > (bytes.length - index))
		{
			length = bytes.length - index;
		}
		if(length <= 0)
		{
			return new byte[0];
		}
		
		if((index == 0) && (length == bytes.length))
		{
			return bytes;
		}
		byte[] c = new byte[length];
		System.arraycopy(bytes, index, c, 0, c.length);
		return c;
	}
	
	private static byte[] mergeBytes(byte[]... arrays)
	{
		if((arrays == null) || (arrays.length <= 0))
		{
			return new byte[0];
		}
		if(arrays.length == 1)
		{
			byte[] array = arrays[0];
			if(array == null)
			{
				return new byte[0];
			}
			return array;
		}
		int length = 0;
		for(byte[] array : arrays)
		{
			if(array != null)
			{
				length += array.length;
			}
		}
		if(length <= 0)
		{
			return new byte[0];
		}
		byte[] merged = new byte[length];
		int index = 0;
		for(byte[] array : arrays)
		{
			if(array != null)
			{
				System.arraycopy(array, 0, merged, index, array.length);
				index += array.length;
			}
		}
		return merged;
	}
}
