package lowentry.ue;


import lowentry.ue.library.LowEntry;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;


class BytesTest
{
	/** Always the same bytes for the same seed */
	static byte[] noise(int length, long seed)
	{
		byte[] bytes = new byte[length];
		new Random(seed).nextBytes(bytes);
		return bytes;
	}
	
	static byte[] hex(String hex)
	{
		return HexFormat.of().parseHex(hex);
	}
	
	
	@Test
	void textFormats()
	{
		assertEquals("Zm9vYg==", LowEntry.bytesToBase64("foob".getBytes(StandardCharsets.UTF_8)));
		assertEquals("00ffa1", LowEntry.bytesToHex(hex("00ffa1")).toLowerCase());
		assertEquals("00000101", LowEntry.bytesToBinary(hex("05")));
		assertArrayEquals(hex("00ffa1"), LowEntry.hexToBytes("00fFA1"));
		for(int size = 0; size < 40; size++)
		{
			byte[] bytes = noise(size, size);
			assertArrayEquals(bytes, LowEntry.base64ToBytes(LowEntry.bytesToBase64(bytes)));
			assertArrayEquals(bytes, LowEntry.hexToBytes(LowEntry.bytesToHex(bytes)));
			assertArrayEquals(bytes, LowEntry.hexToBytes(LowEntry.bytesToHex(bytes, true)));
			assertArrayEquals(bytes, LowEntry.binaryToBytes(LowEntry.bytesToBinary(bytes)));
			assertArrayEquals(bytes, LowEntry.bitStringToBytes(LowEntry.bytesToBitString(bytes)));
		}
	}
	
	@Test
	void texts()
	{
		String text = "a\u00e9\u4f60\uD83D\uDE00";
		assertArrayEquals(hex("61c3a9e4bda0f09f9880"), LowEntry.stringToBytesUtf8(text));
		assertEquals(text, LowEntry.bytesToStringUtf8(LowEntry.stringToBytesUtf8(text)));
		assertEquals("a\u00e9", LowEntry.bytesToStringLatin1(LowEntry.stringToBytesLatin1("a\u00e9")));
		assertEquals(2, LowEntry.stringCountOccurrences("abcabc", "bc"));
		assertEquals("2026-12-24T13:05:09", LowEntry.getDateStringIso(new Date(1798117509000L)).substring(0, 19));
	}
	
	@Test
	void increaseNumericString()
	{
		assertEquals("1", LowEntry.increaseNumericStringByOne("0"));
		assertEquals("10", LowEntry.increaseNumericStringByOne("9"));
		assertEquals("200", LowEntry.increaseNumericStringByOne("199"));
		assertEquals("100000000000000000000", LowEntry.increaseNumericStringByOne("99999999999999999999"));
		assertEquals("06", LowEntry.increaseNumericStringByOne("05"));
		assertEquals("1", LowEntry.increaseNumericStringByOne(""));
	}
	
	@Test
	void numbers()
	{
		assertArrayEquals(hex("01020304"), LowEntry.integerToBytes(0x01020304));
		assertArrayEquals(hex("3f800000"), LowEntry.floatToBytes(1.0f));
		assertArrayEquals(hex("3ff0000000000000"), LowEntry.doubleToBytes(1.0));
		for(int value : new int[]{0, 1, -1, 127, 128, 255, 256, Integer.MIN_VALUE, Integer.MAX_VALUE})
		{
			assertEquals(value, LowEntry.bytesToInteger(LowEntry.integerToBytes(value)));
		}
		for(long value : new long[]{0, -1, Long.MIN_VALUE, Long.MAX_VALUE, 0x0102030405060708L})
		{
			assertEquals(value, LowEntry.bytesToLong(LowEntry.longToBytes(value)));
		}
		assertEquals(0x0102, LowEntry.bytesToInteger(hex("0102")));
		assertEquals(0x030405, LowEntry.bytesToInteger(hex("0102030405"), 2, 100));
		assertEquals(0, LowEntry.bytesToInteger(new byte[0]));
		assertTrue(LowEntry.bytesToBoolean(LowEntry.booleanToBytes(true)));
		assertFalse(LowEntry.bytesToBoolean(LowEntry.booleanToBytes(false)));
	}
	
	@Test
	void arrays()
	{
		byte[] bytes = hex("00010203040506070809");
		assertArrayEquals(hex("020304"), LowEntry.bytesSubArray(bytes, 2, 3));
		assertArrayEquals(hex("0809"), LowEntry.bytesSubArray(bytes, 8, 100));
		assertArrayEquals(new byte[0], LowEntry.bytesSubArray(bytes, 50, 3));
		byte[][] split = LowEntry.splitBytes(bytes, 4);
		assertArrayEquals(hex("00010203"), split[0]);
		assertArrayEquals(bytes, LowEntry.mergeBytes(split));
		assertArrayEquals(bytes, LowEntry.mergeBytes(List.of(split)));
		assertTrue(LowEntry.areBytesEqual(bytes, bytes.clone()));
		assertFalse(LowEntry.areBytesEqual(bytes, split[0]));
		assertArrayEquals(bytes, LowEntry.getBytesFromByteBuffer(ByteBuffer.wrap(bytes)));
	}
	
	@Test
	void bits()
	{
		assertEquals((byte) 0b10100000, LowEntry.bitsToByte(LowEntry.byteToBits((byte) 0b10100000)));
		assertTrue(LowEntry.isBitSet((byte) 0b10000000, 8));
		assertEquals((byte) 0b00000100, LowEntry.getByteWithBitSet((byte) 0, 3, true));
		assertEquals((byte) 0b00000101, LowEntry.getByteWithReverseBits((byte) 0b10100000));
		assertEquals((byte) 0b10000001, LowEntry.getByteWithReverseBits((byte) 0b10000001));
		
		byte[] separate = {(byte) 0b10100000, 0b00110000};
		LowEntry.reverseBitsIndividually(separate);
		assertArrayEquals(new byte[]{0b00000101, 0b00001100}, separate);
		
		byte[] combined = {(byte) 0b10100000, 0b00110000};
		LowEntry.reverseBitsCombined(combined);
		assertArrayEquals(new byte[]{0b00001100, 0b00000101}, combined);
		
		for(int index = 0; index < 5; index++)
		{
			for(int length = 0; length <= (8 - index); length++)
			{
				byte[] bytes = noise(8, 1);
				byte[] part = Arrays.copyOfRange(bytes, index, index + length);
				LowEntry.reverseBitsCombined(part);
				byte[] expected = bytes.clone();
				System.arraycopy(part, 0, expected, index, length);
				LowEntry.reverseBitsCombined(bytes, index, length);
				assertArrayEquals(expected, bytes, "index " + index + ", length " + length);
			}
		}
	}
	
	@Test
	void randomBytes()
	{
		assertEquals(0, LowEntry.generateRandomBytes(-5).length);
		assertEquals(32, LowEntry.generateRandomBytes(32).length);
		assertFalse(Arrays.equals(LowEntry.generateRandomBytes(32), LowEntry.generateRandomBytes(32)));
		for(int i = 0; i < 200; i++)
		{
			int length = LowEntry.generateRandomBytes(3, 6).length;
			assertTrue((length >= 3) && (length <= 6));
			int fast = LowEntry.generateRandomBytesFast(3, 6).length;
			assertTrue((fast >= 3) && (fast <= 6));
		}
	}
}
