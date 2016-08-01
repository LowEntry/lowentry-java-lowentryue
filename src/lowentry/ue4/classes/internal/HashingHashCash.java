package lowentry.ue4.classes.internal;


import java.nio.ByteBuffer;
import java.security.DigestException;
import java.security.MessageDigest;
import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Base64;
import java.util.Date;
import java.util.TimeZone;
import java.util.concurrent.ThreadLocalRandom;

import lowentry.ue4.classes.ParsedHashCash;
import lowentry.ue4.library.LowEntry;


public class HashingHashCash
{
	private static final int						version				= 1;
	private static final int						maxCounter			= 1048576;
	private static final String						dateFormatString	= "yyMMddHHmmss";
	private static final String						dateFormatStringB	= "yyMMdd";
	private static final String						dateFormatStringC	= "yyMMddHHmm";
	
	private static final ThreadLocal<DateFormat>	dateFormat;
	private static final ThreadLocal<DateFormat>	dateFormatB;
	private static final ThreadLocal<DateFormat>	dateFormatC;
	
	private static final byte[][]					base64cache			= new byte[maxCounter][];
	
	
	static
	{
		dateFormat = new ThreadLocal<DateFormat>()
		{
			@Override
			protected DateFormat initialValue()
			{
				DateFormat dateFormat = new SimpleDateFormat(dateFormatString);
				dateFormat.setTimeZone(TimeZone.getTimeZone("GMT"));
				dateFormat.setLenient(false);
				return dateFormat;
			}
		};
		
		dateFormatB = new ThreadLocal<DateFormat>()
		{
			@Override
			protected DateFormat initialValue()
			{
				DateFormat dateFormat = new SimpleDateFormat(dateFormatStringB);
				dateFormat.setTimeZone(TimeZone.getTimeZone("GMT"));
				dateFormat.setLenient(false);
				return dateFormat;
			}
		};
		
		dateFormatC = new ThreadLocal<DateFormat>()
		{
			@Override
			protected DateFormat initialValue()
			{
				DateFormat dateFormat = new SimpleDateFormat(dateFormatStringC);
				dateFormat.setTimeZone(TimeZone.getTimeZone("GMT"));
				dateFormat.setLenient(false);
				return dateFormat;
			}
		};
		
		for(int i = 0; i < base64cache.length; i++)
		{
			base64cache[i] = base64WithoutLeadingZeroBytes(i);
		}
	}
	
	
	public static String[] hash(String[] resource, int bits)
	{
		return hash(resource, null, bits);
	}
	public static String[] hash(String[] resources, Date date, int bits)
	{
		if(resources == null)
		{
			return new String[0];
		}
		if(date == null)
		{
			date = new Date(CachedTime.currentTimeMillis());
		}
		String[] result = new String[resources.length];
		for(int i = 0; i < resources.length; i++)
		{
			result[i] = hash(resources[i], date, bits);
		}
		return result;
	}
	
	public static String hash(String resource, int bits)
	{
		return hash(resource, null, bits);
	}
	public static String hash(String resource, Date date, int bits)
	{
		if(resource == null)
		{
			resource = "";
		}
		if(date == null)
		{
			date = new Date(CachedTime.currentTimeMillis());
		}
		
		MessageDigest hasher = LowEntry.hashingDigestSha1.get();
		byte[] hashBuffer = new byte[160];
		
		String dataPrefix = version + ":" + bits + ":" + getDateString(date) + ":" + resource + "::";
		byte[] dataPrefixBytes = LowEntry.stringToBytesUtf8(dataPrefix);
		
		ByteBuffer buffer = ByteBuffer.allocate(dataPrefixBytes.length + 17 + 8);
		buffer.put(dataPrefixBytes);
		
		int prefixpos = buffer.position();
		
		while(true)
		{
			buffer.position(prefixpos);
			buffer.put(LowEntry.stringToBytesUtf8(LowEntry.bytesToBase64(generateRandomBytes(12)) + ":"));
			
			for(byte[] base64counter : base64cache)
			{
				try
				{
					hasher.reset();
					hasher.update(buffer.array(), buffer.arrayOffset(), buffer.position());
					hasher.update(base64counter);
					hasher.digest(hashBuffer, 0, hashBuffer.length);
				}
				catch(DigestException e)
				{
					// can never happen
					throw new RuntimeException(e);
				}
				
				int leadingZeroBits = countLeadingZeroBits(hashBuffer);
				if(leadingZeroBits >= bits)
				{
					buffer.put(base64counter);
					return LowEntry.bytesToStringUtf8(buffer.array(), buffer.arrayOffset(), buffer.position());
				}
			}
		}
	}
	
	
	public static ParsedHashCash[] parse(String[] hashcashes)
	{
		if(hashcashes == null)
		{
			return new ParsedHashCash[0];
		}
		ParsedHashCash[] result = new ParsedHashCash[hashcashes.length];
		for(int i = 0; i < hashcashes.length; i++)
		{
			result[i] = parse(hashcashes[i]);
		}
		return result;
	}
	
	public static ParsedHashCash parse(String hashcash)
	{
		if(hashcash != null)
		{
			try
			{
				String[] parts = hashcash.split(":");
				int version = Integer.parseInt(parts[0]);
				if(version == 0)
				{
					Date date = parseDateString(parts[1]);
					int bits = countLeadingZeroBits(LowEntry.sha1(LowEntry.stringToBytesUtf8(hashcash)));
					StringBuilder resource = new StringBuilder(parts[2]);
					for(int i = 3; i < (parts.length - 3); i++)
					{
						resource.append(':');
						resource.append(parts[i]);
					}
					return new ParsedHashCash(true, resource.toString(), date, bits);
				}
				else if(version == 1)
				{
					Date date = parseDateString(parts[2]);
					int bits = Integer.parseInt(parts[1]);
					if(countLeadingZeroBits(LowEntry.sha1(LowEntry.stringToBytesUtf8(hashcash))) >= bits)
					{
						StringBuilder resource = new StringBuilder(parts[3]);
						for(int i = 4; i < (parts.length - 3); i++)
						{
							resource.append(':');
							resource.append(parts[i]);
						}
						return new ParsedHashCash(true, resource.toString(), date, bits);
					}
				}
			}
			catch(Throwable e)
			{
			}
		}
		return new ParsedHashCash(false, null, null, 0);
	}
	
	
	private static byte[] base64WithoutLeadingZeroBytes(int value)
	{
		byte[] bytes;
		if(value < 0)
		{
			bytes = new byte[]{(byte) (value >> 24), (byte) (value >> 16), (byte) (value >> 8), (byte) (value)};
		}
		else if(value < 256)
		{
			bytes = new byte[]{(byte) (value)};
		}
		else if(value < 65536)
		{
			bytes = new byte[]{(byte) (value >> 8), (byte) (value)};
		}
		else if(value < 16777216)
		{
			bytes = new byte[]{(byte) (value >> 16), (byte) (value >> 8), (byte) (value)};
		}
		else
		{
			bytes = new byte[]{(byte) (value >> 24), (byte) (value >> 16), (byte) (value >> 8), (byte) (value)};
		}
		return Base64.getEncoder().encode(bytes);
	}
	
	
	private static byte[] generateRandomBytes(int count)
	{
		byte[] randomBytes = new byte[count];
		ThreadLocalRandom.current().nextBytes(randomBytes);
		return randomBytes;
	}
	
	
	private static String getDateString(Date date)
	{
		return dateFormat.get().format(date);
	}
	
	private static Date parseDateString(String date) throws ParseException
	{
		try
		{
			return dateFormat.get().parse(date);
		}
		catch(ParseException e)
		{
			try
			{
				return dateFormatB.get().parse(date);
			}
			catch(ParseException e2)
			{
				return dateFormatC.get().parse(date);
			}
		}
	}
	
	
	private static int countLeadingZeroBits(byte[] values)
	{
		int total = 0;
		for(byte value : values)
		{
			byte ofbyte = countLeadingZeroBits(value);
			total += ofbyte;
			if(ofbyte != 8)
			{
				break;
			}
		}
		return total;
	}
	
	private static byte countLeadingZeroBits(byte v)
	{
		if(v < 0)
		{
			return 0;
		}
		if(v < 1)
		{
			return 8;
		}
		if(v < 2)
		{
			return 7;
		}
		if(v < 4)
		{
			return 6;
		}
		if(v < 8)
		{
			return 5;
		}
		if(v < 16)
		{
			return 4;
		}
		if(v < 32)
		{
			return 3;
		}
		if(v < 64)
		{
			return 2;
		}
		if(v < 128)
		{
			return 1;
		}
		return 0;
	}
}
