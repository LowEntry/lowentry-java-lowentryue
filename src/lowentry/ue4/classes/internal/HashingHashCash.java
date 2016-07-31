package lowentry.ue4.classes.internal;


import java.nio.ByteBuffer;
import java.security.DigestException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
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
	private static final String						dateFormatString	= "yyMMddHHmm";
	private static final String						dateFormatStringB	= "yyMMdd";
	private static final String						dateFormatStringC	= "yyMMddHHmmss";
	
	private static final ThreadLocal<DateFormat>	dateFormat;
	private static final ThreadLocal<DateFormat>	dateFormatB;
	private static final ThreadLocal<DateFormat>	dateFormatC;
	private static final ThreadLocal<MessageDigest>	sha1;
	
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
		
		sha1 = new ThreadLocal<MessageDigest>()
		{
			@Override
			protected MessageDigest initialValue()
			{
				try
				{
					return MessageDigest.getInstance("SHA1");
				}
				catch(NoSuchAlgorithmException e)
				{
					// can never happen
					throw new RuntimeException(e);
				}
			}
		};
		
		for(int i = 0; i < base64cache.length; i++)
		{
			base64cache[i] = base64WithoutLeadingZeroBytes(i);
		}
	}
	
	
	//TODO_NOW: add methods to LowEntry class
	public static String generateHashCash(String resource, Date date, int bits)
	{
		MessageDigest hasher = sha1.get();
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
	
	
	public static boolean validateHashCash(String hashcash)
	{
		try
		{
			String[] parts = hashcash.split(":");
			int version = Integer.parseInt(parts[0]);
			if(version == 0)
			{
				return (countLeadingZeroBits(LowEntry.sha1(LowEntry.stringToBytesUtf8(hashcash))) == 20);
			}
			if(version == 1)
			{
				int bits = Integer.parseInt(parts[1]);
				return (countLeadingZeroBits(LowEntry.sha1(LowEntry.stringToBytesUtf8(hashcash))) >= bits);
			}
			return false;
		}
		catch(Throwable e)
		{
			return false;
		}
	}
	
	
	public static ParsedHashCash parseHashCash(String hashcash)
	{
		try
		{
			String[] parts = hashcash.split(":");
			int version = Integer.parseInt(parts[0]);
			if(version == 0)
			{
				if(countLeadingZeroBits(LowEntry.sha1(LowEntry.stringToBytesUtf8(hashcash))) == 20)
				{
					return new ParsedHashCash(true, parts[2], parseDateString(parts[1]), 20);
				}
			}
			else if(version == 1)
			{
				int bits = Integer.parseInt(parts[1]);
				if(countLeadingZeroBits(LowEntry.sha1(LowEntry.stringToBytesUtf8(hashcash))) >= bits)
				{
					return new ParsedHashCash(true, parts[3], parseDateString(parts[2]), bits);
				}
			}
		}
		catch(Throwable e)
		{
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
