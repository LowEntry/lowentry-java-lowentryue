package lowentry.ue4.library;


import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Iterator;
import java.util.Map.Entry;

import javax.xml.bind.DatatypeConverter;

import lowentry.ue4.classes.JsonArrayItem;
import lowentry.ue4.classes.JsonObjectItem;
import lowentry.ue4.classes.internal.CompressionLzf;
import lowentry.ue4.classes.internal.EncryptionAes;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;


public class LowEntry
{
	public static final JsonFactory	FACTORY	= new JsonFactory();
	
	
	/**
	 * Prints the stack trace from the Exception immediately, instead of doing it non-blocking / async.
	 */
	public static void printStackTrace(Exception e)
	{
		if(e == null)
		{
			return;
		}
		ByteArrayOutputStream baos = new ByteArrayOutputStream();
		PrintStream ps = new PrintStream(baos);
		e.printStackTrace(ps);
		System.err.print(baos.toString());
		try
		{
			ps.close();
		}
		catch(Exception e2)
		{
		}
		try
		{
			baos.close();
		}
		catch(Exception e2)
		{
		}
	}
	
	
	/**
	 * Calls Thread.sleep(millis) and handles any thrown Exceptions.
	 */
	public static void sleep(long millis)
	{
		try
		{
			Thread.sleep(millis);
		}
		catch(Exception e)
		{
		}
	}
	
	
	/**
	 * Creates a string with the given length.<br>
	 * <br>
	 * Mimics the UE4 blueprint.
	 */
	public static String createString(int length, String filler)
	{
		if(length <= 0)
		{
			return "";
		}
		
		int steps = filler.length();
		if(steps <= 0)
		{
			filler = " ";
			steps = filler.length();
		}
		int overflow = (steps - (length % steps)) % steps;
		
		StringBuilder stringBuilder = new StringBuilder();
		if(overflow <= 0)
		{
			for(int i = 0; i < length; i += steps)
			{
				stringBuilder.append(filler);
			}
		}
		else
		{
			for(int i = steps; i < length; i += steps)
			{
				stringBuilder.append(filler);
			}
			stringBuilder.append(filler.substring(0, (steps - overflow)));
		}
		return stringBuilder.toString();
	}
	
	
	/**
	 * Tries to convert the given bytes into a string, returns null if it fails.<br>
	 * This method will fail if the given bytes are not a UTF-8 encoded string.<br>
	 * <br>
	 * Mimics the UE4 blueprint.
	 */
	public static String bytesToStringUtf8(byte[] bytes)
	{
		if(bytes == null)
		{
			return "";
		}
		try
		{
			return new String(bytes, "UTF-8");
		}
		catch(Exception e)
		{
			return "";
		}
	}
	
	/**
	 * Converts the given string into bytes.<br>
	 * <br>
	 * Mimics the UE4 blueprint.
	 */
	public static byte[] stringToBytesUtf8(String string)
	{
		if(string == null)
		{
			return new byte[0];
		}
		try
		{
			return string.getBytes("UTF-8");
		}
		catch(Exception e)
		{
			return new byte[0];
		}
	}
	
	
	/**
	 * Converts the given bytes into a Base64 string.<br>
	 * <br>
	 * Mimics the UE4 blueprint.
	 */
	public static String bytesToBase64(byte[] bytes)
	{
		if(bytes == null)
		{
			return "";
		}
		return Base64.getEncoder().encodeToString(bytes);
	}
	
	/**
	 * Tries to convert the given Base64 string into bytes, returns an empty array if it fails.<br>
	 * This method will fail if the given string is not a Base64 string.<br>
	 * <br>
	 * Mimics the UE4 blueprint.
	 */
	public static byte[] base64ToBytes(String base64)
	{
		if(base64 == null)
		{
			return new byte[0];
		}
		try
		{
			return Base64.getDecoder().decode(base64);
		}
		catch(Exception e)
		{
			return new byte[0];
		}
	}
	
	
	/**
	 * Converts the given bytes into a Hexadecimal (Base16) string.<br>
	 * <br>
	 * Mimics the UE4 blueprint.
	 */
	public static String bytesToHex(byte[] bytes)
	{
		if(bytes == null)
		{
			return "";
		}
		return DatatypeConverter.printHexBinary(bytes);
	}
	
	/**
	 * Tries to convert the given Hexadecimal (Base16) string into bytes, returns an empty array if it fails.<br>
	 * This method will fail if the given string is not a Hexadecimal (Base16) string.<br>
	 * <br>
	 * Mimics the UE4 blueprint.
	 */
	public static byte[] hexToBytes(String hex)
	{
		if(hex == null)
		{
			return new byte[0];
		}
		try
		{
			return DatatypeConverter.parseHexBinary(hex);
		}
		catch(Exception e)
		{
			return new byte[0];
		}
	}
	
	
	/**
	 * Generates a MD5 hash, always returns 16 bytes.<br>
	 * <br>
	 * Mimics the UE4 blueprint.
	 */
	public static byte[] md5(byte[] bytes)
	{
		if(bytes == null)
		{
			bytes = new byte[0];
		}
		try
		{
			return MessageDigest.getInstance("MD5").digest(bytes);
		}
		catch(Exception e)
		{
			return new byte[0];
		}
	}
	
	/**
	 * Generates a SHA1 hash, always returns 20 bytes.<br>
	 * <br>
	 * Mimics the UE4 blueprint.
	 */
	public static byte[] sha1(byte[] bytes)
	{
		if(bytes == null)
		{
			bytes = new byte[0];
		}
		try
		{
			return MessageDigest.getInstance("SHA1").digest(bytes);
		}
		catch(Exception e)
		{
			return new byte[0];
		}
	}
	
	
	/**
	 * Parses the given JSON string into a JsonNode, which can be used to traverse the JSON data.
	 */
	public static JsonNode parseJsonString(String json) throws IOException
	{
		ObjectMapper mapper = new ObjectMapper(FACTORY);
		return mapper.readTree(json);
	}
	
	/**
	 * Serializes the given object into JSON.<br>
	 * The given object could be anything, usually it is a HashMap or an array.
	 */
	public static String toJsonString(Object object, boolean prettyPrint) throws IOException
	{
		ObjectMapper mapper = new ObjectMapper(FACTORY);
		mapper.configure(SerializationFeature.INDENT_OUTPUT, prettyPrint);
		mapper.configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true);
		mapper.configure(SerializationFeature.WRITE_EMPTY_JSON_ARRAYS, true);
		mapper.configure(SerializationFeature.WRITE_NULL_MAP_VALUES, true);
		return mapper.writeValueAsString(object);
	}
	
	/**
	 * Turns the child nodes into JsonObjectItems.
	 */
	public static ArrayList<JsonObjectItem> getObjectNodes(JsonNode node)
	{
		ArrayList<JsonObjectItem> list = new ArrayList<JsonObjectItem>();
		if(node == null)
		{
			return list;
		}
		if(node.isObject())
		{
			Iterator<Entry<String,JsonNode>> iterator = node.fields();
			while(iterator.hasNext())
			{
				Entry<String,JsonNode> entry = iterator.next();
				list.add(new JsonObjectItem(entry.getKey(), entry.getValue()));
			}
			return list;
		}
		else
		{
			int i = 0;
			for(JsonNode subnode : node)
			{
				list.add(new JsonObjectItem("" + i, subnode));
				i++;
			}
			return list;
		}
	}
	
	/**
	 * Turns the child nodes into JsonArrayItems.
	 */
	public static ArrayList<JsonArrayItem> getArrayNodes(JsonNode node)
	{
		ArrayList<JsonArrayItem> list = new ArrayList<JsonArrayItem>();
		if(node == null)
		{
			return list;
		}
		int i = 0;
		for(JsonNode subnode : node)
		{
			list.add(new JsonArrayItem(i, subnode));
			i++;
		}
		return list;
	}
	
	/**
	 * Prints the entire node tree, for debugging purposes.
	 */
	public static void printNodeTree(JsonNode node)
	{
		try
		{
			System.out.println(toJsonString(node, true));
		}
		catch(Exception e)
		{
		}
	}
	
	
	/**
	 * Encrypts the given bytes with AES.<br>
	 * <br>
	 * Mimics the UE4 blueprint.
	 */
	public static byte[] encryptAes(byte[] data, byte[] key)
	{
		return EncryptionAes.encrypt(data, key);
	}
	
	/**
	 * Decrypts the given bytes with AES.<br>
	 * <br>
	 * Mimics the UE4 blueprint.
	 */
	public static byte[] decryptAes(byte[] data, byte[] key)
	{
		return EncryptionAes.decrypt(data, key);
	}
	
	
	/**
	 * Compresses the given bytes with LZF, with a strength of 5.<br>
	 * <br>
	 * Mimics the UE4 blueprint.
	 */
	public static byte[] compressLzf(byte[] data)
	{
		return CompressionLzf.compress(data);
	}
	
	/**
	 * Compresses the given bytes with LZF, with the given strength.<br>
	 * The strength has to be between 1 (fast and low memory usage) and 10 (smaller compressed size).<br>
	 * <br>
	 * A higher strength does not automatically mean the compressed size will be smaller, it depends on the given bytes to compress.<br>
	 * <br>
	 * The strength itself will not impact the performance of decompressing, the amount the data is compressed will have an impact on the performance of decompressing.<br>
	 * If strength 1 and 10 yield the same result, the performance of decompressing those results will be exactly the same. <br>
	 * <br>
	 * Mimics the UE4 blueprint.
	 */
	public static byte[] compressLzf(byte[] data, int strength)
	{
		return CompressionLzf.compress(data, strength);
	}
	
	/**
	 * Tries to decompress the given bytes with LZF, returns an empty array if it fails.<br>
	 * This method will fail if the given bytes are not compressed with LZF.<br>
	 * <br>
	 * Mimics the UE4 blueprint.
	 */
	public static byte[] decompressLzf(byte[] data)
	{
		return CompressionLzf.decompress(data);
	}
}
