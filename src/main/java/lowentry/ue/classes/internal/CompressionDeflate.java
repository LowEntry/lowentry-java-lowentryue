package lowentry.ue.classes.internal;


import java.util.Arrays;


/**
 * Deflate, the algorithm of zip, gzip and png (RFC 1951), without a header or a checksum.<br>
 * <br>
 * It finds sequences that were in the data before, and replaces them by a length and a distance (LZ77). What remains is written with Huffman codes: bytes and lengths that are used often get a short code, others a longer one.<br>
 * <br>
 * The code of the Unreal Engine plugin and the PHP library is the same, they have to give exactly the same bytes.
 */
public final class CompressionDeflate
{
	private static final int MIN_MATCH   = 3;
	private static final int MAX_MATCH   = 258;
	private static final int WINDOW_SIZE = 1 << 15;

	/** A match of 3 bytes costs more than it saves when it's further away than this */
	private static final int MAX_DISTANCE_OF_MIN_MATCH = 1 << 12;

	/** How many earlier places are tried for every match, more is slower and compresses a bit better */
	private static final int MAX_TRIES = 128;

	/** Matches that are shorter than this are only used if the next byte doesn't have a longer one */
	private static final int LAZY_MATCH = 32;

	/** Every block has its own Huffman codes */
	private static final int MAX_BLOCK_TOKENS = 1 << 14;
	private static final int MAX_STORED_SIZE  = 65535;

	private static final int END_OF_BLOCK       = 256;
	private static final int LITERAL_COUNT      = 286;
	private static final int DISTANCE_COUNT     = 30;
	private static final int LENGTH_CODE_COUNT  = 19;
	private static final int MAX_BITS           = 15;
	private static final int MAX_LENGTH_CODE_BITS = 7;

	private static final int[] LENGTH_BASE       = {3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31, 35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258};
	private static final int[] LENGTH_EXTRA      = {0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0};
	private static final int[] DISTANCE_BASE     = {1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193, 257, 385, 513, 769, 1025, 1537, 2049, 3073, 4097, 6145, 8193, 12289, 16385, 24577};
	private static final int[] DISTANCE_EXTRA    = {0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13};
	private static final int[] LENGTH_CODE_ORDER = {16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15};


	private CompressionDeflate()
	{
	}


	/**
	 * Without searching for sequences only the Huffman codes remain. The result can be decompressed in the same way.
	 */
	public static byte[] compress(byte[] data, boolean findSequences)
	{
		return new Compressor(data).compress(findSequences);
	}

	/**
	 * Returns null if the data isn't valid, or if it becomes larger than maxSize (0 means that there is no limit).
	 */
	public static byte[] decompress(byte[] data, int maxSize)
	{
		return new Decompressor(data, maxSize).decompress();
	}


	private static int[] fixedLiteralLengths()
	{
		int[] lengths = new int[288];
		Arrays.fill(lengths, 0, 144, 8);
		Arrays.fill(lengths, 144, 256, 9);
		Arrays.fill(lengths, 256, 280, 7);
		Arrays.fill(lengths, 280, 288, 8);
		return lengths;
	}

	private static int[] fixedDistanceLengths()
	{
		int[] lengths = new int[30];
		Arrays.fill(lengths, 5);
		return lengths;
	}


	private static final class Compressor
	{
		private final byte[]                      data;
		private final CompressionByteArrayBuffer out;
		private       int                         outLength = 0;
		private       int                         bitBuffer = 0;
		private       int                         bitCount  = 0;

		// the first 3 bytes of every place are in a table, together with the place before that had the same (place + 1, 0 means that there is none)
		private int   hashShift;
		private int   previousMask;
		private int[] latest;
		private int[] previous;

		// a byte, or (length << 16) | distance
		private final int[] tokens;
		private       int   tokenCount = 0;
		private final int[] literalCounts  = new int[LITERAL_COUNT];
		private final int[] distanceCounts = new int[DISTANCE_COUNT];


		private Compressor(byte[] data)
		{
			this.data = data;
			this.out = new CompressionByteArrayBuffer((data.length / 2) + 16, 1 << 16);
			this.tokens = new int[Math.min(data.length, MAX_BLOCK_TOKENS)];
		}


		private byte[] compress(boolean findSequences)
		{
			int blockStart = 0;
			int position = 0;
			int match = -1; // not searched yet

			if(findSequences)
			{
				int hashBits = 8;
				while((hashBits < 15) && ((1 << hashBits) < data.length))
				{
					hashBits++;
				}
				hashShift = 32 - hashBits;
				previousMask = (1 << hashBits) - 1;
				latest = new int[1 << hashBits];
				previous = new int[1 << hashBits];
			}

			while(position < data.length)
			{
				if(tokenCount == MAX_BLOCK_TOKENS)
				{
					writeBlock(blockStart, position, false);
					blockStart = position;
				}

				if(!findSequences)
				{
					addLiteral(position);
					position++;
					continue;
				}

				if(match < 0)
				{
					match = findMatch(position);
					remember(position);
				}
				int length = match >> 16;
				if(length < MIN_MATCH)
				{
					addLiteral(position);
					position++;
					match = -1;
					continue;
				}

				int next = position + 1;
				if((length < LAZY_MATCH) && (next < data.length))
				{
					int nextMatch = findMatch(next);
					remember(next);
					if((nextMatch >> 16) > length)
					{
						addLiteral(position);
						position++;
						match = nextMatch;
						continue;
					}
					next++;
				}

				addMatch(length, match & 0xffff);
				position += length;
				while(next < position)
				{
					remember(next);
					next++;
				}
				match = -1;
			}

			writeBlock(blockStart, position, true);
			if(bitCount > 0)
			{
				out.set(outLength++, (byte) bitBuffer);
			}
			return out.getData(outLength);
		}


		private int hash(int position)
		{
			int bytes = ((data[position] & 0xff) << 16) | ((data[position + 1] & 0xff) << 8) | (data[position + 2] & 0xff);
			return (bytes * 0x9e3779b1) >>> hashShift;
		}

		private void remember(int position)
		{
			if((position + MIN_MATCH) <= data.length)
			{
				int hash = hash(position);
				previous[position & previousMask] = latest[hash];
				latest[hash] = position + 1;
			}
		}

		/** Returns (length << 16) | distance, or 0 */
		private int findMatch(int position)
		{
			int maxLength = Math.min(MAX_MATCH, data.length - position);
			if(maxLength < MIN_MATCH)
			{
				return 0;
			}

			int bestLength = MIN_MATCH - 1;
			int bestDistance = 0;
			int candidate = latest[hash(position)] - 1;
			for(int tries = MAX_TRIES; (tries > 0) && (candidate >= 0) && ((position - candidate) <= WINDOW_SIZE); tries--)
			{
				if(data[candidate + bestLength] == data[position + bestLength])
				{
					int length = 0;
					while((length < maxLength) && (data[candidate + length] == data[position + length]))
					{
						length++;
					}
					if(length > bestLength)
					{
						bestLength = length;
						bestDistance = position - candidate;
						if(length == maxLength)
						{
							break;
						}
					}
				}
				candidate = previous[candidate & previousMask] - 1;
			}

			if((bestDistance == 0) || ((bestLength == MIN_MATCH) && (bestDistance > MAX_DISTANCE_OF_MIN_MATCH)))
			{
				return 0;
			}
			return (bestLength << 16) | bestDistance;
		}


		private static int log2(int value)
		{
			return 31 - Integer.numberOfLeadingZeros(value);
		}

		private static int lengthCode(int length)
		{
			int value = length - MIN_MATCH;
			if(value < 8)
			{
				return value;
			}
			if(length == MAX_MATCH)
			{
				return 28;
			}
			int log = log2(value);
			return ((log - 1) << 2) + ((value >> (log - 2)) & 3);
		}

		private static int distanceCode(int distance)
		{
			int value = distance - 1;
			if(value < 4)
			{
				return value;
			}
			int log = log2(value);
			return (log << 1) + ((value >> (log - 1)) & 1);
		}

		private void addLiteral(int position)
		{
			int literal = data[position] & 0xff;
			tokens[tokenCount++] = literal;
			literalCounts[literal]++;
		}

		private void addMatch(int length, int distance)
		{
			tokens[tokenCount++] = (length << 16) | distance;
			literalCounts[END_OF_BLOCK + 1 + lengthCode(length)]++;
			distanceCounts[distanceCode(distance)]++;
		}


		/** The first bit goes into the lowest bit */
		private void writeBits(int value, int count)
		{
			bitBuffer |= value << bitCount;
			bitCount += count;
			while(bitCount >= 8)
			{
				out.set(outLength++, (byte) bitBuffer);
				bitBuffer >>>= 8;
				bitCount -= 8;
			}
		}

		private void writeBlock(int start, int end, boolean last)
		{
			literalCounts[END_OF_BLOCK] = 1;
			int[] literalLengths = codeLengths(literalCounts, MAX_BITS);
			int[] distanceLengths = codeLengths(distanceCounts, MAX_BITS);

			int literalCount = LITERAL_COUNT;
			while((literalCount > 257) && (literalLengths[literalCount - 1] == 0))
			{
				literalCount--;
			}
			int distanceCount = DISTANCE_COUNT;
			while((distanceCount > 1) && (distanceLengths[distanceCount - 1] == 0))
			{
				distanceCount--;
			}

			int[] lengths = Arrays.copyOf(literalLengths, literalCount + distanceCount);
			System.arraycopy(distanceLengths, 0, lengths, literalCount, distanceCount);
			int[] packed = packLengths(lengths);
			int[] packedCounts = new int[LENGTH_CODE_COUNT];
			for(int item : packed)
			{
				packedCounts[item & 0xff]++;
			}
			int[] packedLengths = codeLengths(packedCounts, MAX_LENGTH_CODE_BITS);
			int packedCount = LENGTH_CODE_COUNT;
			while((packedCount > 4) && (packedLengths[LENGTH_CODE_ORDER[packedCount - 1]] == 0))
			{
				packedCount--;
			}

			int dynamicSize = 14 + (packedCount * 3) + size(packedCounts, packedLengths) + (packedCounts[16] * 2) + (packedCounts[17] * 3) + (packedCounts[18] * 7) + size(literalCounts, literalLengths) + size(distanceCounts, distanceLengths);
			int fixedSize = size(literalCounts, fixedLiteralLengths()) + size(distanceCounts, fixedDistanceLengths());
			int extraSize = 0;
			for(int i = 0; i < LENGTH_EXTRA.length; i++)
			{
				extraSize += literalCounts[END_OF_BLOCK + 1 + i] * LENGTH_EXTRA[i];
			}
			for(int i = 0; i < DISTANCE_COUNT; i++)
			{
				extraSize += distanceCounts[i] * DISTANCE_EXTRA[i];
			}

			// stored: 3 bits, the rest of that byte, and 32 bits for the size. A block never has more than 4 MB of data, so this fits
			int storedParts = Math.max(1, ((end - start) + MAX_STORED_SIZE - 1) / MAX_STORED_SIZE);
			int storedSize = ((end - start) * 8) + (storedParts * 40) - 5 + ((13 - bitCount) & 7);

			if(storedSize < (3 + Math.min(dynamicSize, fixedSize) + extraSize))
			{
				writeStored(start, end, last);
			}
			else if(fixedSize <= dynamicSize)
			{
				writeBits(last ? 1 : 0, 1);
				writeBits(1, 2);
				writeTokens(fixedLiteralLengths(), fixedDistanceLengths());
			}
			else
			{
				writeBits(last ? 1 : 0, 1);
				writeBits(2, 2);
				writeBits(literalCount - 257, 5);
				writeBits(distanceCount - 1, 5);
				writeBits(packedCount - 4, 4);
				for(int i = 0; i < packedCount; i++)
				{
					writeBits(packedLengths[LENGTH_CODE_ORDER[i]], 3);
				}
				int[] packedCodes = codes(packedLengths);
				for(int item : packed)
				{
					int symbol = item & 0xff;
					writeBits(packedCodes[symbol], packedLengths[symbol]);
					if(symbol >= 16)
					{
						writeBits(item >> 8, (symbol == 16) ? 2 : ((symbol == 17) ? 3 : 7));
					}
				}
				writeTokens(literalLengths, distanceLengths);
			}

			tokenCount = 0;
			Arrays.fill(literalCounts, 0);
			Arrays.fill(distanceCounts, 0);
		}

		private void writeStored(int start, int end, boolean last)
		{
			do
			{
				int size = Math.min(end - start, MAX_STORED_SIZE);
				writeBits((last && ((start + size) == end)) ? 1 : 0, 1);
				writeBits(0, 2);
				if(bitCount > 0)
				{
					writeBits(0, 8 - bitCount);
				}
				writeBits(size, 16);
				writeBits(size ^ 0xffff, 16);
				if(size > 0)
				{
					out.set(outLength, data, start, size);
					outLength += size;
				}
				start += size;
			}
			while(start < end);
		}

		private void writeTokens(int[] literalLengths, int[] distanceLengths)
		{
			int[] literalCodes = codes(literalLengths);
			int[] distanceCodes = codes(distanceLengths);
			for(int i = 0; i < tokenCount; i++)
			{
				int token = tokens[i];
				if(token < 256)
				{
					writeBits(literalCodes[token], literalLengths[token]);
					continue;
				}

				int length = token >> 16;
				int code = lengthCode(length);
				writeBits(literalCodes[END_OF_BLOCK + 1 + code], literalLengths[END_OF_BLOCK + 1 + code]);
				writeBits(length - LENGTH_BASE[code], LENGTH_EXTRA[code]);

				int distance = token & 0xffff;
				code = distanceCode(distance);
				writeBits(distanceCodes[code], distanceLengths[code]);
				writeBits(distance - DISTANCE_BASE[code], DISTANCE_EXTRA[code]);
			}
			writeBits(literalCodes[END_OF_BLOCK], literalLengths[END_OF_BLOCK]);
		}

		private static int size(int[] counts, int[] lengths)
		{
			int size = 0;
			for(int i = 0; i < counts.length; i++)
			{
				size += counts[i] * lengths[i];
			}
			return size;
		}


		/** Lengths that are the same after each other are written as one: 16 repeats the one before 3 to 6 times, 17 and 18 are 3 to 10 and 11 to 138 times 0. Returns symbol | (extra bits << 8) */
		private static int[] packLengths(int[] lengths)
		{
			int[] packed = new int[lengths.length];
			int count = 0;
			int i = 0;
			while(i < lengths.length)
			{
				int length = lengths[i];
				int repeats = 1;
				while(((i + repeats) < lengths.length) && (lengths[i + repeats] == length))
				{
					repeats++;
				}
				i += repeats;

				if(length == 0)
				{
					while(repeats >= 11)
					{
						int part = Math.min(repeats, 138);
						packed[count++] = 18 | ((part - 11) << 8);
						repeats -= part;
					}
					if(repeats >= 3)
					{
						packed[count++] = 17 | ((repeats - 3) << 8);
						repeats = 0;
					}
				}
				else
				{
					packed[count++] = length;
					repeats--;
					while(repeats >= 3)
					{
						int part = Math.min(repeats, 6);
						packed[count++] = 16 | ((part - 3) << 8);
						repeats -= part;
					}
				}
				while(repeats > 0)
				{
					packed[count++] = length;
					repeats--;
				}
			}
			return Arrays.copyOf(packed, count);
		}
	}


	/**
	 * Gives every symbol that is used the length of its Huffman code: the more it's used, the shorter it is.
	 */
	static int[] codeLengths(int[] counts, int maxBits)
	{
		// sorted by how often they're used, and by symbol if that is the same
		int[] sorted = new int[counts.length];
		int used = 0;
		for(int symbol = 0; symbol < counts.length; symbol++)
		{
			if(counts[symbol] > 0)
			{
				sorted[used++] = (counts[symbol] << 9) | symbol;
			}
		}
		// there are always at least 2 codes, some decompressors don't accept less
		for(int symbol = 0; used < 2; symbol++)
		{
			if(counts[symbol] == 0)
			{
				sorted[used++] = symbol;
			}
		}
		Arrays.sort(sorted, 0, used);

		// builds the tree, by always joining the 2 that are used the least. The first ones are the symbols, after that the joined ones, which are made in the right order already
		int[] weights = new int[(2 * used) - 1];
		int[] parents = new int[(2 * used) - 1];
		for(int i = 0; i < used; i++)
		{
			weights[i] = sorted[i] >> 9;
		}
		int symbolIndex = 0;
		int joinedIndex = used;
		for(int node = used; node < weights.length; node++)
		{
			for(int i = 0; i < 2; i++)
			{
				int smallest;
				if((symbolIndex < used) && ((joinedIndex >= node) || (weights[symbolIndex] <= weights[joinedIndex])))
				{
					smallest = symbolIndex++;
				}
				else
				{
					smallest = joinedIndex++;
				}
				weights[node] += weights[smallest];
				parents[smallest] = node;
			}
		}

		// how many codes there are of every length
		int[] depths = new int[weights.length];
		int[] lengthCounts = new int[maxBits + 1];
		int space = 0; // of all codes together, there is room for 1 << maxBits
		for(int node = weights.length - 2; node >= 0; node--)
		{
			depths[node] = depths[parents[node]] + 1;
			if(node < used)
			{
				int length = Math.min(depths[node], maxBits);
				lengthCounts[length]++;
				space += 1 << (maxBits - length);
			}
		}

		// codes that were too long have been made shorter, which takes more room than there is: others have to become longer
		while(space > (1 << maxBits))
		{
			int length = maxBits - 1;
			while(lengthCounts[length] == 0)
			{
				length--;
			}
			lengthCounts[length]--;
			lengthCounts[length + 1] += 2;
			lengthCounts[maxBits]--;
			space--;
		}

		// the symbols that are used the least get the longest codes
		int[] lengths = new int[counts.length];
		int index = 0;
		for(int length = maxBits; length > 0; length--)
		{
			for(int i = lengthCounts[length]; i > 0; i--)
			{
				lengths[sorted[index++] & 0x1ff] = length;
			}
		}
		return lengths;
	}

	/**
	 * Gives the codes for the given lengths, with their bits the other way around, because Huffman codes start with their highest bit.
	 */
	static int[] codes(int[] lengths)
	{
		int[] next = new int[MAX_BITS + 2];
		for(int length : lengths)
		{
			next[length + 1]++;
		}
		next[1] = 0;
		for(int bits = 1; bits <= MAX_BITS; bits++)
		{
			next[bits] = (next[bits - 1] + next[bits]) << 1;
		}

		int[] codes = new int[lengths.length];
		for(int symbol = 0; symbol < lengths.length; symbol++)
		{
			int length = lengths[symbol];
			if(length > 0)
			{
				int code = next[length]++;
				int reversed = 0;
				for(int i = 0; i < length; i++)
				{
					reversed = (reversed << 1) | (code & 1);
					code >>= 1;
				}
				codes[symbol] = reversed;
			}
		}
		return codes;
	}


	/**
	 * Finds the symbols of Huffman codes.
	 */
	private static final class Codes
	{
		private static final int FAST_BITS = 9;

		/** For every possible next 9 bits: (symbol << 4) | length, or 0 if the code is longer than that */
		private final int[] fast = new int[1 << FAST_BITS];

		private final int[]   lengthCounts = new int[MAX_BITS + 1];
		private final int[]   symbols;
		private final boolean valid;


		private Codes(int[] lengths, boolean canBeIncomplete)
		{
			int used = 0;
			for(int length : lengths)
			{
				if(length > 0)
				{
					lengthCounts[length]++;
					used++;
				}
			}

			int space = 1;
			boolean fits = true;
			for(int length = 1; length <= MAX_BITS; length++)
			{
				space = (space << 1) - lengthCounts[length];
				if(space < 0)
				{
					fits = false;
					break;
				}
			}
			// only a single code of 1 bit, or none at all, is allowed to leave room
			valid = fits && ((space == 0) || (canBeIncomplete && (used == lengthCounts[1])));

			symbols = new int[used];
			if(!valid)
			{
				return;
			}

			int[] offsets = new int[MAX_BITS + 2];
			for(int length = 1; length <= MAX_BITS; length++)
			{
				offsets[length + 1] = offsets[length] + lengthCounts[length];
			}
			int[] codes = codes(lengths);
			for(int symbol = 0; symbol < lengths.length; symbol++)
			{
				int length = lengths[symbol];
				if(length > 0)
				{
					symbols[offsets[length]++] = symbol;
					for(int i = codes[symbol]; (length <= FAST_BITS) && (i < fast.length); i += (1 << length))
					{
						fast[i] = (symbol << 4) | length;
					}
				}
			}
		}
	}


	private static final class Decompressor
	{
		private final byte[]                      data;
		private final CompressionByteArrayBuffer out;
		private final int                         maxLength;
		private       int                         outLength = 0;
		private       int                         position  = 0;
		private       int                         bitBuffer = 0;
		private       int                         bitCount  = 0;


		private Decompressor(byte[] data, int maxSize)
		{
			this.data = data;
			this.maxLength = (maxSize > 0) ? maxSize : Integer.MAX_VALUE;
			this.out = new CompressionByteArrayBuffer((int) Math.min(data.length * 4L, 1 << 16));
		}


		private byte[] decompress()
		{
			while(true)
			{
				int last = readBits(1);
				int type = readBits(2);
				boolean success;
				if(type == 0)
				{
					success = readStored();
				}
				else if(type == 1)
				{
					success = readTokens(new Codes(fixedLiteralLengths(), false), fixedDistances());
				}
				else if(type == 2)
				{
					success = readDynamic();
				}
				else
				{
					success = false; // unknown, or there is no data anymore
				}
				if(!success)
				{
					return null;
				}
				if(last == 1)
				{
					// bytes that weren't read don't belong to it
					return (((bitCount >> 3) + (data.length - position)) == 0) ? out.getData(outLength) : null;
				}
			}
		}

		private static Codes fixedDistances()
		{
			int[] lengths = new int[32]; // the last 2 can't be used, but do take room
			Arrays.fill(lengths, 5);
			return new Codes(lengths, false);
		}


		/** Makes sure that there are enough bits for a code, or all that are left */
		private void fill()
		{
			while((bitCount < 16) && (position < data.length))
			{
				bitBuffer |= (data[position++] & 0xff) << bitCount;
				bitCount += 8;
			}
		}

		/** Returns -1 if there aren't enough bits, count is at most 16 */
		private int readBits(int count)
		{
			fill();
			if(bitCount < count)
			{
				return -1;
			}
			int value = bitBuffer & ((1 << count) - 1);
			bitBuffer >>>= count;
			bitCount -= count;
			return value;
		}

		/** Returns -1 if there is no such code */
		private int readSymbol(Codes codes)
		{
			fill();
			int fast = codes.fast[bitBuffer & (codes.fast.length - 1)];
			if(fast > 0)
			{
				int length = fast & 15;
				if(length > bitCount)
				{
					return -1;
				}
				bitBuffer >>>= length;
				bitCount -= length;
				return fast >> 4;
			}

			int code = 0;
			int first = 0;
			int index = 0;
			for(int length = 1; (length <= MAX_BITS) && (length <= bitCount); length++)
			{
				code |= (bitBuffer >> (length - 1)) & 1;
				int count = codes.lengthCounts[length];
				if((code - first) < count)
				{
					bitBuffer >>>= length;
					bitCount -= length;
					return codes.symbols[index + (code - first)];
				}
				index += count;
				first = (first + count) << 1;
				code <<= 1;
			}
			return -1;
		}


		private boolean readStored()
		{
			// starts at a whole byte
			readBits(bitCount & 7);
			int size = readBits(16);
			int check = readBits(16);
			if((size < 0) || (check < 0) || (size != (check ^ 0xffff)))
			{
				return false;
			}

			// whole bytes that were read already
			position -= bitCount >> 3;
			bitBuffer = 0;
			bitCount = 0;

			if((size > (data.length - position)) || !hasRoom(size))
			{
				return false;
			}
			if(size > 0)
			{
				out.set(outLength, data, position, size);
				outLength += size;
				position += size;
			}
			return true;
		}

		private boolean hasRoom(int count)
		{
			return count <= (maxLength - outLength);
		}

		private boolean readDynamic()
		{
			int literalCount = readBits(5) + 257;
			int distanceCount = readBits(5) + 1;
			int packedCount = readBits(4) + 4;
			if((literalCount < 257) || (literalCount > LITERAL_COUNT) || (distanceCount < 1) || (distanceCount > DISTANCE_COUNT) || (packedCount < 4))
			{
				return false;
			}

			int[] packedLengths = new int[LENGTH_CODE_COUNT];
			for(int i = 0; i < packedCount; i++)
			{
				int length = readBits(3);
				if(length < 0)
				{
					return false;
				}
				packedLengths[LENGTH_CODE_ORDER[i]] = length;
			}
			Codes packed = new Codes(packedLengths, false);
			if(!packed.valid)
			{
				return false;
			}

			int[] lengths = new int[literalCount + distanceCount];
			int count = 0;
			while(count < lengths.length)
			{
				int symbol = readSymbol(packed);
				if(symbol < 0)
				{
					return false;
				}
				if(symbol < 16)
				{
					lengths[count++] = symbol;
					continue;
				}

				if((symbol == 16) && (count == 0))
				{
					return false; // there is nothing to repeat
				}
				int length = (symbol == 16) ? lengths[count - 1] : 0;
				int extra = readBits((symbol == 16) ? 2 : ((symbol == 17) ? 3 : 7));
				int repeats = extra + ((symbol == 18) ? 11 : 3);
				if((extra < 0) || (repeats > (lengths.length - count)))
				{
					return false;
				}
				Arrays.fill(lengths, count, count + repeats, length);
				count += repeats;
			}
			if(lengths[END_OF_BLOCK] == 0)
			{
				return false;
			}

			Codes literals = new Codes(Arrays.copyOf(lengths, literalCount), true);
			Codes distances = new Codes(Arrays.copyOfRange(lengths, literalCount, lengths.length), true);
			return literals.valid && distances.valid && readTokens(literals, distances);
		}

		private boolean readTokens(Codes literals, Codes distances)
		{
			while(true)
			{
				int symbol = readSymbol(literals);
				if(symbol < 0)
				{
					return false;
				}
				if(symbol < END_OF_BLOCK)
				{
					if(!hasRoom(1))
					{
						return false;
					}
					out.set(outLength++, (byte) symbol);
					continue;
				}
				if(symbol == END_OF_BLOCK)
				{
					return true;
				}

				int code = symbol - (END_OF_BLOCK + 1);
				if(code >= LENGTH_BASE.length)
				{
					return false;
				}
				int extra = readBits(LENGTH_EXTRA[code]);
				if(extra < 0)
				{
					return false;
				}
				int length = LENGTH_BASE[code] + extra;

				code = readSymbol(distances);
				if((code < 0) || (code >= DISTANCE_COUNT))
				{
					return false;
				}
				extra = readBits(DISTANCE_EXTRA[code]);
				if(extra < 0)
				{
					return false;
				}
				int distance = DISTANCE_BASE[code] + extra;
				if((distance > outLength) || !hasRoom(length))
				{
					return false;
				}

				// one by one, because it can overlap: a distance of 1 repeats the last byte
				for(int i = 0; i < length; i++)
				{
					out.set(outLength, out.get(outLength - distance));
					outLength++;
				}
			}
		}
	}
}
