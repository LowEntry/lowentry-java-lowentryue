package lowentry.ue;


import lowentry.ue.classes.BitDataReader;
import lowentry.ue.classes.ByteDataReader;
import lowentry.ue.classes.SimpleByteDataReader;
import lowentry.ue.library.LowEntry;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;


class DataTest
{
	private static void checkByteData(ByteDataReader reader)
	{
		assertEquals((byte) 200, reader.getByte());
		assertEquals(-5, reader.getInteger());
		assertEquals(127, reader.getPositiveInteger1());
		assertEquals(128, reader.getPositiveInteger1());
		assertEquals(40000, reader.getPositiveInteger2());
		assertEquals(5000000, reader.getPositiveInteger3());
		assertEquals(Long.MIN_VALUE, reader.getLong());
		assertEquals(0.5f, reader.getFloat());
		assertEquals(0.1, reader.getDouble());
		assertTrue(reader.getBoolean());
		assertEquals("h\u00e9 \u4f60", reader.getStringUtf8());
		assertEquals("h\u00e9", reader.getStringLatin1());
		assertArrayEquals(new byte[]{1, 2, 3}, reader.getByteArray());
		assertArrayEquals(new int[]{-1, 0, 1}, reader.getIntegerArray());
		assertArrayEquals(new boolean[]{true, false, true, true, false, false, false, true, true}, reader.getBooleanArray());
		assertArrayEquals(new String[]{"", "a", "b"}, reader.getStringUtf8Array());
		assertEquals(0, reader.remaining());
		assertEquals(0, reader.getInteger(), "reading past the end");
	}
	
	@Test
	void byteData()
	{
		byte[] bytes = LowEntry.writeByteData().addByte((byte) 200).addInteger(-5).addPositiveInteger1(127).addPositiveInteger1(128).addPositiveInteger2(40000).addPositiveInteger3(5000000).addLong(Long.MIN_VALUE).addFloat(0.5f).addDouble(0.1).addBoolean(true).addStringUtf8("h\u00e9 \u4f60").addStringLatin1("h\u00e9").addByteArray(new byte[]{1, 2, 3}).addIntegerArray(new int[]{-1, 0, 1}).addBooleanArray(new boolean[]{true, false, true, true, false, false, false, true, true}).addStringUtf8Array(new String[]{"", "a", "b"}).getBytes();
		checkByteData(LowEntry.readByteData(bytes));
		checkByteData(LowEntry.readByteData(ByteBuffer.wrap(bytes)));
		byte[] inside = LowEntry.mergeBytes(new byte[]{9, 9}, bytes, new byte[]{9});
		checkByteData(LowEntry.readByteData(inside, 2, bytes.length));
		checkByteData(LowEntry.readByteData(ByteBuffer.wrap(inside), 2, bytes.length));
	}
	
	@Test
	void simpleByteData()
	{
		byte[] bytes = LowEntry.writeSimpleByteData().addByte((byte) 7).addInteger(-5).addLong(123456789012L).addBoolean(true).getBytes();
		SimpleByteDataReader reader = LowEntry.readSimpleByteData(bytes);
		assertEquals((byte) 7, reader.getByte());
		assertEquals(-5, reader.getInteger());
		assertEquals(123456789012L, reader.getLong());
		assertTrue(reader.getBoolean());
	}
	
	@Test
	void bitData()
	{
		byte[] bytes = LowEntry.writeBitData().addBit(true).addIntegerLeastSignificantBits(5, 3).addInteger(-5).addStringUtf8("h\u00e9").addBoolean(false).addLong(Long.MAX_VALUE).getBytes();
		BitDataReader reader = LowEntry.readBitData(bytes);
		assertTrue(reader.getBit());
		assertEquals(5, reader.getIntegerLeastSignificantBits(3));
		assertEquals(-5, reader.getInteger());
		assertEquals("h\u00e9", reader.getStringUtf8());
		assertFalse(reader.getBoolean());
		assertEquals(Long.MAX_VALUE, reader.getLong());
	}
	
	@Test
	void brokenDataNeverThrows()
	{
		for(int size = 0; size < 200; size++)
		{
			byte[] bytes = BytesTest.noise(size, size);
			ByteDataReader byteReader = LowEntry.readByteData(bytes);
			byteReader.getStringUtf8Array();
			byteReader.getBooleanArray();
			byteReader.getByteArray();
			byteReader.getPositiveInteger3Array();
			BitDataReader bitReader = LowEntry.readBitData(bytes);
			bitReader.getStringUtf8();
			bitReader.getByteArray();
		}
	}
	
	@Test
	void json()
	{
		Map<String,Object> object = new LinkedHashMap<>();
		object.put("text", "a \"b\" \u4f60");
		object.put("list", new int[]{1, 2});
		String json = LowEntry.toJsonString(object, false);
		assertEquals("{\"list\":[1,2],\"text\":\"a \\\"b\\\" \u4f60\"}", json);
		assertEquals("a \"b\" \u4f60", LowEntry.parseJsonString(json).get("text").asText());
		assertEquals(2, LowEntry.getArrayNodes(LowEntry.parseJsonString(json).get("list")).size());
		assertNull(LowEntry.parseJsonString("{\"a\":"));
	}
	
	@Test
	void lzf()
	{
		for(int size : new int[]{0, 1, 2, 3, 4, 31, 32, 33, 255, 1000, 65535, 65536, 300000})
		{
			byte[] repeating = new byte[size];
			for(int i = 0; i < size; i++)
			{
				repeating[i] = (byte) "Low Entry ".charAt(i % 10);
			}
			assertArrayEquals(repeating, LowEntry.decompressLzf(LowEntry.compressLzf(repeating)), size + " repeating bytes");
			assertArrayEquals(BytesTest.noise(size, size), LowEntry.decompressLzf(LowEntry.compressLzf(BytesTest.noise(size, size))), size + " random bytes");
			if(size >= 1000)
			{
				assertTrue(LowEntry.compressLzf(repeating).length < (size / 5));
			}
		}
	}
	
	@Test
	void lzfBrokenInputNeverThrows()
	{
		for(int size = 0; size < 300; size++)
		{
			LowEntry.decompressLzf(BytesTest.noise(size, size));
		}
		byte[] good = LowEntry.compressLzf("a".repeat(5000).getBytes());
		for(int size = 0; size < good.length; size++)
		{
			LowEntry.decompressLzf(LowEntry.bytesSubArray(good, 0, size));
		}
	}
}
