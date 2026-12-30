package lowentry.ue;


import lowentry.ue.classes.BitDataReader;
import lowentry.ue.classes.BitDataWriter;
import lowentry.ue.classes.ByteDataReader;
import lowentry.ue.classes.ByteDataWriter;
import lowentry.ue.library.LowEntry;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;


/** Everything that can be written has to come back the same, from every kind of source. ReaderWriterTests.cpp of the plugins has the same data */
class ReaderWriterTest
{
	/** One value: how it's written, how it's read, and what it should be */
	private static final class Item<W, R>
	{
		final String             name;
		final Consumer<W>        write;
		final Function<R,Object> read;
		final Object             expected;
		
		Item(String name, Consumer<W> write, Function<R,Object> read, Object expected)
		{
			this.name = name;
			this.write = write;
			this.read = read;
			this.expected = expected;
		}
	}
	
	private static void same(Object expected, Object actual, String what)
	{
		assertTrue(Arrays.deepEquals(new Object[]{expected}, new Object[]{actual}), () -> what + ": expected " + Arrays.deepToString(new Object[]{expected}) + " but was " + Arrays.deepToString(new Object[]{actual}));
	}
	
	
	private static final int[]    INTEGERS  = {0, 1, -1, 127, 128, 255, 256, 32767, 32768, 65535, 65536, 8388607, 8388608, 16777216, Integer.MIN_VALUE, Integer.MAX_VALUE};
	private static final int[]    POSITIVES = {0, 1, 127, 128, 32767, 32768, 8388607, 8388608, Integer.MAX_VALUE, 0, 5};
	private static final long[]   LONGS     = {0, 1, -1, 0x0102030405060708L, -0x0102030405060708L, Long.MIN_VALUE, Long.MAX_VALUE};
	private static final float[]  FLOATS    = {0, 1, -1.5f, Float.MIN_VALUE, Float.MAX_VALUE, Float.NEGATIVE_INFINITY};
	private static final double[] DOUBLES   = {0, 1, -1.5, Double.MIN_VALUE, Double.MAX_VALUE, Double.POSITIVE_INFINITY};
	private static final byte[]   BYTES     = {0, 1, 127, -128, -1, 85};
	private static final String[] TEXTS     = {"", "a", "Low Entry", "h\u00e9 \u4f60 \uD83D\uDE00", "x".repeat(127), "y".repeat(128), "z".repeat(1000)};
	private static final String[] LATIN1    = {"", "a", "h\u00e9\u00ff", "y".repeat(200)};
	
	private static boolean[] booleans(int length)
	{
		boolean[] array = new boolean[length];
		for(int i = 0; i < length; i++)
		{
			array[i] = ((i % 3) == 0) || ((i % 7) == 2);
		}
		return array;
	}
	
	private static List<Item<ByteDataWriter,ByteDataReader>> byteItems()
	{
		List<Item<ByteDataWriter,ByteDataReader>> items = new ArrayList<>();
		for(byte v : BYTES) items.add(new Item<>("byte " + v, w -> w.addByte(v), ByteDataReader::getByte, v));
		for(int v : INTEGERS) items.add(new Item<>("integer " + v, w -> w.addInteger(v), ByteDataReader::getInteger, v));
		for(int v : POSITIVES)
		{
			items.add(new Item<>("positive1 " + v, w -> w.addPositiveInteger1(v), ByteDataReader::getPositiveInteger1, v));
			items.add(new Item<>("positive2 " + v, w -> w.addPositiveInteger2(v), ByteDataReader::getPositiveInteger2, v));
			items.add(new Item<>("positive3 " + v, w -> w.addPositiveInteger3(v), ByteDataReader::getPositiveInteger3, v));
		}
		items.add(new Item<>("positive1 -5", w -> w.addPositiveInteger1(-5), ByteDataReader::getPositiveInteger1, 0));
		items.add(new Item<>("positive2 -5", w -> w.addPositiveInteger2(-5), ByteDataReader::getPositiveInteger2, 0));
		items.add(new Item<>("positive3 -5", w -> w.addPositiveInteger3(-5), ByteDataReader::getPositiveInteger3, 0));
		for(long v : LONGS) items.add(new Item<>("long " + v, w -> w.addLong(v), ByteDataReader::getLong, v));
		for(float v : FLOATS) items.add(new Item<>("float " + v, w -> w.addFloat(v), ByteDataReader::getFloat, v));
		for(double v : DOUBLES) items.add(new Item<>("double " + v, w -> w.addDouble(v), ByteDataReader::getDouble, v));
		for(boolean v : new boolean[]{true, false}) items.add(new Item<>("boolean " + v, w -> w.addBoolean(v), ByteDataReader::getBoolean, v));
		for(String v : TEXTS) items.add(new Item<>("text " + v.length(), w -> w.addStringUtf8(v), ByteDataReader::getStringUtf8, v));
		for(String v : LATIN1) items.add(new Item<>("latin1 " + v.length(), w -> w.addStringLatin1(v), ByteDataReader::getStringLatin1, v));
		for(int length : new int[]{0, 1, 127, 128, 1000}) items.add(new Item<>("bytes " + length, w -> w.addByteArray(BytesTest.noise(length, 1)), ByteDataReader::getByteArray, BytesTest.noise(length, 1)));
		for(int length : new int[]{0, 1, 7, 8, 9, 16, 100, 1000}) items.add(new Item<>("booleans " + length, w -> w.addBooleanArray(booleans(length)), ByteDataReader::getBooleanArray, booleans(length)));
		items.add(new Item<>("integers", w -> w.addIntegerArray(INTEGERS), ByteDataReader::getIntegerArray, INTEGERS));
		items.add(new Item<>("positives1", w -> w.addPositiveInteger1Array(POSITIVES), ByteDataReader::getPositiveInteger1Array, POSITIVES));
		items.add(new Item<>("positives2", w -> w.addPositiveInteger2Array(POSITIVES), ByteDataReader::getPositiveInteger2Array, POSITIVES));
		items.add(new Item<>("positives3", w -> w.addPositiveInteger3Array(POSITIVES), ByteDataReader::getPositiveInteger3Array, POSITIVES));
		items.add(new Item<>("longs", w -> w.addLongArray(LONGS), ByteDataReader::getLongArray, LONGS));
		items.add(new Item<>("floats", w -> w.addFloatArray(FLOATS), ByteDataReader::getFloatArray, FLOATS));
		items.add(new Item<>("doubles", w -> w.addDoubleArray(DOUBLES), ByteDataReader::getDoubleArray, DOUBLES));
		items.add(new Item<>("texts", w -> w.addStringUtf8Array(TEXTS), ByteDataReader::getStringUtf8Array, TEXTS));
		items.add(new Item<>("latin1 texts", w -> w.addStringLatin1Array(LATIN1), ByteDataReader::getStringLatin1Array, LATIN1));
		items.add(new Item<>("no bytes", w -> w.addByteArray((byte[]) null), ByteDataReader::getByteArray, new byte[0]));
		items.add(new Item<>("no booleans", w -> w.addBooleanArray((boolean[]) null), ByteDataReader::getBooleanArray, new boolean[0]));
		items.add(new Item<>("no integers", w -> w.addIntegerArray((int[]) null), ByteDataReader::getIntegerArray, new int[0]));
		items.add(new Item<>("no positives1", w -> w.addPositiveInteger1Array((int[]) null), ByteDataReader::getPositiveInteger1Array, new int[0]));
		items.add(new Item<>("no positives2", w -> w.addPositiveInteger2Array((int[]) null), ByteDataReader::getPositiveInteger2Array, new int[0]));
		items.add(new Item<>("no positives3", w -> w.addPositiveInteger3Array((int[]) null), ByteDataReader::getPositiveInteger3Array, new int[0]));
		items.add(new Item<>("no longs", w -> w.addLongArray((long[]) null), ByteDataReader::getLongArray, new long[0]));
		items.add(new Item<>("no floats", w -> w.addFloatArray((float[]) null), ByteDataReader::getFloatArray, new float[0]));
		items.add(new Item<>("no doubles", w -> w.addDoubleArray((double[]) null), ByteDataReader::getDoubleArray, new double[0]));
		items.add(new Item<>("no texts", w -> w.addStringUtf8Array((String[]) null), ByteDataReader::getStringUtf8Array, new String[0]));
		items.add(new Item<>("no latin1 texts", w -> w.addStringLatin1Array((String[]) null), ByteDataReader::getStringLatin1Array, new String[0]));
		items.add(new Item<>("no text", w -> w.addStringUtf8(null), ByteDataReader::getStringUtf8, ""));
		items.add(new Item<>("no latin1 text", w -> w.addStringLatin1(null), ByteDataReader::getStringLatin1, ""));
		return items;
	}
	
	private static List<Item<BitDataWriter,BitDataReader>> bitItems()
	{
		List<Item<BitDataWriter,BitDataReader>> items = new ArrayList<>();
		for(boolean v : new boolean[]{true, false}) items.add(new Item<>("bit " + v, w -> w.addBit(v), BitDataReader::getBit, v));
		for(int bits = 1; bits <= 9; bits++)
		{
			int count = bits;
			for(int v : new int[]{0, 0b10110101, 0xff})
			{
				int low = v & ((1 << Math.min(8, bits)) - 1);
				int high = v & (0xff << (8 - Math.min(8, bits))) & 0xff;
				items.add(new Item<>("byte low " + bits, w -> w.addByteLeastSignificantBits((byte) v, count), r -> r.getByteLeastSignificantBits(count), (byte) low));
				items.add(new Item<>("byte high " + bits, w -> w.addByteMostSignificantBits((byte) v, count), r -> r.getByteMostSignificantBits(count), (byte) high));
			}
			byte[] all = {(byte) 0b10110101, 0, -1};
			byte[] low = new byte[3];
			byte[] high = new byte[3];
			for(int i = 0; i < 3; i++)
			{
				low[i] = (byte) (all[i] & ((1 << Math.min(8, bits)) - 1));
				high[i] = (byte) (all[i] & (0xff << (8 - Math.min(8, bits))));
			}
			items.add(new Item<>("bytes low " + bits, w -> w.addByteArrayLeastSignificantBits(all, count), r -> r.getByteArrayLeastSignificantBits(count), low));
			items.add(new Item<>("bytes high " + bits, w -> w.addByteArrayMostSignificantBits(all, count), r -> r.getByteArrayMostSignificantBits(count), high));
		}
		for(int bits = 1; bits <= 33; bits++)
		{
			int count = bits;
			int clamped = Math.min(32, bits);
			int[] all = {0x9ABCDEF5, 0, -1, 0x12345678};
			int[] low = new int[4];
			int[] high = new int[4];
			for(int i = 0; i < 4; i++)
			{
				low[i] = (int) (all[i] & ((1L << clamped) - 1));
				high[i] = (int) (all[i] & (0xffffffffL << (32 - clamped)));
				int v = all[i];
				items.add(new Item<>("integer low " + bits, w -> w.addIntegerLeastSignificantBits(v, count), r -> r.getIntegerLeastSignificantBits(count), low[i]));
				items.add(new Item<>("integer high " + bits, w -> w.addIntegerMostSignificantBits(v, count), r -> r.getIntegerMostSignificantBits(count), high[i]));
			}
			items.add(new Item<>("integers low " + bits, w -> w.addIntegerArrayLeastSignificantBits(all, count), r -> r.getIntegerArrayLeastSignificantBits(count), low));
			items.add(new Item<>("integers high " + bits, w -> w.addIntegerArrayMostSignificantBits(all, count), r -> r.getIntegerArrayMostSignificantBits(count), high));
		}
		for(int bits : new int[]{0, -5})
		{
			items.add(new Item<>("byte low " + bits, w -> w.addByteLeastSignificantBits((byte) 5, bits), r -> r.getByteLeastSignificantBits(bits), (byte) 0));
			items.add(new Item<>("byte high " + bits, w -> w.addByteMostSignificantBits((byte) 5, bits), r -> r.getByteMostSignificantBits(bits), (byte) 0));
			items.add(new Item<>("integer low " + bits, w -> w.addIntegerLeastSignificantBits(5, bits), r -> r.getIntegerLeastSignificantBits(bits), 0));
			items.add(new Item<>("integer high " + bits, w -> w.addIntegerMostSignificantBits(5, bits), r -> r.getIntegerMostSignificantBits(bits), 0));
		}
		for(int length : new int[]{0, 1, 7, 8, 9, 100, 1000}) items.add(new Item<>("bits " + length, w -> w.addBitArray(booleans(length)), BitDataReader::getBitArray, booleans(length)));
		for(int length : new int[]{0, 1, 7, 8, 9, 100, 1000}) items.add(new Item<>("booleans " + length, w -> w.addBooleanArray(booleans(length)), BitDataReader::getBooleanArray, booleans(length)));
		for(byte v : BYTES) items.add(new Item<>("byte " + v, w -> w.addByte(v), BitDataReader::getByte, v));
		for(int v : INTEGERS) items.add(new Item<>("integer " + v, w -> w.addInteger(v), BitDataReader::getInteger, v));
		for(int v : POSITIVES)
		{
			items.add(new Item<>("positive1 " + v, w -> w.addPositiveInteger1(v), BitDataReader::getPositiveInteger1, v));
			items.add(new Item<>("positive2 " + v, w -> w.addPositiveInteger2(v), BitDataReader::getPositiveInteger2, v));
			items.add(new Item<>("positive3 " + v, w -> w.addPositiveInteger3(v), BitDataReader::getPositiveInteger3, v));
		}
		items.add(new Item<>("positive1 -5", w -> w.addPositiveInteger1(-5), BitDataReader::getPositiveInteger1, 0));
		items.add(new Item<>("positive2 -5", w -> w.addPositiveInteger2(-5), BitDataReader::getPositiveInteger2, 0));
		items.add(new Item<>("positive3 -5", w -> w.addPositiveInteger3(-5), BitDataReader::getPositiveInteger3, 0));
		for(long v : LONGS) items.add(new Item<>("long " + v, w -> w.addLong(v), BitDataReader::getLong, v));
		for(float v : FLOATS) items.add(new Item<>("float " + v, w -> w.addFloat(v), BitDataReader::getFloat, v));
		for(double v : DOUBLES) items.add(new Item<>("double " + v, w -> w.addDouble(v), BitDataReader::getDouble, v));
		for(boolean v : new boolean[]{true, false}) items.add(new Item<>("boolean " + v, w -> w.addBoolean(v), BitDataReader::getBoolean, v));
		for(String v : TEXTS) items.add(new Item<>("text " + v.length(), w -> w.addStringUtf8(v), BitDataReader::getStringUtf8, v));
		for(String v : LATIN1) items.add(new Item<>("latin1 " + v.length(), w -> w.addStringLatin1(v), BitDataReader::getStringLatin1, v));
		for(int length : new int[]{0, 1, 127, 128, 1000}) items.add(new Item<>("bytes " + length, w -> w.addByteArray(BytesTest.noise(length, 1)), BitDataReader::getByteArray, BytesTest.noise(length, 1)));
		items.add(new Item<>("integers", w -> w.addIntegerArray(INTEGERS), BitDataReader::getIntegerArray, INTEGERS));
		items.add(new Item<>("positives1", w -> w.addPositiveInteger1Array(POSITIVES), BitDataReader::getPositiveInteger1Array, POSITIVES));
		items.add(new Item<>("positives2", w -> w.addPositiveInteger2Array(POSITIVES), BitDataReader::getPositiveInteger2Array, POSITIVES));
		items.add(new Item<>("positives3", w -> w.addPositiveInteger3Array(POSITIVES), BitDataReader::getPositiveInteger3Array, POSITIVES));
		items.add(new Item<>("longs", w -> w.addLongArray(LONGS), BitDataReader::getLongArray, LONGS));
		items.add(new Item<>("floats", w -> w.addFloatArray(FLOATS), BitDataReader::getFloatArray, FLOATS));
		items.add(new Item<>("doubles", w -> w.addDoubleArray(DOUBLES), BitDataReader::getDoubleArray, DOUBLES));
		items.add(new Item<>("texts", w -> w.addStringUtf8Array(TEXTS), BitDataReader::getStringUtf8Array, TEXTS));
		items.add(new Item<>("latin1 texts", w -> w.addStringLatin1Array(LATIN1), BitDataReader::getStringLatin1Array, LATIN1));
		items.add(new Item<>("no bits", w -> w.addBitArray((boolean[]) null), BitDataReader::getBitArray, new boolean[0]));
		items.add(new Item<>("no bytes", w -> w.addByteArray((byte[]) null), BitDataReader::getByteArray, new byte[0]));
		items.add(new Item<>("no bytes low", w -> w.addByteArrayLeastSignificantBits((byte[]) null, 3), r -> r.getByteArrayLeastSignificantBits(3), new byte[0]));
		items.add(new Item<>("no bytes high", w -> w.addByteArrayMostSignificantBits((byte[]) null, 3), r -> r.getByteArrayMostSignificantBits(3), new byte[0]));
		items.add(new Item<>("no integers low", w -> w.addIntegerArrayLeastSignificantBits((int[]) null, 3), r -> r.getIntegerArrayLeastSignificantBits(3), new int[0]));
		items.add(new Item<>("no integers high", w -> w.addIntegerArrayMostSignificantBits((int[]) null, 3), r -> r.getIntegerArrayMostSignificantBits(3), new int[0]));
		items.add(new Item<>("no booleans", w -> w.addBooleanArray((boolean[]) null), BitDataReader::getBooleanArray, new boolean[0]));
		items.add(new Item<>("no integers", w -> w.addIntegerArray((int[]) null), BitDataReader::getIntegerArray, new int[0]));
		items.add(new Item<>("no positives1", w -> w.addPositiveInteger1Array((int[]) null), BitDataReader::getPositiveInteger1Array, new int[0]));
		items.add(new Item<>("no positives2", w -> w.addPositiveInteger2Array((int[]) null), BitDataReader::getPositiveInteger2Array, new int[0]));
		items.add(new Item<>("no positives3", w -> w.addPositiveInteger3Array((int[]) null), BitDataReader::getPositiveInteger3Array, new int[0]));
		items.add(new Item<>("no longs", w -> w.addLongArray((long[]) null), BitDataReader::getLongArray, new long[0]));
		items.add(new Item<>("no floats", w -> w.addFloatArray((float[]) null), BitDataReader::getFloatArray, new float[0]));
		items.add(new Item<>("no doubles", w -> w.addDoubleArray((double[]) null), BitDataReader::getDoubleArray, new double[0]));
		items.add(new Item<>("no texts", w -> w.addStringUtf8Array((String[]) null), BitDataReader::getStringUtf8Array, new String[0]));
		items.add(new Item<>("no latin1 texts", w -> w.addStringLatin1Array((String[]) null), BitDataReader::getStringLatin1Array, new String[0]));
		return items;
	}
	
	
	private static ByteBuffer direct(byte[] bytes)
	{
		ByteBuffer buffer = ByteBuffer.allocateDirect(bytes.length);
		buffer.put(bytes);
		buffer.flip();
		return buffer;
	}
	
	private static ByteBuffer at(ByteBuffer buffer, int position)
	{
		buffer.position(position);
		return buffer;
	}
	
	/** The same data from every kind of source, also as a part of something larger */
	private static <R> Map<String,R> sources(byte[] bytes, Function<byte[],R> all, Function<Object[],R> part, Function<ByteBuffer,R> buffer, Function<Object[],R> bufferPart)
	{
		int length = bytes.length;
		byte[] larger = LowEntry.mergeBytes(new byte[]{-1, 77, 88}, bytes, new byte[]{-1, 99, 98, 97, 96, 95, 94, 93, 92});
		ByteBuffer slice = at(ByteBuffer.wrap(larger), 3).slice();
		slice.limit(length);
		ByteBuffer limited = at(ByteBuffer.wrap(larger), 3);
		limited.limit(3 + length);
		Map<String,R> sources = new LinkedHashMap<>();
		sources.put("array", all.apply(bytes));
		sources.put("part of an array", part.apply(new Object[]{larger, 3, length}));
		sources.put("start of an array", part.apply(new Object[]{Arrays.copyOf(bytes, length + 9), 0, length}));
		sources.put("part that starts before the array", part.apply(new Object[]{bytes, -4, length + 100}));
		sources.put("buffer", buffer.apply(ByteBuffer.wrap(bytes)));
		sources.put("read-only buffer", buffer.apply(ByteBuffer.wrap(bytes).asReadOnlyBuffer()));
		sources.put("buffer that isn't at its start", buffer.apply(limited));
		sources.put("slice of a buffer", buffer.apply(slice));
		sources.put("direct buffer", buffer.apply(direct(bytes)));
		sources.put("part of a buffer", bufferPart.apply(new Object[]{ByteBuffer.wrap(larger), 3, length}));
		sources.put("part of a direct buffer", bufferPart.apply(new Object[]{direct(larger), 3, length}));
		sources.put("part of a buffer that isn't at its start", bufferPart.apply(new Object[]{at(ByteBuffer.wrap(larger), 2), 1, length}));
		sources.put("start of a buffer that isn't at its start", bufferPart.apply(new Object[]{at(ByteBuffer.wrap(larger), 3), 0, length}));
		sources.put("part that starts before the buffer", bufferPart.apply(new Object[]{limited, -4, length + 100}));
		return sources;
	}
	
	private static Map<String,ByteDataReader> byteReaders(byte[] bytes, boolean simple)
	{
		if(simple)
		{
			return sources(bytes, LowEntry::readSimpleByteData, p -> LowEntry.readSimpleByteData((byte[]) p[0], (Integer) p[1], (Integer) p[2]), LowEntry::readSimpleByteData, p -> LowEntry.readSimpleByteData((ByteBuffer) p[0], (Integer) p[1], (Integer) p[2]));
		}
		return sources(bytes, LowEntry::readByteData, p -> LowEntry.readByteData((byte[]) p[0], (Integer) p[1], (Integer) p[2]), LowEntry::readByteData, p -> LowEntry.readByteData((ByteBuffer) p[0], (Integer) p[1], (Integer) p[2]));
	}
	
	private static Map<String,BitDataReader> bitReaders(byte[] bytes)
	{
		return sources(bytes, LowEntry::readBitData, p -> LowEntry.readBitData((byte[]) p[0], (Integer) p[1], (Integer) p[2]), LowEntry::readBitData, p -> LowEntry.readBitData((ByteBuffer) p[0], (Integer) p[1], (Integer) p[2]));
	}
	
	
	private static void checkByteData(boolean simple, Supplier<ByteDataWriter> stream, Supplier<ByteDataWriter> buffer)
	{
		List<Item<ByteDataWriter,ByteDataReader>> items = byteItems();
		ByteDataWriter writer = stream.get();
		ByteDataWriter bufferWriter = buffer.get();
		bufferWriter.addInteger(5).reset();
		for(Item<ByteDataWriter,ByteDataReader> item : items)
		{
			// on its own, with a byte after it that shows where it ended
			ByteDataWriter single = stream.get();
			item.write.accept(single);
			single.addByte((byte) 77);
			ByteDataReader singleReader = simple ? LowEntry.readSimpleByteData(single.getBytes()) : LowEntry.readByteData(single.getBytes());
			same(item.expected, item.read.apply(singleReader), item.name);
			assertEquals(77, singleReader.getByte(), "after " + item.name);
			assertEquals(0, singleReader.remaining(), "after " + item.name);
			
			item.write.accept(writer);
			item.write.accept(bufferWriter);
		}
		byte[] bytes = writer.getBytes();
		assertArrayEquals(bytes, bufferWriter.getBytes());
		assertArrayEquals(bytes, LowEntry.getBytesFromByteBuffer(writer.getByteBuffer()));
		assertArrayEquals(bytes, LowEntry.getBytesFromByteBuffer(bufferWriter.getByteBuffer()));
		assertEquals(0, writer.reset().getBytes().length);
		assertEquals(0, bufferWriter.reset().getBytes().length);
		
		byteReaders(bytes, simple).forEach((source, reader) ->
		{
			assertEquals(bytes.length, reader.remaining(), source);
			for(Item<ByteDataWriter,ByteDataReader> item : items)
			{
				int position = reader.position();
				ByteDataReader clone = reader.getClone();
				assertEquals(position, clone.position());
				same(item.expected, item.read.apply(clone), source + ", clone, " + item.name);
				assertEquals(position, reader.position(), "the clone has its own position");
				same(item.expected, item.read.apply(reader), source + ", " + item.name);
				assertEquals(clone.position(), reader.position());
				
				int after = reader.position();
				same(item.expected, item.read.apply(reader.position(position)), source + ", again, " + item.name);
				assertEquals(after, reader.position());
				assertEquals(bytes.length - after, reader.remaining());
			}
			assertEquals(0, reader.remaining(), source);
			nothingLeft(reader, source);
			same(items.get(0).expected, items.get(0).read.apply(reader.reset()), source);
			assertEquals(0, reader.empty().remaining(), source);
			assertEquals(0, reader.position(-5).position(), source);
			reader.position(bytes.length + 100);
			nothingLeft(reader, source + ", past the end");
		});
	}
	
	private static void nothingLeft(ByteDataReader reader, String what)
	{
		assertEquals(0, reader.getByte(), what);
		assertEquals(0, reader.getInteger(), what);
		assertEquals(0, reader.getPositiveInteger1(), what);
		assertEquals(0, reader.getPositiveInteger2(), what);
		assertEquals(0, reader.getPositiveInteger3(), what);
		assertEquals(0, reader.getLong(), what);
		assertEquals(0.0f, reader.getFloat(), what);
		assertEquals(0.0, reader.getDouble(), what);
		assertFalse(reader.getBoolean(), what);
		assertEquals("", reader.getStringUtf8(), what);
		assertEquals("", reader.getStringLatin1(), what);
		assertEquals(0, reader.getByteArray().length, what);
		assertEquals(0, reader.getIntegerArray().length, what);
		assertEquals(0, reader.getPositiveInteger1Array().length, what);
		assertEquals(0, reader.getPositiveInteger2Array().length, what);
		assertEquals(0, reader.getPositiveInteger3Array().length, what);
		assertEquals(0, reader.getLongArray().length, what);
		assertEquals(0, reader.getFloatArray().length, what);
		assertEquals(0, reader.getDoubleArray().length, what);
		assertEquals(0, reader.getBooleanArray().length, what);
		assertEquals(0, reader.getStringUtf8Array().length, what);
		assertEquals(0, reader.getStringLatin1Array().length, what);
	}
	
	@Test
	void byteData()
	{
		checkByteData(false, LowEntry::writeByteData, () -> LowEntry.writeByteData(ByteBuffer.allocate(20000)));
		checkByteData(false, LowEntry::writeByteData, () -> LowEntry.writeByteData(ByteBuffer.allocateDirect(20000)));
	}
	
	@Test
	void simpleByteData()
	{
		checkByteData(true, LowEntry::writeSimpleByteData, () -> LowEntry.writeSimpleByteData(ByteBuffer.allocate(20000)));
	}
	
	@Test
	void bitData()
	{
		List<Item<BitDataWriter,BitDataReader>> items = bitItems();
		for(int offset = 0; offset < 8; offset++)
		{
			BitDataWriter writer = LowEntry.writeBitData();
			BitDataWriter bufferWriter = LowEntry.writeBitData(ByteBuffer.allocate(40000));
			bufferWriter.addBit(true).reset();
			for(int i = 0; i < offset; i++)
			{
				writer.addBit(true);
				bufferWriter.addBit(true);
			}
			for(Item<BitDataWriter,BitDataReader> item : items)
			{
				// on its own, with bits before and after it
				BitDataWriter single = LowEntry.writeBitData().addByteLeastSignificantBits((byte) 0x55, offset);
				item.write.accept(single);
				single.addByteLeastSignificantBits((byte) 5, 3).addByte((byte) 77);
				BitDataReader singleReader = LowEntry.readBitData(single.getBytes());
				assertEquals(0x55 & ((1 << offset) - 1), singleReader.getByteLeastSignificantBits(offset));
				same(item.expected, item.read.apply(singleReader), item.name + ", offset " + offset);
				assertEquals(5, singleReader.getByteLeastSignificantBits(3), "after " + item.name + ", offset " + offset);
				assertEquals(77, singleReader.getByte(), "after " + item.name + ", offset " + offset);
				
				item.write.accept(writer);
				item.write.accept(bufferWriter);
			}
			byte[] bytes = writer.getBytes();
			assertArrayEquals(bytes, bufferWriter.getBytes());
			assertArrayEquals(bytes, LowEntry.getBytesFromByteBuffer(writer.getByteBuffer()));
			assertArrayEquals(bytes, LowEntry.getBytesFromByteBuffer(bufferWriter.getByteBuffer()));
			assertArrayEquals(bytes, writer.getBytes(), "asking for the bytes doesn't change them");
			assertEquals(0, writer.reset().getBytes().length);
			assertEquals(0, bufferWriter.reset().getBytes().length);
			
			int skip = offset;
			bitReaders(bytes).forEach((source, reader) ->
			{
				assertEquals(bytes.length, reader.remaining(), source);
				for(int i = 0; i < skip; i++)
				{
					assertTrue(reader.getBit());
				}
				for(Item<BitDataWriter,BitDataReader> item : items)
				{
					int position = reader.position();
					BitDataReader clone = reader.getClone();
					same(item.expected, item.read.apply(clone), source + ", clone, " + item.name);
					assertEquals(position, reader.position(), "the clone has its own position");
					same(item.expected, item.read.apply(reader), source + ", " + item.name);
					assertEquals(clone.position(), reader.position());
					
					int after = reader.position();
					same(item.expected, item.read.apply(reader.position(position)), source + ", again, " + item.name);
					assertEquals(after, reader.position());
				}
				assertTrue(reader.remaining() <= 1, source);
				reader.empty();
				assertEquals(0, reader.remaining(), source);
				nothingLeft(reader, source);
				reader.reset();
				assertEquals(0, reader.position());
				assertEquals(bytes.length, reader.remaining(), source);
				assertEquals(0, reader.position(-5).position(), source);
				reader.position((bytes.length * 8) + 100);
				nothingLeft(reader, source + ", past the end");
			});
		}
	}
	
	private static void nothingLeft(BitDataReader reader, String what)
	{
		assertFalse(reader.getBit(), what);
		assertEquals(0, reader.getByteLeastSignificantBits(5), what);
		assertEquals(0, reader.getByteMostSignificantBits(5), what);
		assertEquals(0, reader.getIntegerLeastSignificantBits(30), what);
		assertEquals(0, reader.getIntegerMostSignificantBits(30), what);
		assertEquals(0, reader.getByte(), what);
		assertEquals(0, reader.getInteger(), what);
		assertEquals(0, reader.getPositiveInteger1(), what);
		assertEquals(0, reader.getPositiveInteger2(), what);
		assertEquals(0, reader.getPositiveInteger3(), what);
		assertEquals(0, reader.getLong(), what);
		assertEquals(0.0f, reader.getFloat(), what);
		assertEquals(0.0, reader.getDouble(), what);
		assertFalse(reader.getBoolean(), what);
		assertEquals("", reader.getStringUtf8(), what);
		assertEquals("", reader.getStringLatin1(), what);
		assertEquals(0, reader.getBitArray().length, what);
		assertEquals(0, reader.getByteArray().length, what);
		assertEquals(0, reader.getByteArrayLeastSignificantBits(3).length, what);
		assertEquals(0, reader.getByteArrayMostSignificantBits(3).length, what);
		assertEquals(0, reader.getIntegerArrayLeastSignificantBits(3).length, what);
		assertEquals(0, reader.getIntegerArrayMostSignificantBits(3).length, what);
		assertEquals(0, reader.getIntegerArray().length, what);
		assertEquals(0, reader.getPositiveInteger1Array().length, what);
		assertEquals(0, reader.getPositiveInteger2Array().length, what);
		assertEquals(0, reader.getPositiveInteger3Array().length, what);
		assertEquals(0, reader.getLongArray().length, what);
		assertEquals(0, reader.getFloatArray().length, what);
		assertEquals(0, reader.getDoubleArray().length, what);
		assertEquals(0, reader.getBooleanArray().length, what);
		assertEquals(0, reader.getStringUtf8Array().length, what);
		assertEquals(0, reader.getStringLatin1Array().length, what);
	}
	
	/** Any amount of bits after each other, also when they end exactly at the end of a byte */
	@Test
	void bitsOfEveryLength()
	{
		Random random = new Random(1);
		for(int test = 0; test < 5000; test++)
		{
			BitDataWriter writer = LowEntry.writeBitData();
			int amount = 1 + random.nextInt(8);
			int[] kinds = new int[amount];
			int[] counts = new int[amount];
			int[] values = new int[amount];
			StringBuilder what = new StringBuilder();
			for(int i = 0; i < amount; i++)
			{
				kinds[i] = random.nextInt(4);
				counts[i] = 1 + random.nextInt((kinds[i] < 2) ? 8 : 32);
				values[i] = random.nextInt();
				what.append(kinds[i]).append('/').append(counts[i]).append(' ');
				if(kinds[i] == 0) writer.addByteLeastSignificantBits((byte) values[i], counts[i]);
				if(kinds[i] == 1) writer.addByteMostSignificantBits((byte) values[i], counts[i]);
				if(kinds[i] == 2) writer.addIntegerLeastSignificantBits(values[i], counts[i]);
				if(kinds[i] == 3) writer.addIntegerMostSignificantBits(values[i], counts[i]);
			}
			BitDataReader reader = LowEntry.readBitData(writer.getBytes());
			for(int i = 0; i < amount; i++)
			{
				if(kinds[i] == 0) assertEquals((byte) (values[i] & ((1 << counts[i]) - 1)), reader.getByteLeastSignificantBits(counts[i]), what.toString());
				if(kinds[i] == 1) assertEquals((byte) (values[i] & (0xff << (8 - counts[i]))), reader.getByteMostSignificantBits(counts[i]), what.toString());
				if(kinds[i] == 2) assertEquals((int) (values[i] & ((1L << counts[i]) - 1)), reader.getIntegerLeastSignificantBits(counts[i]), what.toString());
				if(kinds[i] == 3) assertEquals((int) (values[i] & (0xffffffffL << (32 - counts[i]))), reader.getIntegerMostSignificantBits(counts[i]), what.toString());
			}
		}
	}
	
	
	private static byte[] pattern(int length)
	{
		byte[] bytes = new byte[length];
		for(int i = 0; i < length; i++)
		{
			bytes[i] = (byte) (i * 7);
		}
		return bytes;
	}
	
	/** ReaderWriterTests.cpp of the plugins writes the same values, the results have to be the same bytes */
	@Test
	void sameBytesAsThePlugins()
	{
		ByteDataWriter w = LowEntry.writeByteData();
		for(byte v : BYTES) w.addByte(v);
		for(int v : INTEGERS) w.addInteger(v);
		for(int v : POSITIVES) w.addPositiveInteger1(v).addPositiveInteger2(v).addPositiveInteger3(v);
		w.addPositiveInteger1(-5).addPositiveInteger2(-5).addPositiveInteger3(-5);
		for(long v : LONGS) w.addLong(v);
		for(float v : FLOATS) w.addFloat(v);
		for(double v : DOUBLES) w.addDouble(v);
		w.addBoolean(true).addBoolean(false);
		for(String v : TEXTS) w.addStringUtf8(v);
		for(int length : new int[]{0, 1, 127, 128, 1000}) w.addByteArray(pattern(length));
		for(int length : new int[]{0, 1, 7, 8, 9, 100, 1000}) w.addBooleanArray(booleans(length));
		w.addIntegerArray(INTEGERS).addPositiveInteger1Array(POSITIVES).addPositiveInteger2Array(POSITIVES).addPositiveInteger3Array(POSITIVES).addLongArray(LONGS).addFloatArray(FLOATS).addDoubleArray(DOUBLES).addStringUtf8Array(TEXTS);
		assertEquals("4594 3fc508b97255f3534243e5f03b5a2bb1", w.getBytes().length + " " + LowEntry.bytesToHex(LowEntry.md5(w.getBytes())).toLowerCase());
		
		BitDataWriter b = LowEntry.writeBitData().addBit(true).addBit(false).addBit(true);
		for(int bits = 0; bits <= 9; bits++)
		{
			for(int v : new int[]{0, 0b10110101, 0xff}) b.addByteLeastSignificantBits((byte) v, bits).addByteMostSignificantBits((byte) v, bits);
			b.addByteArrayLeastSignificantBits(pattern(20), Math.max(1, bits)).addByteArrayMostSignificantBits(pattern(20), Math.max(1, bits));
		}
		for(int bits = 0; bits <= 33; bits++)
		{
			for(int v : INTEGERS) b.addIntegerLeastSignificantBits(v, bits).addIntegerMostSignificantBits(v, bits);
			b.addIntegerArrayLeastSignificantBits(INTEGERS, Math.max(1, bits)).addIntegerArrayMostSignificantBits(INTEGERS, Math.max(1, bits));
		}
		for(int length : new int[]{0, 1, 7, 8, 9, 100, 1000}) b.addBitArray(booleans(length)).addBooleanArray(booleans(length));
		for(byte v : BYTES) b.addByte(v);
		for(int v : INTEGERS) b.addInteger(v);
		for(int v : POSITIVES) b.addPositiveInteger1(v).addPositiveInteger2(v).addPositiveInteger3(v);
		b.addPositiveInteger1(-5).addPositiveInteger2(-5).addPositiveInteger3(-5);
		for(long v : LONGS) b.addLong(v);
		for(float v : FLOATS) b.addFloat(v);
		for(double v : DOUBLES) b.addDouble(v);
		b.addBoolean(true).addBoolean(false);
		for(String v : TEXTS) b.addStringUtf8(v);
		for(int length : new int[]{0, 1, 127, 128, 1000}) b.addByteArray(pattern(length));
		b.addIntegerArray(INTEGERS).addPositiveInteger1Array(POSITIVES).addPositiveInteger2Array(POSITIVES).addPositiveInteger3Array(POSITIVES).addLongArray(LONGS).addFloatArray(FLOATS).addDoubleArray(DOUBLES).addStringUtf8Array(TEXTS);
		assertEquals("9571 b44966d76eed2264a182e57d7341c1aa", b.getBytes().length + " " + LowEntry.bytesToHex(LowEntry.md5(b.getBytes())).toLowerCase());
	}
	
	
	/** Missing bytes at the end: what is there counts as the lowest bytes */
	@Test
	void dataThatIsCutOff()
	{
		byte[] all = {1, 2, 3, 4, 5, 6, 7, 8};
		for(int size = 0; size <= 8; size++)
		{
			byte[] bytes = Arrays.copyOf(all, size);
			long expected = 0;
			for(byte b : bytes)
			{
				expected = (expected << 8) | b;
			}
			assertEquals(expected, LowEntry.readByteData(bytes).getLong());
			assertEquals(expected, LowEntry.bytesToLong(bytes));
			assertEquals(expected, LowEntry.readBitData(bytes).getLong());
			
			// the same when the data doesn't start at a whole byte, the last part of a byte counts as a byte
			BitDataWriter shifted = LowEntry.writeBitData().addBit(true);
			for(byte b : bytes)
			{
				shifted.addByte(b);
			}
			BitDataReader shiftedReader = LowEntry.readBitData(shifted.getBytes());
			assertTrue(shiftedReader.getBit());
			assertEquals((size == 8) ? expected : (expected << 8), shiftedReader.getLong(), "size " + size);
			if(size <= 4)
			{
				assertEquals((int) expected, LowEntry.readByteData(bytes).getInteger());
				assertEquals((int) expected, LowEntry.readSimpleByteData(bytes).getInteger());
				assertEquals((int) expected, LowEntry.bytesToInteger(bytes));
				assertEquals((int) expected, LowEntry.readBitData(bytes).getInteger());
				
				// the simple format writes sizes as an integer
				byte[] all0 = {0, 0, 0, 5, 1, 2, 3, 4, 5};
				assertEquals((size == 4) ? 5 : 0, LowEntry.readSimpleByteData(Arrays.copyOf(all0, size + ((size == 4) ? 5 : 0))).getByteArray().length);
			}
		}
		
		// the variable lengths are 0 when a part is missing, or when a small number is written as a large one
		String[] invalid1 = {"", "80", "8000", "800000", "8000007f"};
		String[] invalid2 = {"", "00", "8000", "800000", "80007fff"};
		String[] invalid3 = {"", "00", "0000", "800000", "807fffff"};
		for(int i = 0; i < invalid1.length; i++)
		{
			assertEquals(0, LowEntry.readByteData(BytesTest.hex(invalid1[i])).getPositiveInteger1());
			assertEquals(0, LowEntry.readBitData(BytesTest.hex(invalid1[i])).getPositiveInteger1());
			assertEquals(0, LowEntry.readByteData(BytesTest.hex(invalid2[i])).getPositiveInteger2());
			assertEquals(0, LowEntry.readBitData(BytesTest.hex(invalid2[i])).getPositiveInteger2());
			assertEquals(0, LowEntry.readByteData(BytesTest.hex(invalid3[i])).getPositiveInteger3());
			assertEquals(0, LowEntry.readBitData(BytesTest.hex(invalid3[i])).getPositiveInteger3());
		}
		
		// a text or an array that says it's longer than it is
		assertEquals("ab", LowEntry.readByteData(BytesTest.hex("056162")).getStringUtf8());
		assertEquals("ab", LowEntry.readByteData(BytesTest.hex("056162")).getStringLatin1());
		assertEquals("ab", LowEntry.readBitData(BytesTest.hex("056162")).getStringUtf8());
		assertArrayEquals(new byte[]{1, 2}, LowEntry.readByteData(BytesTest.hex("050102")).getByteArray());
		assertArrayEquals(new byte[]{1, 2}, LowEntry.readBitData(BytesTest.hex("050102")).getByteArray());
	}
	
	/** The size in the simple format, when a part of it is missing or when it's negative */
	@Test
	void simpleSizes()
	{
		byte[] bytes = new byte[100000];
		System.arraycopy(LowEntry.integerToBytes(0x00010203), 0, bytes, 0, 4);
		assertEquals(0x00010203, LowEntry.readSimpleByteData(bytes).getByteArray().length);
		System.arraycopy(LowEntry.integerToBytes(-5), 0, bytes, 0, 4);
		assertEquals(0, LowEntry.readSimpleByteData(bytes).getByteArray().length);
		assertArrayEquals(BytesTest.hex("000000020102"), LowEntry.writeSimpleByteData().addByteArray(new byte[]{1, 2}).getBytes());
		assertArrayEquals(BytesTest.hex("00000003010001"), LowEntry.writeSimpleByteData().addBooleanArray(new boolean[]{true, false, true}).getBytes());
	}
	
	/** So that calls can be written after each other */
	@Test
	void everythingThatAddsReturnsTheWriter() throws Exception
	{
		for(Supplier<Object> create : List.<Supplier<Object>>of(LowEntry::writeByteData, LowEntry::writeSimpleByteData, LowEntry::writeBitData, () -> LowEntry.writeByteData(ByteBuffer.allocate(1000)), () -> LowEntry.writeBitData(ByteBuffer.allocate(1000))))
		{
			int checked = 0;
			for(Method method : create.get().getClass().getMethods())
			{
				if(!method.getName().startsWith("add") && !method.getName().equals("reset"))
				{
					continue;
				}
				method.setAccessible(true);
				Class<?>[] types = method.getParameterTypes();
				for(boolean empty : new boolean[]{true, false})
				{
					Object[] arguments = new Object[types.length];
					for(int i = 0; i < types.length; i++)
					{
						arguments[i] = argument(types[i], empty);
					}
					Object writer = create.get();
					assertSame(writer, method.invoke(writer, arguments), method.toString());
					checked++;
				}
			}
			assertTrue(checked > 100, "" + checked);
		}
	}
	
	private static Object argument(Class<?> type, boolean empty)
	{
		if(type == byte.class) return (byte) 1;
		if(type == int.class) return 1;
		if(type == long.class) return 1L;
		if(type == float.class) return 1f;
		if(type == double.class) return 1.0;
		if(type == boolean.class) return true;
		if(empty) return null;
		if(type.isArray()) return Array.newInstance(type.getComponentType(), 1);
		if(type == Collection.class) return new ArrayList<>();
		if(type == Byte.class) return (byte) 1;
		if(type == Integer.class) return 1;
		if(type == Long.class) return 1L;
		if(type == Float.class) return 1f;
		if(type == Double.class) return 1.0;
		if(type == Boolean.class) return true;
		return "a";
	}
	
	/** Never throws, and never makes huge arrays because the data says so */
	@Test
	void damagedData()
	{
		for(int seed = 0; seed < 3000; seed++)
		{
			byte[] bytes = BytesTest.noise(seed % 60, seed);
			if((bytes.length >= 4) && (seed % 2 == 0))
			{
				bytes[0] = (byte) 0xff;
			}
			int most = (bytes.length * 8) + 8;
			ByteDataReader[] readers = {LowEntry.readByteData(bytes), LowEntry.readSimpleByteData(bytes)};
			for(ByteDataReader r : readers)
			{
				for(int length : new int[]{r.reset().getByteArray().length, r.reset().getIntegerArray().length, r.reset().getPositiveInteger1Array().length, r.reset().getPositiveInteger2Array().length, r.reset().getPositiveInteger3Array().length, r.reset().getLongArray().length, r.reset().getFloatArray().length, r.reset().getDoubleArray().length, r.reset().getBooleanArray().length, r.reset().getStringUtf8Array().length, r.reset().getStringLatin1Array().length})
				{
					assertTrue(length <= most, "length " + length + " from " + bytes.length + " bytes");
				}
			}
			BitDataReader r = LowEntry.readBitData(bytes);
			for(int length : new int[]{r.reset().getByteArray().length, r.reset().getIntegerArray().length, r.reset().getPositiveInteger1Array().length, r.reset().getPositiveInteger2Array().length, r.reset().getPositiveInteger3Array().length, r.reset().getLongArray().length, r.reset().getFloatArray().length, r.reset().getDoubleArray().length, r.reset().getBooleanArray().length, r.reset().getBitArray().length, r.reset().getStringUtf8Array().length, r.reset().getStringLatin1Array().length, r.reset().getByteArrayLeastSignificantBits(3).length, r.reset().getByteArrayMostSignificantBits(1).length, r.reset().getIntegerArrayLeastSignificantBits(30).length, r.reset().getIntegerArrayMostSignificantBits(1).length})
			{
				assertTrue(length <= most, "length " + length + " from " + bytes.length + " bytes");
			}
		}
	}
	
	@Test
	void missingSources()
	{
		nothingLeft(LowEntry.readByteData((byte[]) null), "array");
		nothingLeft(LowEntry.readByteData((byte[]) null, 1, 5), "part of an array");
		nothingLeft(LowEntry.readByteData((ByteBuffer) null), "buffer");
		nothingLeft(LowEntry.readByteData((ByteBuffer) null, 1, 5), "part of a buffer");
		nothingLeft(LowEntry.readSimpleByteData((byte[]) null), "array");
		nothingLeft(LowEntry.readSimpleByteData((byte[]) null, 1, 5), "part of an array");
		nothingLeft(LowEntry.readSimpleByteData((ByteBuffer) null), "buffer");
		nothingLeft(LowEntry.readSimpleByteData((ByteBuffer) null, 1, 5), "part of a buffer");
		nothingLeft(LowEntry.readBitData((byte[]) null), "array");
		nothingLeft(LowEntry.readBitData((byte[]) null, 1, 5), "part of an array");
		nothingLeft(LowEntry.readBitData((ByteBuffer) null), "buffer");
		nothingLeft(LowEntry.readBitData((ByteBuffer) null, 1, 5), "part of a buffer");
		byte[] bytes = BytesTest.noise(10, 1);
		for(int[] part : new int[][]{{20, 5}, {3, 0}, {3, -5}, {-10, 5}})
		{
			nothingLeft(LowEntry.readByteData(bytes, part[0], part[1]), "part " + part[0]);
			nothingLeft(LowEntry.readByteData(ByteBuffer.wrap(bytes), part[0], part[1]), "part " + part[0]);
			nothingLeft(LowEntry.readSimpleByteData(bytes, part[0], part[1]), "part " + part[0]);
			nothingLeft(LowEntry.readSimpleByteData(ByteBuffer.wrap(bytes), part[0], part[1]), "part " + part[0]);
			nothingLeft(LowEntry.readBitData(bytes, part[0], part[1]), "part " + part[0]);
			nothingLeft(LowEntry.readBitData(ByteBuffer.wrap(bytes), part[0], part[1]), "part " + part[0]);
		}
	}
	
	
	private static <W> void sameBytes(String what, Supplier<W> create, Function<W,byte[]> bytes, Consumer<W> expected, List<Consumer<W>> others)
	{
		W first = create.get();
		expected.accept(first);
		int index = 0;
		for(Consumer<W> other : others)
		{
			W second = create.get();
			other.accept(second);
			assertEquals(LowEntry.bytesToHex(bytes.apply(first)), LowEntry.bytesToHex(bytes.apply(second)), what + ", way " + index++);
		}
	}
	
	/** Objects, arrays of objects, collections and the functions without a type in their name write the same as the ordinary ones */
	@Test
	void everyWayToWriteByteDataIsTheSame()
	{
		Byte[] bytes = {1, null, -1};
		byte[] rawBytes = {1, 0, -1};
		Integer[] integers = {1, null, -1, 40000, 9000000};
		int[] rawIntegers = {1, 0, -1, 40000, 9000000};
		Long[] longs = {1L, null, -1L};
		long[] rawLongs = {1, 0, -1};
		Float[] floats = {1f, null, -1.5f};
		float[] rawFloats = {1, 0, -1.5f};
		Double[] doubles = {1.0, null, -1.5};
		double[] rawDoubles = {1, 0, -1.5};
		Boolean[] booleans = {true, null, false, true, true, false, true, true, true};
		boolean[] rawBooleans = {true, false, false, true, true, false, true, true, true};
		String[] texts = {"a", null, "h\u00e9"};
		String[] rawTexts = {"a", "", "h\u00e9"};
		for(Supplier<ByteDataWriter> create : List.<Supplier<ByteDataWriter>>of(LowEntry::writeByteData, LowEntry::writeSimpleByteData))
		{
			Function<ByteDataWriter,byte[]> get = ByteDataWriter::getBytes;
			sameBytes("byte", create, get, w -> w.addByte((byte) 5), List.of(w -> w.addByte(Byte.valueOf((byte) 5)), w -> w.add((byte) 5), w -> w.add(Byte.valueOf((byte) 5))));
			sameBytes("integer", create, get, w -> w.addInteger(500), List.of(w -> w.addInteger(Integer.valueOf(500)), w -> w.add(500), w -> w.add(Integer.valueOf(500))));
			sameBytes("positive1", create, get, w -> w.addPositiveInteger1(500), List.of(w -> w.addPositiveInteger1(Integer.valueOf(500))));
			sameBytes("positive2", create, get, w -> w.addPositiveInteger2(500), List.of(w -> w.addPositiveInteger2(Integer.valueOf(500))));
			sameBytes("positive3", create, get, w -> w.addPositiveInteger3(500), List.of(w -> w.addPositiveInteger3(Integer.valueOf(500))));
			sameBytes("long", create, get, w -> w.addLong(500), List.of(w -> w.addLong(Long.valueOf(500)), w -> w.add(500L), w -> w.add(Long.valueOf(500))));
			sameBytes("float", create, get, w -> w.addFloat(5.5f), List.of(w -> w.addFloat(Float.valueOf(5.5f)), w -> w.add(5.5f), w -> w.add(Float.valueOf(5.5f))));
			sameBytes("double", create, get, w -> w.addDouble(5.5), List.of(w -> w.addDouble(Double.valueOf(5.5)), w -> w.add(5.5), w -> w.add(Double.valueOf(5.5))));
			sameBytes("boolean", create, get, w -> w.addBoolean(true), List.of(w -> w.addBoolean(Boolean.TRUE), w -> w.add(true), w -> w.add(Boolean.TRUE)));
			sameBytes("text", create, get, w -> w.addStringUtf8("h\u00e9"), List.of(w -> w.add("h\u00e9")));
			sameBytes("nothing", create, get, w -> w.addByte((byte) 0).addInteger(0).addPositiveInteger1(0).addPositiveInteger2(0).addPositiveInteger3(0).addLong(0).addFloat(0).addDouble(0).addBoolean(false), List.of(w -> w.addByte((Byte) null).addInteger((Integer) null).addPositiveInteger1((Integer) null).addPositiveInteger2((Integer) null).addPositiveInteger3((Integer) null).addLong((Long) null).addFloat((Float) null).addDouble((Double) null).addBoolean((Boolean) null)));
			sameBytes("bytes", create, get, w -> w.addByteArray(rawBytes), List.of(w -> w.addByteArray(bytes), w -> w.addByteArray(Arrays.asList(bytes)), w -> w.add(rawBytes), w -> w.add(bytes), w -> w.add(Arrays.asList(bytes))));
			sameBytes("integers", create, get, w -> w.addIntegerArray(rawIntegers), List.of(w -> w.addIntegerArray(integers), w -> w.addIntegerArray(Arrays.asList(integers)), w -> w.add(rawIntegers), w -> w.add(integers), w -> w.add(Arrays.asList(integers))));
			sameBytes("positives1", create, get, w -> w.addPositiveInteger1Array(rawIntegers), List.of(w -> w.addPositiveInteger1Array(integers), w -> w.addPositiveInteger1Array(Arrays.asList(integers))));
			sameBytes("positives2", create, get, w -> w.addPositiveInteger2Array(rawIntegers), List.of(w -> w.addPositiveInteger2Array(integers), w -> w.addPositiveInteger2Array(Arrays.asList(integers))));
			sameBytes("positives3", create, get, w -> w.addPositiveInteger3Array(rawIntegers), List.of(w -> w.addPositiveInteger3Array(integers), w -> w.addPositiveInteger3Array(Arrays.asList(integers))));
			sameBytes("longs", create, get, w -> w.addLongArray(rawLongs), List.of(w -> w.addLongArray(longs), w -> w.addLongArray(Arrays.asList(longs)), w -> w.add(rawLongs), w -> w.add(longs), w -> w.add(Arrays.asList(longs))));
			sameBytes("floats", create, get, w -> w.addFloatArray(rawFloats), List.of(w -> w.addFloatArray(floats), w -> w.addFloatArray(Arrays.asList(floats)), w -> w.add(rawFloats), w -> w.add(floats), w -> w.add(Arrays.asList(floats))));
			sameBytes("doubles", create, get, w -> w.addDoubleArray(rawDoubles), List.of(w -> w.addDoubleArray(doubles), w -> w.addDoubleArray(Arrays.asList(doubles)), w -> w.add(rawDoubles), w -> w.add(doubles), w -> w.add(Arrays.asList(doubles))));
			sameBytes("booleans", create, get, w -> w.addBooleanArray(rawBooleans), List.of(w -> w.addBooleanArray(booleans), w -> w.addBooleanArray(Arrays.asList(booleans)), w -> w.add(rawBooleans), w -> w.add(booleans), w -> w.add(Arrays.asList(booleans))));
			sameBytes("texts", create, get, w -> w.addStringUtf8Array(rawTexts), List.of(w -> w.addStringUtf8Array(texts), w -> w.addStringUtf8Array(Arrays.asList(texts)), w -> w.add(texts), w -> w.add(Arrays.asList(texts))));
			sameBytes("latin1 texts", create, get, w -> w.addStringLatin1Array(rawTexts), List.of(w -> w.addStringLatin1Array(texts), w -> w.addStringLatin1Array(Arrays.asList(texts))));
			sameBytes("no array", create, get, w -> w.addByteArray(new byte[0]), List.of(w -> w.addByteArray((Byte[]) null), w -> w.addByteArray((List<Byte>) null), w -> w.addIntegerArray((Integer[]) null), w -> w.addIntegerArray((List<Integer>) null), w -> w.addPositiveInteger1Array((Integer[]) null), w -> w.addPositiveInteger1Array((List<Integer>) null), w -> w.addPositiveInteger2Array((Integer[]) null), w -> w.addPositiveInteger2Array((List<Integer>) null), w -> w.addPositiveInteger3Array((Integer[]) null), w -> w.addPositiveInteger3Array((List<Integer>) null), w -> w.addLongArray((Long[]) null), w -> w.addLongArray((List<Long>) null), w -> w.addFloatArray((Float[]) null), w -> w.addFloatArray((List<Float>) null), w -> w.addDoubleArray((Double[]) null), w -> w.addDoubleArray((List<Double>) null), w -> w.addBooleanArray((Boolean[]) null), w -> w.addBooleanArray((List<Boolean>) null), w -> w.addStringUtf8Array((List<String>) null), w -> w.addStringLatin1Array((List<String>) null), w -> w.add((List<?>) null), w -> w.add(new ArrayList<>()), w -> w.add(Arrays.asList(null, null).subList(0, 0))));
		}
	}
	
	@Test
	void everyWayToWriteBitDataIsTheSame()
	{
		Byte[] bytes = {1, null, -1};
		byte[] rawBytes = {1, 0, -1};
		Integer[] integers = {1, null, -1, 40000, 9000000};
		int[] rawIntegers = {1, 0, -1, 40000, 9000000};
		Long[] longs = {1L, null, -1L};
		long[] rawLongs = {1, 0, -1};
		Float[] floats = {1f, null, -1.5f};
		float[] rawFloats = {1, 0, -1.5f};
		Double[] doubles = {1.0, null, -1.5};
		double[] rawDoubles = {1, 0, -1.5};
		Boolean[] booleans = {true, null, false, true, true, false, true, true, true};
		boolean[] rawBooleans = {true, false, false, true, true, false, true, true, true};
		String[] texts = {"a", null, "h\u00e9"};
		String[] rawTexts = {"a", "", "h\u00e9"};
		for(Supplier<BitDataWriter> create : List.<Supplier<BitDataWriter>>of(LowEntry::writeBitData, () -> LowEntry.writeBitData().addBit(true)))
		{
			Function<BitDataWriter,byte[]> get = BitDataWriter::getBytes;
			sameBytes("bit", create, get, w -> w.addBit(true), List.of(w -> w.addBit(Boolean.TRUE)));
			sameBytes("byte", create, get, w -> w.addByte((byte) 5), List.of(w -> w.addByte(Byte.valueOf((byte) 5)), w -> w.add((byte) 5), w -> w.add(Byte.valueOf((byte) 5))));
			sameBytes("byte low", create, get, w -> w.addByteLeastSignificantBits((byte) 0xb5, 5), List.of(w -> w.addByteLeastSignificantBits(Byte.valueOf((byte) 0xb5), 5)));
			sameBytes("byte high", create, get, w -> w.addByteMostSignificantBits((byte) 0xb5, 5), List.of(w -> w.addByteMostSignificantBits(Byte.valueOf((byte) 0xb5), 5)));
			sameBytes("integer low", create, get, w -> w.addIntegerLeastSignificantBits(0x9abcdef5, 21), List.of(w -> w.addIntegerLeastSignificantBits(Integer.valueOf(0x9abcdef5), 21)));
			sameBytes("integer high", create, get, w -> w.addIntegerMostSignificantBits(0x9abcdef5, 21), List.of(w -> w.addIntegerMostSignificantBits(Integer.valueOf(0x9abcdef5), 21)));
			sameBytes("integer", create, get, w -> w.addInteger(500), List.of(w -> w.addInteger(Integer.valueOf(500)), w -> w.add(500), w -> w.add(Integer.valueOf(500))));
			sameBytes("positive1", create, get, w -> w.addPositiveInteger1(500), List.of(w -> w.addPositiveInteger1(Integer.valueOf(500))));
			sameBytes("positive2", create, get, w -> w.addPositiveInteger2(500), List.of(w -> w.addPositiveInteger2(Integer.valueOf(500))));
			sameBytes("positive3", create, get, w -> w.addPositiveInteger3(500), List.of(w -> w.addPositiveInteger3(Integer.valueOf(500))));
			sameBytes("long", create, get, w -> w.addLong(500), List.of(w -> w.addLong(Long.valueOf(500)), w -> w.add(500L), w -> w.add(Long.valueOf(500))));
			sameBytes("float", create, get, w -> w.addFloat(5.5f), List.of(w -> w.addFloat(Float.valueOf(5.5f)), w -> w.add(5.5f), w -> w.add(Float.valueOf(5.5f))));
			sameBytes("double", create, get, w -> w.addDouble(5.5), List.of(w -> w.addDouble(Double.valueOf(5.5)), w -> w.add(5.5), w -> w.add(Double.valueOf(5.5))));
			sameBytes("boolean", create, get, w -> w.addBoolean(true), List.of(w -> w.addBoolean(Boolean.TRUE), w -> w.add(true), w -> w.add(Boolean.TRUE)));
			sameBytes("text", create, get, w -> w.addStringUtf8("h\u00e9"), List.of(w -> w.add("h\u00e9")));
			sameBytes("nothing", create, get, w -> w.addBit(false).addByte((byte) 0).addByteLeastSignificantBits((byte) 0, 3).addByteMostSignificantBits((byte) 0, 3).addIntegerLeastSignificantBits(0, 13).addIntegerMostSignificantBits(0, 13).addInteger(0).addPositiveInteger1(0).addPositiveInteger2(0).addPositiveInteger3(0).addLong(0).addFloat(0).addDouble(0).addBoolean(false).addBit(true), List.of(w -> w.addBit((Boolean) null).addByte((Byte) null).addByteLeastSignificantBits((Byte) null, 3).addByteMostSignificantBits((Byte) null, 3).addIntegerLeastSignificantBits((Integer) null, 13).addIntegerMostSignificantBits((Integer) null, 13).addInteger((Integer) null).addPositiveInteger1((Integer) null).addPositiveInteger2((Integer) null).addPositiveInteger3((Integer) null).addLong((Long) null).addFloat((Float) null).addDouble((Double) null).addBoolean((Boolean) null).addBit(true)));
			sameBytes("bits", create, get, w -> w.addBitArray(rawBooleans), List.of(w -> w.addBitArray(booleans), w -> w.addBitArray(Arrays.asList(booleans))));
			sameBytes("bytes", create, get, w -> w.addByteArray(rawBytes), List.of(w -> w.addByteArray(bytes), w -> w.addByteArray(Arrays.asList(bytes)), w -> w.add(rawBytes), w -> w.add(bytes), w -> w.add(Arrays.asList(bytes))));
			sameBytes("bytes low", create, get, w -> w.addByteArrayLeastSignificantBits(rawBytes, 5), List.of(w -> w.addByteArrayLeastSignificantBits(bytes, 5), w -> w.addByteArrayLeastSignificantBits(Arrays.asList(bytes), 5)));
			sameBytes("bytes high", create, get, w -> w.addByteArrayMostSignificantBits(rawBytes, 5), List.of(w -> w.addByteArrayMostSignificantBits(bytes, 5), w -> w.addByteArrayMostSignificantBits(Arrays.asList(bytes), 5)));
			sameBytes("integers low", create, get, w -> w.addIntegerArrayLeastSignificantBits(rawIntegers, 21), List.of(w -> w.addIntegerArrayLeastSignificantBits(integers, 21), w -> w.addIntegerArrayLeastSignificantBits(Arrays.asList(integers), 21)));
			sameBytes("integers high", create, get, w -> w.addIntegerArrayMostSignificantBits(rawIntegers, 21), List.of(w -> w.addIntegerArrayMostSignificantBits(integers, 21), w -> w.addIntegerArrayMostSignificantBits(Arrays.asList(integers), 21)));
			sameBytes("integers", create, get, w -> w.addIntegerArray(rawIntegers), List.of(w -> w.addIntegerArray(integers), w -> w.addIntegerArray(Arrays.asList(integers)), w -> w.add(rawIntegers), w -> w.add(integers), w -> w.add(Arrays.asList(integers))));
			sameBytes("positives1", create, get, w -> w.addPositiveInteger1Array(rawIntegers), List.of(w -> w.addPositiveInteger1Array(integers), w -> w.addPositiveInteger1Array(Arrays.asList(integers))));
			sameBytes("positives2", create, get, w -> w.addPositiveInteger2Array(rawIntegers), List.of(w -> w.addPositiveInteger2Array(integers), w -> w.addPositiveInteger2Array(Arrays.asList(integers))));
			sameBytes("positives3", create, get, w -> w.addPositiveInteger3Array(rawIntegers), List.of(w -> w.addPositiveInteger3Array(integers), w -> w.addPositiveInteger3Array(Arrays.asList(integers))));
			sameBytes("longs", create, get, w -> w.addLongArray(rawLongs), List.of(w -> w.addLongArray(longs), w -> w.addLongArray(Arrays.asList(longs)), w -> w.add(rawLongs), w -> w.add(longs), w -> w.add(Arrays.asList(longs))));
			sameBytes("floats", create, get, w -> w.addFloatArray(rawFloats), List.of(w -> w.addFloatArray(floats), w -> w.addFloatArray(Arrays.asList(floats)), w -> w.add(rawFloats), w -> w.add(floats), w -> w.add(Arrays.asList(floats))));
			sameBytes("doubles", create, get, w -> w.addDoubleArray(rawDoubles), List.of(w -> w.addDoubleArray(doubles), w -> w.addDoubleArray(Arrays.asList(doubles)), w -> w.add(rawDoubles), w -> w.add(doubles), w -> w.add(Arrays.asList(doubles))));
			sameBytes("booleans", create, get, w -> w.addBooleanArray(rawBooleans), List.of(w -> w.addBooleanArray(booleans), w -> w.addBooleanArray(Arrays.asList(booleans)), w -> w.add(rawBooleans), w -> w.add(booleans), w -> w.add(Arrays.asList(booleans))));
			sameBytes("texts", create, get, w -> w.addStringUtf8Array(rawTexts), List.of(w -> w.addStringUtf8Array(texts), w -> w.addStringUtf8Array(Arrays.asList(texts)), w -> w.add(texts), w -> w.add(Arrays.asList(texts))));
			sameBytes("latin1 texts", create, get, w -> w.addStringLatin1Array(rawTexts), List.of(w -> w.addStringLatin1Array(texts), w -> w.addStringLatin1Array(Arrays.asList(texts))));
			sameBytes("no array", create, get, w -> w.addByteArray(new byte[0]), List.of(w -> w.addBitArray((Boolean[]) null), w -> w.addBitArray((List<Boolean>) null), w -> w.addByteArray((Byte[]) null), w -> w.addByteArray((List<Byte>) null), w -> w.addByteArrayLeastSignificantBits((Byte[]) null, 3), w -> w.addByteArrayLeastSignificantBits((List<Byte>) null, 3), w -> w.addByteArrayMostSignificantBits((Byte[]) null, 3), w -> w.addByteArrayMostSignificantBits((List<Byte>) null, 3), w -> w.addIntegerArrayLeastSignificantBits((Integer[]) null, 3), w -> w.addIntegerArrayLeastSignificantBits((List<Integer>) null, 3), w -> w.addIntegerArrayMostSignificantBits((Integer[]) null, 3), w -> w.addIntegerArrayMostSignificantBits((List<Integer>) null, 3), w -> w.addIntegerArray((Integer[]) null), w -> w.addIntegerArray((List<Integer>) null), w -> w.addPositiveInteger1Array((Integer[]) null), w -> w.addPositiveInteger1Array((List<Integer>) null), w -> w.addPositiveInteger2Array((Integer[]) null), w -> w.addPositiveInteger2Array((List<Integer>) null), w -> w.addPositiveInteger3Array((Integer[]) null), w -> w.addPositiveInteger3Array((List<Integer>) null), w -> w.addLongArray((Long[]) null), w -> w.addLongArray((List<Long>) null), w -> w.addFloatArray((Float[]) null), w -> w.addFloatArray((List<Float>) null), w -> w.addDoubleArray((Double[]) null), w -> w.addDoubleArray((List<Double>) null), w -> w.addBooleanArray((Boolean[]) null), w -> w.addBooleanArray((List<Boolean>) null), w -> w.addStringUtf8Array((List<String>) null), w -> w.addStringLatin1Array((List<String>) null), w -> w.add((List<?>) null), w -> w.add(new ArrayList<>())));
		}
	}
}
