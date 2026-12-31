Added Deflate and Huffman compression (`compressDeflateV1`, `decompressDeflateV1`, `compressHuffman`, `decompressHuffman`), with the same results as the plugins. Deflate compresses a lot better than LZF. The result is standard Deflate data (RFC 1951).

All decompress functions can now be given a maximum size. Use it when the data comes from someone else, because a small amount of data can become very large.

Fixed:
- WebSocket packets were lost when several arrived at once, and empty packets only arrived together with the next one.
- `SocketConnection` crashed without a listener, `stop()` didn't always close the connection, and latent function calls that were canceled also failed later.
- Reading bit data that ends exactly at the end of a byte, reading arrays of bits, and copying bit readers.
- Reading from direct ByteBuffers.
- `DynamicByteBuffer.erase` with an offset removed the wrong amount.
- `stringCountOccurrences` could go on forever, `parseHashcash` could crash, and lists with null in them crashed when they were converted to bytes.

Everything stays compatible with the plugins and with existing data.
