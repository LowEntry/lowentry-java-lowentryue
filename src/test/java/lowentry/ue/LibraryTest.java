package lowentry.ue;


import lowentry.ue.classes.ParsedHashcash;
import lowentry.ue.classes.internal.HashingSha256;
import lowentry.ue.classes.internal.HashingSha512;
import lowentry.ue.library.LowEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;


/** The functions with an index and a length have to do the same as the ones without, with only that part. LibraryTests.cpp of the plugins has the same rules */
class LibraryTest
{
	private static final int[][] PARTS = {{0, 0}, {0, 1}, {0, 5}, {0, 20}, {0, 100}, {1, 1}, {1, 2}, {1, 3}, {1, 4}, {2, 5}, {2, 6}, {3, 7}, {3, 8}, {3, 100}, {19, 1}, {19, 5}, {20, 1}, {25, 5}, {5, 0}, {5, -3}, {-3, 2}, {-3, 3}, {-3, 8}, {-3, 100}};
	
	/** What the part has to be, made without the library */
	private static byte[] part(byte[] bytes, int index, int length)
	{
		int from = Math.max(0, Math.min(bytes.length, index));
		int to = Math.max(from, (int) Math.max(0, Math.min(bytes.length, (long) index + length)));
		return Arrays.copyOfRange(bytes, from, to);
	}
	
	private static void everyPart(BiConsumer<int[],byte[]> check)
	{
		byte[] bytes = BytesTest.noise(20, 1);
		for(int[] part : PARTS)
		{
			check.accept(part, part(bytes, part[0], part[1]));
		}
	}
	
	
	@Test
	void partsOfBytes()
	{
		byte[] b = BytesTest.noise(20, 1);
		everyPart((p, part) ->
		{
			String what = "index " + p[0] + ", length " + p[1];
			int i = p[0];
			int l = p[1];
			assertArrayEquals(part, LowEntry.bytesSubArray(b, i, l), what);
			assertEquals(LowEntry.bytesToStringUtf8(part), LowEntry.bytesToStringUtf8(b, i, l), what);
			assertEquals(new String(part, StandardCharsets.UTF_8), LowEntry.bytesToStringUtf8(part), what);
			assertEquals(LowEntry.bytesToStringLatin1(part), LowEntry.bytesToStringLatin1(b, i, l), what);
			assertEquals(new String(part, StandardCharsets.ISO_8859_1), LowEntry.bytesToStringLatin1(part), what);
			assertEquals(Base64.getEncoder().encodeToString(part), LowEntry.bytesToBase64(b, i, l), what);
			assertEquals(LowEntry.bytesToHex(part), LowEntry.bytesToHex(b, i, l), what);
			assertEquals(LowEntry.bytesToHex(part, true), LowEntry.bytesToHex(b, i, l, true), what);
			assertEquals(LowEntry.bytesToBinary(part), LowEntry.bytesToBinary(b, i, l), what);
			assertEquals(LowEntry.bytesToBinary(part, true), LowEntry.bytesToBinary(b, i, l, true), what);
			assertEquals(LowEntry.bytesToBitString(part), LowEntry.bytesToBitString(b, i, l), what);
			assertEquals(LowEntry.bytesToBitString(part, true), LowEntry.bytesToBitString(b, i, l, true), what);
			assertEquals(LowEntry.bytesToInteger(part), LowEntry.bytesToInteger(b, i, l), what);
			assertEquals(LowEntry.bytesToLong(part), LowEntry.bytesToLong(b, i, l), what);
			assertEquals(LowEntry.bytesToFloat(part), LowEntry.bytesToFloat(b, i, l), what);
			assertEquals(LowEntry.bytesToDouble(part), LowEntry.bytesToDouble(b, i, l), what);
			assertEquals(LowEntry.bytesToByte(part), LowEntry.bytesToByte(b, i, l), what);
			assertEquals(LowEntry.bytesToBoolean(part), LowEntry.bytesToBoolean(b, i, l), what);
			assertArrayEquals(LowEntry.md5(part), LowEntry.md5(b, i, l), what);
			assertArrayEquals(LowEntry.sha1(part), LowEntry.sha1(b, i, l), what);
			assertArrayEquals(LowEntry.sha256(part), LowEntry.sha256(b, i, l), what);
			assertArrayEquals(LowEntry.sha512(part), LowEntry.sha512(b, i, l), what);
			assertArrayEquals(LowEntry.hash("SHA-384", part), LowEntry.hash("SHA-384", b, i, l), what);
			assertArrayEquals(LowEntry.pearson(part, 5), LowEntry.pearson(b, i, l, 5), what);
			assertArrayEquals(HashingSha256.hash(part), HashingSha256.hash(b, i, l), what);
			assertArrayEquals(HashingSha512.hash(part), HashingSha512.hash(b, i, l), what);
			
			byte[] expected = b.clone();
			byte[] individually = part.clone();
			LowEntry.reverseBitsIndividually(individually);
			System.arraycopy(individually, 0, expected, Math.max(0, Math.min(20, i)), part.length);
			byte[] actual = b.clone();
			LowEntry.reverseBitsIndividually(actual, i, l);
			assertArrayEquals(expected, actual, what);
			
			for(int[] q : PARTS)
			{
				assertEquals(Arrays.equals(part, part(b, q[0], q[1])), LowEntry.areBytesEqual(b, i, l, b.clone(), q[0], q[1]), what + " and " + q[0] + ", " + q[1]);
			}
		});
		byte[] text = {1, 0, 2};
		assertTrue(LowEntry.bytesToBoolean(text, 0, 1));
		assertFalse(LowEntry.bytesToBoolean(text, 1, 1));
		assertFalse(LowEntry.bytesToBoolean(text, 2, 1), "only 1 is true");
		assertFalse(LowEntry.areBytesEqual(new byte[]{1, 2, 3}, 0, 3, new byte[]{1, 2, 4}, 0, 3));
		assertTrue(LowEntry.areBytesEqual(new byte[]{1, 2, 3}, 0, 2, new byte[]{1, 2, 4}, 0, 2));
	}
	
	@Test
	void missingInputGivesNothing()
	{
		for(byte[] nothing : new byte[][]{null, new byte[0]})
		{
			assertEquals(0, LowEntry.bytesSubArray(nothing, 0, 5).length);
			assertEquals("", LowEntry.bytesToStringUtf8(nothing));
			assertEquals("", LowEntry.bytesToStringUtf8(nothing, 0, 5));
			assertEquals("", LowEntry.bytesToStringLatin1(nothing));
			assertEquals("", LowEntry.bytesToStringLatin1(nothing, 0, 5));
			assertEquals("", LowEntry.bytesToBase64(nothing));
			assertEquals("", LowEntry.bytesToBase64(nothing, 0, 5));
			assertEquals("", LowEntry.bytesToHex(nothing));
			assertEquals("", LowEntry.bytesToHex(nothing, 0, 5));
			assertEquals("", LowEntry.bytesToBinary(nothing));
			assertEquals("", LowEntry.bytesToBinary(nothing, 0, 5));
			assertEquals("", LowEntry.bytesToBitString(nothing));
			assertEquals("", LowEntry.bytesToBitString(nothing, 0, 5));
			assertEquals(0, LowEntry.bytesToInteger(nothing));
			assertEquals(0, LowEntry.bytesToInteger(nothing, 0, 5));
			assertEquals(0, LowEntry.bytesToLong(nothing));
			assertEquals(0, LowEntry.bytesToLong(nothing, 0, 5));
			assertEquals(0, LowEntry.bytesToByte(nothing));
			assertEquals(0, LowEntry.bytesToByte(nothing, 0, 5));
			assertFalse(LowEntry.bytesToBoolean(nothing));
			assertFalse(LowEntry.bytesToBoolean(nothing, 0, 5));
			assertFalse(LowEntry.isBitSet(nothing, 1));
			LowEntry.setBit(nothing, 1, true);
			LowEntry.reverseBitsIndividually(nothing);
			LowEntry.reverseBitsIndividually(nothing, 0, 5);
			LowEntry.reverseBitsCombined(nothing);
			LowEntry.reverseBitsCombined(nothing, 0, 5);
			assertEquals("d41d8cd98f00b204e9800998ecf8427e", LowEntry.bytesToHex(LowEntry.md5(nothing)).toLowerCase());
			assertArrayEquals(LowEntry.md5(new byte[0]), LowEntry.md5(nothing, 0, 5));
			byte[][] split = LowEntry.splitBytes(nothing, 3);
			assertEquals(0, split[0].length + split[1].length);
			assertEquals(0, LowEntry.mergeBytes(nothing, nothing).length);
			assertEquals(0, LowEntry.mergeBytes(Arrays.asList(nothing, nothing)).length);
			assertEquals(0, LowEntry.mergeBytes(new byte[][]{nothing}).length);
			assertEquals(0, LowEntry.mergeBytes(Arrays.asList(new byte[][]{nothing})).length);
		}
		assertEquals(0, LowEntry.mergeBytes((byte[][]) null).length);
		assertEquals(0, LowEntry.mergeBytes((List<byte[]>) null).length);
		assertEquals(0, LowEntry.mergeBytes(new ArrayList<>()).length);
		assertEquals(0, LowEntry.mergeBytes(new byte[0][]).length);
		assertFalse(LowEntry.areBytesEqual(null, null));
		assertFalse(LowEntry.areBytesEqual(new byte[1], null));
		assertFalse(LowEntry.areBytesEqual(null, new byte[1]));
		assertFalse(LowEntry.areBytesEqual(null, 0, 1, new byte[1], 0, 1));
		assertFalse(LowEntry.areBytesEqual(new byte[1], 0, 1, null, 0, 1));
		for(String nothing : new String[]{null, ""})
		{
			assertEquals(0, LowEntry.stringToBytesUtf8(nothing).length);
			assertEquals(0, LowEntry.stringToBytesLatin1(nothing).length);
			assertEquals(0, LowEntry.base64ToBytes(nothing).length);
			assertEquals(0, LowEntry.hexToBytes(nothing).length);
			assertEquals(0, LowEntry.binaryToBytes(nothing).length);
			assertEquals(0, LowEntry.bitStringToBytes(nothing).length);
		}
		assertEquals(0, LowEntry.getBytesFromByteBuffer(null).length);
		assertNull(LowEntry.cloneByteBuffer(null));
		assertNull(LowEntry.cloneByteBuffer(null, true));
		assertEquals(0, LowEntry.hash("nonsense", new byte[1]).length);
		assertEquals(0, LowEntry.hash("nonsense", new byte[1], 0, 1).length);
	}
	
	@Test
	void texts()
	{
		byte[] bytes = BytesTest.hex("00ff8001b5");
		assertEquals("00FF8001B5", LowEntry.bytesToHex(bytes));
		assertEquals("00 FF 80 01 B5", LowEntry.bytesToHex(bytes, true));
		assertEquals("0000000011111111100000000000000110110101", LowEntry.bytesToBinary(bytes));
		assertEquals("00000000 11111111 10000000 00000001 10110101", LowEntry.bytesToBinary(bytes, true));
		assertEquals("0000000011111111000000011000000010101101", LowEntry.bytesToBitString(bytes));
		assertEquals("00000000 11111111 00000001 10000000 10101101", LowEntry.bytesToBitString(bytes, true));
		assertArrayEquals(bytes, LowEntry.binaryToBytes("00000000 11111111 10000000 00000001 10110101"));
		assertArrayEquals(bytes, LowEntry.bitStringToBytes("00000000 11111111 00000001 10000000 10101101"));
		assertArrayEquals(bytes, LowEntry.hexToBytes("00 ff 80 01 b5"));
		for(String invalid : new String[]{"0", "0000000", "000000001", "0000000x", "  "})
		{
			assertEquals(0, LowEntry.binaryToBytes(invalid).length, invalid);
			assertEquals(0, LowEntry.bitStringToBytes(invalid).length, invalid);
		}
		assertEquals(0, LowEntry.hexToBytes("abc").length);
		assertEquals(0, LowEntry.base64ToBytes("a").length);
		assertEquals(0, LowEntry.base64ToBytes("****").length);
		
		assertEquals("", LowEntry.createString(0, "abc"));
		assertEquals("", LowEntry.createString(-1, "abc"));
		assertEquals("a", LowEntry.createString(1, "abc"));
		assertEquals("abc", LowEntry.createString(3, "abc"));
		assertEquals("abcab", LowEntry.createString(5, "abc"));
		assertEquals("abcabc", LowEntry.createString(6, "abc"));
		assertEquals("abcabca", LowEntry.createString(7, "abc"));
		assertEquals("   ", LowEntry.createString(3, ""));
	}
	
	@Test
	@Timeout(20)
	void countOccurrences()
	{
		assertEquals(0, LowEntry.stringCountOccurrences("abc", "x"));
		assertEquals(1, LowEntry.stringCountOccurrences("abc", "abc"));
		assertEquals(2, LowEntry.stringCountOccurrences("abcab", "ab"));
		assertEquals(2, LowEntry.stringCountOccurrences("aaaaa", "aa"), "they don't overlap");
		assertEquals(3, LowEntry.stringCountOccurrences("aaa", "a"));
		assertEquals(0, LowEntry.stringCountOccurrences("abc", ""));
		assertEquals(0, LowEntry.stringCountOccurrences("", ""));
	}
	
	@Test
	void bits()
	{
		for(int value = 0; value < 256; value++)
		{
			byte b = (byte) value;
			boolean[] bits = LowEntry.byteToBits(b);
			assertEquals(8, bits.length);
			byte set = 0;
			byte unset = -1;
			byte[] setInArray = new byte[2];
			byte[] unsetInArray = {-1, -1};
			for(int bit = 1; bit <= 8; bit++)
			{
				boolean expected = ((value >> (bit - 1)) & 1) != 0;
				assertEquals(expected, bits[8 - bit]);
				assertEquals(expected, LowEntry.isBitSet(b, bit));
				assertEquals(expected, LowEntry.isBitSet(new byte[]{(byte) ~b, b}, 8 + bit));
				assertEquals(!expected, LowEntry.isBitSet(new byte[]{(byte) ~b, b}, bit));
				set = LowEntry.getByteWithBitSet(set, bit, expected);
				unset = LowEntry.getByteWithBitSet(unset, bit, expected);
				LowEntry.setBit(setInArray, 8 + bit, expected);
				LowEntry.setBit(unsetInArray, 8 + bit, expected);
			}
			assertEquals(b, set);
			assertEquals(b, unset);
			assertArrayEquals(new byte[]{0, b}, setInArray);
			assertArrayEquals(new byte[]{-1, b}, unsetInArray);
			assertEquals(b, LowEntry.bitsToByte(bits));
			assertEquals(b, LowEntry.bitsToByte(bits[0], bits[1], bits[2], bits[3], bits[4], bits[5], bits[6], bits[7]));
			assertEquals((byte) (Integer.reverse(value) >>> 24), LowEntry.getByteWithReverseBits(b));
			for(int[] part : new int[][]{{0, 8}, {0, 100}, {0, 0}, {0, 1}, {0, 5}, {2, 3}, {3, 100}, {7, 1}, {8, 1}, {-2, 5}, {-2, 1}, {3, -1}})
			{
				int expected = 0;
				int to = Math.min(8, part[0] + part[1]);
				for(int i = Math.max(0, part[0]); i < to; i++)
				{
					expected |= bits[i] ? (128 >> (i - Math.max(0, part[0]))) : 0;
				}
				assertEquals((byte) expected, LowEntry.bitsToByte(bits, part[0], part[1]), "value " + value + ", part " + part[0] + ", " + part[1]);
			}
			for(int length = 0; length < 8; length++)
			{
				assertEquals((byte) (value & (0xff00 >> length)), LowEntry.bitsToByte(Arrays.copyOf(bits, length)));
			}
		}
		assertEquals(0, LowEntry.bitsToByte((boolean[]) null));
		assertEquals(0, LowEntry.bitsToByte(null, 0, 8));
		assertEquals(0, LowEntry.bitsToByte(new boolean[0], 0, 8));
		assertFalse(LowEntry.isBitSet(new byte[]{-1}, 9));
		byte[] bytes = {0};
		LowEntry.setBit(bytes, 9, true);
		assertArrayEquals(new byte[]{0}, bytes);
	}
	
	@Test
	void numbers()
	{
		for(int seed = 0; seed < 200; seed++)
		{
			byte[] bytes = BytesTest.noise(8, seed);
			long value = new BigInteger(bytes).longValue();
			assertEquals(value, LowEntry.bytesToLong(bytes));
			assertArrayEquals(bytes, LowEntry.longToBytes(value));
			assertEquals((int) (value >> 32), LowEntry.bytesToInteger(bytes));
			assertArrayEquals(Arrays.copyOf(bytes, 4), LowEntry.integerToBytes((int) (value >> 32)));
			for(int length = 0; length < 8; length++)
			{
				assertEquals(new BigInteger(1, Arrays.copyOf(bytes, length)).longValue(), LowEntry.bytesToLong(Arrays.copyOf(bytes, length)));
			}
		}
		assertEquals(-1.5f, LowEntry.bytesToFloat(LowEntry.floatToBytes(-1.5f)));
		assertEquals(-0.1, LowEntry.bytesToDouble(LowEntry.doubleToBytes(-0.1)));
		assertArrayEquals(new byte[]{5}, LowEntry.byteToBytes((byte) 5));
		assertEquals(5, LowEntry.bytesToByte(new byte[]{5, 6}));
		assertTrue(LowEntry.byteToBoolean((byte) 1));
		assertFalse(LowEntry.byteToBoolean((byte) 0));
		assertFalse(LowEntry.byteToBoolean((byte) 2));
		assertEquals(1, LowEntry.booleanToByte(true));
		assertEquals(0, LowEntry.booleanToByte(false));
		assertArrayEquals(new byte[]{1}, LowEntry.booleanToBytes(true));
		assertArrayEquals(new byte[]{0}, LowEntry.booleanToBytes(false));
	}
	
	@Test
	void splitAndMerge()
	{
		byte[] bytes = BytesTest.noise(10, 1);
		for(int length = -2; length < 13; length++)
		{
			byte[][] split = LowEntry.splitBytes(bytes, length);
			assertArrayEquals(part(bytes, 0, length), split[0]);
			assertArrayEquals(bytes, LowEntry.mergeBytes(split));
			assertArrayEquals(bytes, LowEntry.mergeBytes(split[0], null, split[1]));
			assertArrayEquals(bytes, LowEntry.mergeBytes(Arrays.asList(null, split[0], split[1], new byte[0])));
		}
		assertArrayEquals(bytes, LowEntry.mergeBytes(new byte[][]{bytes}));
		assertArrayEquals(bytes, LowEntry.mergeBytes(List.of(bytes)));
	}
	
	@Test
	void byteBuffers()
	{
		byte[] bytes = BytesTest.noise(20, 1);
		for(boolean direct : new boolean[]{false, true})
		{
			ByteBuffer buffer = direct ? ByteBuffer.allocateDirect(20) : ByteBuffer.allocate(20);
			buffer.put(bytes);
			buffer.position(5);
			buffer.limit(15);
			assertArrayEquals(Arrays.copyOfRange(bytes, 5, 15), LowEntry.getBytesFromByteBuffer(buffer));
			assertEquals(5, buffer.position(), "reading doesn't change the position");
			ByteBuffer copy = LowEntry.cloneByteBuffer(buffer);
			assertEquals(5, buffer.position(), "copying doesn't change the position");
			assertEquals(direct, copy.isDirect());
			assertEquals(!direct, LowEntry.cloneByteBuffer(buffer, !direct).isDirect());
			assertEquals(0, copy.position());
			assertArrayEquals(Arrays.copyOfRange(bytes, 5, 15), LowEntry.getBytesFromByteBuffer(copy));
			copy.put(0, (byte) ~bytes[5]);
			assertEquals(bytes[5], buffer.get(5), "the copy is independent");
		}
	}
	
	@Test
	void arraysOfObjects()
	{
		assertArrayEquals(new byte[]{1, 0, 3}, LowEntry.toByteArray(new Byte[]{1, null, 3}));
		assertArrayEquals(new byte[]{1, 0, 3}, LowEntry.toByteArray(Arrays.asList((byte) 1, null, (byte) 3)));
		assertArrayEquals(new short[]{1, 0, 3}, LowEntry.toShortArray(new Short[]{1, null, 3}));
		assertArrayEquals(new short[]{1, 0, 3}, LowEntry.toShortArray(Arrays.asList((short) 1, null, (short) 3)));
		assertArrayEquals(new int[]{1, 0, 3}, LowEntry.toIntArray(new Integer[]{1, null, 3}));
		assertArrayEquals(new int[]{1, 0, 3}, LowEntry.toIntArray(Arrays.asList(1, null, 3)));
		assertArrayEquals(new long[]{1, 0, 3}, LowEntry.toLongArray(new Long[]{1L, null, 3L}));
		assertArrayEquals(new long[]{1, 0, 3}, LowEntry.toLongArray(Arrays.asList(1L, null, 3L)));
		assertArrayEquals(new float[]{1, 0, 3}, LowEntry.toFloatArray(new Float[]{1f, null, 3f}));
		assertArrayEquals(new float[]{1, 0, 3}, LowEntry.toFloatArray(Arrays.asList(1f, null, 3f)));
		assertArrayEquals(new double[]{1, 0, 3}, LowEntry.toDoubleArray(new Double[]{1.0, null, 3.0}));
		assertArrayEquals(new double[]{1, 0, 3}, LowEntry.toDoubleArray(Arrays.asList(1.0, null, 3.0)));
		assertArrayEquals(new boolean[]{true, false, false}, LowEntry.toBooleanArray(new Boolean[]{true, null, false}));
		assertArrayEquals(new boolean[]{true, false, false}, LowEntry.toBooleanArray(Arrays.asList(true, null, false)));
		assertArrayEquals(new char[]{'a', 0, 'b'}, LowEntry.toCharArray(new Character[]{'a', null, 'b'}));
		assertArrayEquals(new char[]{'a', 0, 'b'}, LowEntry.toCharArray(Arrays.asList('a', null, 'b')));
		assertArrayEquals(new String[]{"a", "b"}, LowEntry.toStringArray(List.of("a", "b")));
		assertArrayEquals(new Integer[]{1, 2}, LowEntry.toArray(List.of(1, 2), Integer.class));
		assertEquals(0, LowEntry.toByteArray((Byte[]) null).length + LowEntry.toByteArray((List<Byte>) null).length);
		assertEquals(0, LowEntry.toShortArray((Short[]) null).length + LowEntry.toShortArray((List<Short>) null).length);
		assertEquals(0, LowEntry.toIntArray((Integer[]) null).length + LowEntry.toIntArray((List<Integer>) null).length);
		assertEquals(0, LowEntry.toLongArray((Long[]) null).length + LowEntry.toLongArray((List<Long>) null).length);
		assertEquals(0, LowEntry.toFloatArray((Float[]) null).length + LowEntry.toFloatArray((List<Float>) null).length);
		assertEquals(0, LowEntry.toDoubleArray((Double[]) null).length + LowEntry.toDoubleArray((List<Double>) null).length);
		assertEquals(0, LowEntry.toBooleanArray((Boolean[]) null).length + LowEntry.toBooleanArray((List<Boolean>) null).length);
		assertEquals(0, LowEntry.toCharArray((Character[]) null).length + LowEntry.toCharArray((List<Character>) null).length);
		assertEquals(0, LowEntry.toStringArray(null).length);
	}
	
	@Test
	void randomLengths()
	{
		for(int[] range : new int[][]{{3, 6}, {6, 3}, {0, 2}, {4, 4}, {-5, 2}, {2, -5}})
		{
			int min = Math.max(0, Math.min(range[0], range[1]));
			int max = Math.max(range[0], range[1]);
			boolean[] secure = new boolean[10];
			boolean[] fast = new boolean[10];
			for(int i = 0; i < 1000; i++)
			{
				secure[LowEntry.generateRandomBytes(range[0], range[1]).length] = true;
				fast[LowEntry.generateRandomBytesFast(range[0], range[1]).length] = true;
			}
			for(int length = 0; length < 10; length++)
			{
				boolean expected = (length >= min) && (length <= max);
				assertEquals(expected, secure[length], range[0] + " to " + range[1] + ", length " + length);
				assertEquals(expected, fast[length], range[0] + " to " + range[1] + ", length " + length);
			}
		}
		assertEquals(0, LowEntry.generateRandomBytes(0, 0).length);
		assertEquals(0, LowEntry.generateRandomBytesFast(-1, -2).length);
		assertEquals(0, LowEntry.generateRandomBytesFast(-1).length);
		assertFalse(Arrays.equals(LowEntry.generateRandomBytesFast(32), LowEntry.generateRandomBytesFast(32)));
		assertFalse(Arrays.equals(LowEntry.generateRandomBytes(32, 32), LowEntry.generateRandomBytes(32, 32)));
		assertFalse(Arrays.equals(LowEntry.generateRandomBytesFast(32, 32), LowEntry.generateRandomBytesFast(32, 32)));
	}
	
	@Test
	void hashes() throws Exception
	{
		for(int size = 0; size < 300; size++)
		{
			byte[] data = BytesTest.noise(size, size);
			assertArrayEquals(MessageDigest.getInstance("SHA-256").digest(data), HashingSha256.hash(data), "size " + size);
			assertArrayEquals(MessageDigest.getInstance("SHA-512").digest(data), HashingSha512.hash(data), "size " + size);
		}
		// the same bytes as in LibraryTests.cpp of the plugins
		assertEquals("", LowEntry.bytesToHex(LowEntry.pearson(new byte[]{1}, 0)));
		assertEquals(LowEntry.bytesToHex(LowEntry.pearson(new byte[]{1, 2, 3}, 20)).substring(0, 10), LowEntry.bytesToHex(LowEntry.pearson(new byte[]{1, 2, 3}, 5)));
		assertNotEquals(LowEntry.bytesToHex(LowEntry.pearson(new byte[]{1, 2, 3}, 8)), LowEntry.bytesToHex(LowEntry.pearson(new byte[]{1, 2, 4}, 8)));
		assertArrayEquals(LowEntry.bcrypt(new byte[]{2, 3}, new byte[16], 4), LowEntry.bcrypt(new byte[]{1, 2, 3, 4}, 1, 2, new byte[16], 4));
	}
	
	/** The same result is in LibraryTests.cpp of the plugins */
	@Test
	void hashesAreTheSameAsInThePlugins() throws Exception
	{
		MessageDigest all = MessageDigest.getInstance("MD5");
		for(int size = 0; size < 300; size++)
		{
			byte[] data = new byte[size];
			for(int i = 0; i < size; i++)
			{
				data[i] = (byte) ((i * 7) + size);
			}
			all.update(LowEntry.md5(data));
			all.update(LowEntry.sha1(data));
			all.update(LowEntry.sha256(data));
			all.update(LowEntry.sha512(data));
			all.update(LowEntry.pearson(data, 20));
		}
		assertEquals("3adc8402ca111daad0cdadfc79120f1a", LowEntry.bytesToHex(all.digest()).toLowerCase());
	}
	
	@Test
	void hashcash()
	{
		Date date = new Date(1798117509000L);
		String hash = LowEntry.hashcash("some:resource", date, 10);
		assertTrue(hash.startsWith("1:10:261224130509:some:resource::"), hash);
		ParsedHashcash parsed = LowEntry.parseHashcash(hash);
		assertTrue(parsed.isValid());
		assertEquals("some:resource", parsed.getResource());
		assertEquals(date, parsed.getDate());
		assertEquals(10, parsed.getBits());
		assertTrue(LowEntry.parseHashcash(LowEntry.hashcash((String) null, 1)).isValid());
		
		// an official example of version 1, and one of version 0
		ParsedHashcash official = LowEntry.parseHashcash("1:20:1303030600:adam@cypherspace.org::McMybZIhxKXu57jd:ckvi");
		assertTrue(official.isValid());
		assertEquals("adam@cypherspace.org", official.getResource());
		assertEquals(20, official.getBits());
		
		for(String invalid : new String[]{null, "", "nonsense", "1:20:1303030600:adam@cypherspace.org::McMybZIhxKXu57jd:ckvj", "1:abc:260101:x::a:b", "1::260101:x::a:b", "1:99999999999:260101:x::a:b", "1:1:nonsense:x::a:b", "2:1:260101:x::a:b", "1:1:260101:x:a", "0:nonsense:x:a:b:c", ":::::::", "1:0:261399:x::a:b"})
		{
			ParsedHashcash p = LowEntry.parseHashcash(invalid);
			assertFalse(p.isValid(), invalid);
			assertNull(p.getResource());
		}
		ParsedHashcash old = LowEntry.parseHashcash("0:030626:adam:cypherspace.org:x:a:6470e06d773e05a8");
		assertTrue(old.isValid());
		assertEquals("adam:cypherspace.org", old.getResource());
		
		// the amount of bits is what the hash really has
		for(int bits = 0; bits <= 12; bits++)
		{
			byte[] sha1 = LowEntry.sha1(LowEntry.stringToBytesUtf8(LowEntry.hashcash("x", date, bits)));
			assertTrue(new BigInteger(1, sha1).bitLength() <= (160 - bits), "bits " + bits);
		}
		int accepted = 0;
		for(int i = 0; i < 2000; i++)
		{
			accepted += LowEntry.parseHashcash("1:4:260101:x::a:" + i).isValid() ? 1 : 0;
		}
		assertTrue((accepted > 60) && (accepted < 200), "1 in 16 has 4 bits by accident, " + accepted + " of 2000 were accepted");
		
		assertEquals(2, LowEntry.hashcash(new String[]{"a", "b"}, 2).length);
		assertEquals("b", LowEntry.parseHashcash(LowEntry.hashcash(new String[]{"a", "b"}, date, 2))[1].getResource());
		assertEquals(0, LowEntry.hashcash((String[]) null, 2).length);
		assertEquals(0, LowEntry.parseHashcash((String[]) null).length);
	}
	
	@Test
	void parsedHashcashIsComparable()
	{
		Date date = new Date(5000);
		ParsedHashcash a = new ParsedHashcash(true, "x", date, 5);
		ParsedHashcash same = new ParsedHashcash(true, new String("x"), new Date(5000), 5);
		assertEquals(a, same);
		assertEquals(a.hashCode(), same.hashCode());
		assertEquals(a, a);
		assertEquals(new ParsedHashcash(false, null, null, 0), new ParsedHashcash(false, null, null, 0));
		for(ParsedHashcash other : new ParsedHashcash[]{new ParsedHashcash(false, "x", date, 5), new ParsedHashcash(true, "y", date, 5), new ParsedHashcash(true, null, date, 5), new ParsedHashcash(true, "x", new Date(6000), 5), new ParsedHashcash(true, "x", null, 5), new ParsedHashcash(true, "x", date, 6)})
		{
			assertNotEquals(a, other);
			assertNotEquals(other, a);
		}
		assertNotEquals(a, "x");
		assertTrue(a.toString().contains("\"x\"") && a.toString().contains("bits=5"));
		assertTrue(new ParsedHashcash(false, null, null, 0).toString().contains("invalid"));
	}
	
	@Test
	void json()
	{
		assertEquals(3, LowEntry.getObjectNodes(LowEntry.parseJsonString("{\"a\":1,\"b\":[2],\"c\":null}")).size());
		assertEquals("b", LowEntry.getObjectNodes(LowEntry.parseJsonString("{\"a\":1,\"b\":[2]}")).get(1).key);
		assertEquals("1", LowEntry.getObjectNodes(LowEntry.parseJsonString("[7,8]")).get(1).key);
		assertEquals(8, LowEntry.getObjectNodes(LowEntry.parseJsonString("[7,8]")).get(1).value.asInt());
		assertEquals(1, LowEntry.getArrayNodes(LowEntry.parseJsonString("[7,8]")).get(1).index);
		assertEquals(8, LowEntry.getArrayNodes(LowEntry.parseJsonString("[7,8]")).get(1).value.asInt());
		assertEquals(0, LowEntry.getObjectNodes(null).size());
		assertEquals(0, LowEntry.getArrayNodes(null).size());
		assertNull(LowEntry.parseJsonString(null));
		assertEquals("[1,2]", LowEntry.toJsonString(new int[]{1, 2}));
		assertTrue(LowEntry.toJsonString(new int[]{1, 2}, true).length() > 5);
	}
	
	@Test
	void units()
	{
		assertEquals(3000L, LowEntry.Millis.SECONDS(3));
		assertEquals(180000L, LowEntry.Millis.MINUTES(3));
		assertEquals(10800000L, LowEntry.Millis.HOURS(3));
		assertEquals(259200000L, LowEntry.Millis.DAYS(3));
		assertEquals(1814400000L, LowEntry.Millis.WEEKS(3));
		assertEquals(3L, LowEntry.Millis.MILLISECONDS(3));
		assertEquals(3L, LowEntry.Millis.NANOSECONDS(3000000));
		assertEquals(1500.0, LowEntry.Millis.SECONDS(1.5));
		assertEquals(3000000000L, LowEntry.Nanos.SECONDS(3));
		assertEquals(180000000000L, LowEntry.Nanos.MINUTES(3));
		assertEquals(10800000000000L, LowEntry.Nanos.HOURS(3));
		assertEquals(259200000000000L, LowEntry.Nanos.DAYS(3));
		assertEquals(1814400000000000L, LowEntry.Nanos.WEEKS(3));
		assertEquals(3000000L, LowEntry.Nanos.MILLISECONDS(3));
		assertEquals(3L, LowEntry.Nanos.NANOSECONDS(3));
		assertEquals(1500000000.0, LowEntry.Nanos.SECONDS(1.5));
	}
	
	@Test
	void time() throws Exception
	{
		assertEquals(LowEntry.getDateStringIso(new Date(1798117509000L)), LowEntry.getDateStringIso(1798117509000L));
		assertNotNull(LowEntry.getDateStringIso(null));
		assertTrue(Math.abs(LowEntry.cachedCurrentTimeMillis() - System.currentTimeMillis()) < 5000);
		long start = LowEntry.millis();
		long since = LowEntry.millisSinceStart();
		LowEntry.sleep(30);
		assertTrue(LowEntry.millis() > start);
		assertTrue(LowEntry.millisSinceStart() > since);
		assertTrue(LowEntry.getStackTrace(new RuntimeException("text")).contains("text"));
		assertSame(LowEntry.hashingDigestMd5.get(), LowEntry.hashingDigestMd5.get());
	}
}
