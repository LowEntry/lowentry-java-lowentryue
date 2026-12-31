package lowentry.ue;


import lowentry.ue.library.LowEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.IntUnaryOperator;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;


/** Deflate is compared with the one of Java. CompressionTests.cpp of the plugins and run.php of the PHP library check the same things */
class CompressionTest
{
	/** Words that are repeated in a random order */
	private static byte[] text(int size, long seed)
	{
		String[] words = {"the ", "player ", "health", "position", " = ", "{\"x\":", "1.25", "7", ",\n", "a ", "Low Entry ", "compression ", "}", "and "};
		Random random = new Random(seed);
		StringBuilder text = new StringBuilder();
		while(text.length() < size)
		{
			text.append(words[random.nextInt(words.length)]);
		}
		return Arrays.copyOf(text.toString().getBytes(StandardCharsets.UTF_8), size);
	}
	
	/** Only a few different bytes, some much more often than others */
	private static byte[] uneven(int size, int bits, long seed)
	{
		Random random = new Random(seed);
		byte[] bytes = new byte[size];
		for(int i = 0; i < size; i++)
		{
			bytes[i] = (byte) (Integer.numberOfTrailingZeros(random.nextInt() | (1 << bits)) * 37);
		}
		return bytes;
	}
	
	private static byte[] join(byte[]... parts)
	{
		ByteArrayOutputStream all = new ByteArrayOutputStream();
		for(byte[] part : parts)
		{
			all.writeBytes(part);
		}
		return all.toByteArray();
	}
	
	private static List<byte[]> samples()
	{
		List<byte[]> samples = new ArrayList<>();
		for(int size : new int[]{0, 1, 2, 3, 4, 5, 10, 14, 15, 16, 31, 32, 33, 100, 126, 127, 128, 129, 255, 256, 257, 258, 259, 260, 1000, 16383, 16384, 16385, 32768, 40000, 65535, 65536, 70000, 200000})
		{
			samples.add(BytesTest.noise(size, size));
			samples.add(new byte[size]);
			samples.add(text(size, size));
			samples.add(uneven(size, 25, size));
			samples.add(uneven(size, 3, size));
		}
		// repeated from as far away as possible, and just too far
		byte[] part = BytesTest.noise(300, 1);
		for(int distance : new int[]{4095, 4096, 4097, 32767, 32768, 32769})
		{
			samples.add(join(part, new byte[distance - part.length], part));
			samples.add(join(Arrays.copyOf(part, 3), BytesTest.noise(distance - 3, 2), Arrays.copyOf(part, 3)));
		}
		// different kinds of data after each other, all kinds of blocks
		samples.add(join(text(50000, 1), BytesTest.noise(50000, 1), new byte[50000], uneven(50000, 20, 1), text(50000, 2)));
		return samples;
	}
	
	
	/** With the Inflater of Java */
	private static byte[] inflate(byte[] compressed)
	{
		Inflater inflater = new Inflater(true);
		try
		{
			inflater.setInput(compressed);
			ByteArrayOutputStream all = new ByteArrayOutputStream();
			byte[] buffer = new byte[1 << 16];
			while(!inflater.finished())
			{
				int count = inflater.inflate(buffer);
				if((count == 0) && !inflater.finished())
				{
					return null;
				}
				all.write(buffer, 0, count);
			}
			return (inflater.getRemaining() == 0) ? all.toByteArray() : null;
		}
		catch(DataFormatException e)
		{
			return null;
		}
		finally
		{
			inflater.end();
		}
	}
	
	/** With the Deflater of Java */
	private static byte[] deflate(byte[] data, int level, int strategy)
	{
		Deflater deflater = new Deflater(level, true);
		deflater.setStrategy(strategy);
		deflater.setInput(data);
		deflater.finish();
		ByteArrayOutputStream all = new ByteArrayOutputStream();
		byte[] buffer = new byte[1 << 16];
		while(!deflater.finished())
		{
			all.write(buffer, 0, deflater.deflate(buffer));
		}
		deflater.end();
		return all.toByteArray();
	}
	
	/** The first bit goes into the lowest bit, spaces are ignored */
	private static byte[] bits(String bits)
	{
		bits = bits.replace(" ", "");
		byte[] bytes = new byte[(bits.length() + 7) / 8];
		for(int i = 0; i < bits.length(); i++)
		{
			bytes[i / 8] |= (byte) ((bits.charAt(i) - '0') << (i % 8));
		}
		return bytes;
	}
	
	private static void invalid(String what, byte[] data)
	{
		assertEquals(null, inflate(data), what + ", according to Java");
		assertEquals(0, LowEntry.decompressDeflateV1(data).length, what);
	}
	
	
	@Test
	void everyAlgorithmGivesTheDataBack()
	{
		int index = 0;
		for(byte[] data : samples())
		{
			String what = "sample " + index++ + ", size " + data.length;
			assertArrayEquals(data, LowEntry.decompressLzf(LowEntry.compressLzf(data)), "lzf, " + what);
			byte[] huffman = LowEntry.compressHuffman(data);
			assertArrayEquals(data, LowEntry.decompressHuffman(huffman), "huffman, " + what);
			assertArrayEquals(data, inflate(huffman), "huffman with Java, " + what);
			byte[] deflated = LowEntry.compressDeflateV1(data);
			assertArrayEquals(data, LowEntry.decompressDeflateV1(deflated), "deflate, " + what);
			assertArrayEquals(data, inflate(deflated), "deflate with Java, " + what);
			
			// data that can't be compressed hardly becomes larger
			int most = data.length + 5 + (5 * (data.length / 16384));
			assertTrue((huffman.length <= most) && (deflated.length <= most), what + " became " + huffman.length + " and " + deflated.length);
		}
	}
	
	@Test
	void decompressesDeflateOfOtherSoftware()
	{
		int index = 0;
		for(byte[] data : samples())
		{
			for(int level : new int[]{0, 1, 6, 9})
			{
				for(int strategy : new int[]{Deflater.DEFAULT_STRATEGY, Deflater.FILTERED, Deflater.HUFFMAN_ONLY})
				{
					assertArrayEquals(data, LowEntry.decompressDeflateV1(deflate(data, level, strategy)), "sample " + index + ", level " + level + ", strategy " + strategy);
				}
			}
			index++;
		}
	}
	
	@Test
	void compressesAsWellAsJava()
	{
		for(byte[] data : new byte[][]{text(200000, 1), text(2000, 2), uneven(100000, 25, 3), new byte[100000]})
		{
			int size = LowEntry.compressDeflateV1(data).length;
			int java = deflate(data, 6, Deflater.DEFAULT_STRATEGY).length;
			assertTrue(size <= (java * 1.01) + 3, "size " + size + ", with Java " + java);
			size = LowEntry.compressHuffman(data).length;
			java = deflate(data, 6, Deflater.HUFFMAN_ONLY).length;
			assertTrue(size <= (java * 1.01) + 3, "huffman size " + size + ", with Java " + java);
		}
	}
	
	/** Always gives the same data, in every language */
	private static byte[] sample(int size, int kinds, int repeat)
	{
		byte[] bytes = new byte[size];
		long state = size + kinds + repeat;
		for(int i = 0; i < size; i++)
		{
			state = ((state * 1103515245L) + 12345) & 0x7fffffffL;
			int random = (int) (state >> 16);
			if((repeat > 0) && (i >= 64) && ((random % repeat) == 0))
			{
				int distance = 1 + (int) ((state >> 8) % Math.min(i, 40000));
				for(int n = 3 + (random % 30); (n > 0) && (i < size); n--)
				{
					bytes[i] = bytes[i - distance];
					i++;
				}
				i--;
			}
			else
			{
				bytes[i] = (byte) ((random % kinds) * (random % 7));
			}
		}
		return bytes;
	}
	
	private static String md5(byte[] bytes)
	{
		return LowEntry.bytesToHex(LowEntry.md5(bytes)).toLowerCase();
	}
	
	/** The same results are in the tests of the plugins and the PHP library: they all have to make the same bytes, and what was compressed before has to stay readable */
	@Test
	void knownResults()
	{
		byte[] text = "Low Entry ".repeat(100).getBytes(StandardCharsets.UTF_8);
		assertArrayEquals(BytesTest.hex("0300"), LowEntry.compressHuffman(new byte[0]));
		assertArrayEquals(BytesTest.hex("0300"), LowEntry.compressDeflateV1(new byte[0]));
		assertArrayEquals(BytesTest.hex("4b0400"), LowEntry.compressDeflateV1(new byte[]{'a'}));
		assertArrayEquals(BytesTest.hex("f3c92f5770cd2b29aa0400"), LowEntry.compressHuffman("Low Entry".getBytes(StandardCharsets.UTF_8)));
		assertArrayEquals(BytesTest.hex("f3c92f5770cd2b29aa5418658db24659c3950500"), LowEntry.compressDeflateV1(text));
		assertArrayEquals(text, LowEntry.decompressDeflateV1(BytesTest.hex("f3c92f5770cd2b29aa5418658db24659c3950500")));
		
		// size, kinds, repeat, the data, with Huffman, and with Deflate
		Object[][] results = {
			{0, 1, 0, "d41d8cd98f00b204e9800998ecf8427e", 2, "598f4fe64aefab8f00bcbea4c9239abf", 2, "598f4fe64aefab8f00bcbea4c9239abf"},
			{1, 5, 0, "8666683506aacd900bbd5a74ac4edf68", 3, "8768aab1453a0b438a347f176b03d088", 3, "8768aab1453a0b438a347f176b03d088"},
			{50, 4, 0, "e260358e2bd544bb74d351d4e4991e1b", 40, "0dc406cb0b21c362af4f9789a8bddd14", 40, "0dc406cb0b21c362af4f9789a8bddd14"},
			{300, 20, 9, "50608d913530c31f93a3a5e38c2ae2fe", 236, "2b6a6028d716cd58de4cf7247b7d9756", 176, "c86534e0dfde2b06dbb310f700abd64c"},
			{300, 256, 0, "0ee2ffdb88220d10c7aa893883083c3a", 305, "edd6b315b129ab122a7b976dfa1b0205", 305, "edd6b315b129ab122a7b976dfa1b0205"},
			{5000, 60, 8, "90803338d6d5d6af0b4275205407439a", 4168, "4815fa0d8708675a97ea2ed3139194e8", 2035, "25db78e93b0d8c54d1a0817576761404"},
			{70000, 200, 15, "f1e106b8b4ae6354c5bf303cb1e9c657", 63178, "d4cb318f1490a69ced8ab24dfafc24c4", 46005, "ec51dddc3ed944aceaeb36ea8d3175aa"},
			{100000, 3, 0, "cdb8081f3bc617ddb15b86b251e580e7", 35789, "5024d72b6e73b4bbc9dd55dbc3393388", 42382, "2940a3d42746ced8dca515c563c39e4f"},
			{200000, 256, 40, "881f75c4585a21e134887a5620c961ca", 182595, "acffe798bb2c0aa67bb6db37d5c2bd7f", 155072, "98f9f57980eb12d39a3f7bf5cfbe4379"},
		};
		for(Object[] result : results)
		{
			byte[] data = sample((Integer) result[0], (Integer) result[1], (Integer) result[2]);
			assertEquals(result[3], md5(data), "the data itself");
			byte[] huffman = LowEntry.compressHuffman(data);
			assertEquals(result[4], huffman.length);
			assertEquals(result[5], md5(huffman));
			byte[] deflated = LowEntry.compressDeflateV1(data);
			assertEquals(result[6], deflated.length);
			assertEquals(result[7], md5(deflated));
		}
	}
	
	/** The amounts are Fibonacci numbers, without a limit the longest Huffman codes would be too long */
	@Test
	void veryUnevenAmounts()
	{
		ByteArrayOutputStream all = new ByteArrayOutputStream();
		int a = 1;
		int b = 1;
		for(int i = 0; i < 20; i++)
		{
			for(int j = 0; j < a; j++)
			{
				all.write(i * 11);
			}
			int sum = a + b;
			a = b;
			b = sum;
		}
		byte[] data = Arrays.copyOf(all.toByteArray(), 16384);
		byte[] huffman = LowEntry.compressHuffman(data);
		assertArrayEquals(data, inflate(huffman));
		assertArrayEquals(data, LowEntry.decompressHuffman(huffman));
		assertTrue(huffman.length <= deflate(data, 6, Deflater.HUFFMAN_ONLY).length + 3, "" + huffman.length);
	}
	
	@Test
	void refusesInvalidDeflateData()
	{
		invalid("nothing", new byte[0]);
		invalid("unknown kind of block", bits("1 11 00000"));
		invalid("size of a stored block is wrong", BytesTest.hex("0101000000"));
		invalid("stored block is cut off", BytesTest.hex("010200fdff61"));
		invalid("stored block without a size", BytesTest.hex("0102"));
		invalid("no last block", BytesTest.hex("000000ffff"));
		invalid("no end of the block", bits("1 10 10010001"));
		invalid("symbol 286 doesn't exist", bits("1 10 11000110 0000000 00"));
		invalid("distance symbol 30 doesn't exist", bits("1 10 10010001 0000001 11110 0000000"));
		invalid("distance before the start", bits("1 10 10010001 0000001 00001 0000000 00"));
		invalid("287 literal codes", bits("1 01 01111 00000 0000 000000000000"));
		invalid("31 distance codes", bits("1 01 00000 01111 0000 000000000000"));
		invalid("no codes for the lengths", bits("1 01 00000 00000 0000 000 000 000 000 0000"));
		invalid("too many codes for the lengths", bits("1 01 00000 00000 0000 100 100 100 000 0000"));
		invalid("not enough codes for the lengths", bits("1 01 00000 00000 0000 010 000 000 000 0000"));
		invalid("repeats a length before the first one", bits("1 01 00000 00000 0000 100 100 000 000 0 00 0000"));
		invalid("repeats more lengths than there are", bits("1 01 00000 00000 0000 000 100 100 000 1 1111111 1 1111111"));
		invalid("no code for the end of the block", bits("1 01 00000 00000 0000 000 100 100 000 1 1111111 1 1011011 0000"));
		
		byte[] good = LowEntry.compressDeflateV1(text(3000, 1));
		invalid("something after the end", join(good, new byte[]{0}));
		for(int size = 0; size < good.length; size++)
		{
			invalid("cut off after " + size, Arrays.copyOf(good, size));
		}
	}
	
	/** Whatever is changed, the answer has to be the same as the one of Java */
	@Test
	@Timeout(60)
	void damagedDeflateDataGivesTheSameAsJava()
	{
		Random random = new Random(1);
		byte[][] samples = {LowEntry.compressDeflateV1(text(400, 1)), LowEntry.compressHuffman(uneven(300, 20, 1)), deflate(text(60, 3), 6, Deflater.DEFAULT_STRATEGY), LowEntry.compressDeflateV1(BytesTest.noise(50, 1))};
		int refused = 0;
		for(int i = 0; i < 40000; i++)
		{
			byte[] data = samples[i % samples.length].clone();
			for(int changes = 1 + random.nextInt(3); changes > 0; changes--)
			{
				// mostly in the first part, that has the codes
				int position = random.nextInt(random.nextBoolean() ? Math.min(40, data.length) : data.length);
				data[position] ^= (byte) (1 << random.nextInt(8));
			}
			byte[] expected = inflate(data);
			refused += (expected == null) ? 1 : 0;
			assertArrayEquals((expected == null) ? new byte[0] : expected, LowEntry.decompressDeflateV1(data), () -> LowEntry.bytesToHex(data));
		}
		assertTrue((refused > 5000) && (refused < 39000), "refused " + refused);
		for(int i = 0; i < 40000; i++)
		{
			byte[] data = BytesTest.noise(random.nextInt(60), i);
			byte[] expected = inflate(data);
			assertArrayEquals((expected == null) ? new byte[0] : expected, LowEntry.decompressDeflateV1(data), () -> LowEntry.bytesToHex(data));
		}
	}
	
	private static void invalidLzf(String what, String data)
	{
		assertArrayEquals(new byte[0], LowEntry.decompressLzf(BytesTest.hex(data)), what);
	}
	
	@Test
	void refusesInvalidLzfData()
	{
		invalidLzf("only the kind", "01");
		invalidLzf("unknown kind", "02036161");
		invalidLzf("size 0", "01000061");
		invalidLzf("size is cut off", "0180000100");
		invalidLzf("a size below 128 in 4 bytes", "018000000100616161");
		invalidLzf("no data", "0105");
		invalidLzf("bytes are cut off", "0105046162");
		invalidLzf("the length of a repeated part is missing", "0120026162e0");
		invalidLzf("the distance of a repeated part is missing", "012002616220");
		invalidLzf("repeats from before the start", "010600614005");
		invalidLzf("a repeated part is longer than the size", "0104026162632002");
		assertArrayEquals("abc".getBytes(), LowEntry.decompressLzf(BytesTest.hex("00616263")));
		assertArrayEquals("abcabc".getBytes(), LowEntry.decompressLzf(BytesTest.hex("010602616263200261")));
		
		byte[] good = LowEntry.compressLzf(sample(3000, 60, 8));
		for(int size = 0; size < good.length; size++)
		{
			assertArrayEquals(new byte[0], LowEntry.decompressLzf(Arrays.copyOf(good, size)), "cut off after " + size);
		}
		Random random = new Random(1);
		for(int i = 0; i < 20000; i++)
		{
			byte[] data = good.clone();
			data[5 + random.nextInt(data.length - 5)] = (byte) random.nextInt();
			assertNotNull(LowEntry.decompressLzf(data));
		}
	}
	
	/** The same result is in CompressionTests.cpp of the plugins */
	@Test
	void damagedDeflateDataGivesTheSameInThePlugins()
	{
		byte[][] samples = {LowEntry.compressDeflateV1(sample(400, 40, 6)), LowEntry.compressHuffman(sample(300, 4, 0)), LowEntry.compressDeflateV1(sample(60, 256, 0))};
		ByteArrayOutputStream all = new ByteArrayOutputStream();
		int refused = 0;
		long[] state = {1};
		IntUnaryOperator random = max ->
		{
			state[0] = ((state[0] * 1103515245L) + 12345) & 0x7fffffffL;
			return (int) ((state[0] >> 16) % max);
		};
		for(int i = 0; i < 20000; i++)
		{
			byte[] data = samples[i % 3].clone();
			for(int changes = 1 + random.applyAsInt(3); changes > 0; changes--)
			{
				int position = random.applyAsInt((random.applyAsInt(2) == 0) ? Math.min(40, data.length) : data.length);
				data[position] ^= (byte) (1 << random.applyAsInt(8));
			}
			byte[] expected = inflate(data);
			byte[] result = LowEntry.decompressDeflateV1(data);
			assertArrayEquals((expected == null) ? new byte[0] : expected, result);
			refused += (result.length == 0) ? 1 : 0;
			all.write(result.length >> 8);
			all.write(result.length);
			all.writeBytes(result);
		}
		assertEquals(8571, refused);
		assertEquals("137c80c4c7b28e07ac78ac9080fea6b7", md5(all.toByteArray()));
	}
	
	/** Gives the data when the limit is high enough, and otherwise nothing */
	@Test
	void maximumSize()
	{
		for(int size : new int[]{1, 2, 14, 15, 16, 33, 300, 5000, 70000})
		{
			for(byte[] data : new byte[][]{BytesTest.noise(size, size), new byte[size], sample(size, 60, 8), sample(size, 3, 0)})
			{
				byte[] lzf = LowEntry.compressLzf(data);
				byte[] huffman = LowEntry.compressHuffman(data);
				byte[] deflated = LowEntry.compressDeflateV1(data);
				for(int limit : new int[]{0, -1, size, size + 1, Integer.MAX_VALUE})
				{
					String what = "size " + size + ", limit " + limit;
					assertArrayEquals(data, LowEntry.decompressLzf(lzf, limit), "lzf, " + what);
					assertArrayEquals(data, LowEntry.decompressHuffman(huffman, limit), "huffman, " + what);
					assertArrayEquals(data, LowEntry.decompressDeflateV1(deflated, limit), "deflate, " + what);
				}
				for(int limit : new int[]{size - 1, size / 2, 1})
				{
					if((limit <= 0) || (limit >= size))
					{
						continue;
					}
					String what = "size " + size + ", limit " + limit;
					assertEquals(0, LowEntry.decompressLzf(lzf, limit).length, "lzf, " + what);
					assertEquals(0, LowEntry.decompressHuffman(huffman, limit).length, "huffman, " + what);
					assertEquals(0, LowEntry.decompressDeflateV1(deflated, limit).length, "deflate, " + what);
				}
			}
		}
		
		// more bytes than the size that it says
		assertArrayEquals("abcde".getBytes(), LowEntry.decompressLzf(BytesTest.hex("0103046162636465")));
		assertArrayEquals("abcde".getBytes(), LowEntry.decompressLzf(BytesTest.hex("0103046162636465"), 5));
		assertEquals(0, LowEntry.decompressLzf(BytesTest.hex("0103046162636465"), 4).length);
		assertEquals(0, LowEntry.decompressLzf(null, 5).length);
		assertEquals(0, LowEntry.decompressHuffman(null, 5).length);
		assertEquals(0, LowEntry.decompressDeflateV1(null, 5).length);
	}
	
	@Test
	void missingInputGivesNothing()
	{
		assertEquals(0, LowEntry.compressLzf(null).length);
		assertEquals(0, LowEntry.decompressLzf(null).length);
		assertEquals(0, LowEntry.compressHuffman(null).length);
		assertEquals(0, LowEntry.decompressHuffman(null).length);
		assertEquals(0, LowEntry.compressDeflateV1(null).length);
		assertEquals(0, LowEntry.decompressDeflateV1(null).length);
	}
}
