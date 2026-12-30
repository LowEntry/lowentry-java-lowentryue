package lowentry.ue;


import lowentry.ue.classes.AesKey;
import lowentry.ue.classes.RsaKeys;
import lowentry.ue.library.LowEntry;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;


class CryptoTest
{
	@Test
	void hashes() throws Exception
	{
		for(int size : new int[]{0, 1, 55, 56, 63, 64, 65, 111, 112, 127, 128, 129, 1000})
		{
			byte[] data = BytesTest.noise(size, size);
			assertArrayEquals(MessageDigest.getInstance("MD5").digest(data), LowEntry.md5(data));
			assertArrayEquals(MessageDigest.getInstance("SHA-1").digest(data), LowEntry.sha1(data));
			assertArrayEquals(MessageDigest.getInstance("SHA-256").digest(data), LowEntry.sha256(data));
			assertArrayEquals(MessageDigest.getInstance("SHA-512").digest(data), LowEntry.sha512(data));
		}
		assertEquals(20, LowEntry.pearson(new byte[]{1, 2, 3}, 20).length);
	}
	
	/** $2a$05$CCCCCCCCCCCCCCCCCCCCC.E5YPO9kmyuRGyh0XouQYb4YMJKvyOeW is the official example for "U*U", standard BCrypt adds a 0 behind the password */
	@Test
	void bcrypt()
	{
		byte[] salt = BytesTest.hex("10410410410410410410410410410410");
		byte[] hash = LowEntry.bcrypt(new byte[]{'U', '*', 'U', 0}, salt, 5);
		assertEquals(24, hash.length);
		assertArrayEquals(BytesTest.hex("1bb69143f9a8d304c8d23d99ab049a77a68e2ccc744206"), Arrays.copyOf(hash, 23));
	}
	
	@Test
	void hashcash()
	{
		String hash = LowEntry.hashcash("some resource", 12);
		assertTrue(LowEntry.parseHashcash(hash).isValid());
		assertEquals("some resource", LowEntry.parseHashcash(hash).getResource());
		assertFalse(LowEntry.parseHashcash("nonsense").isValid());
	}
	
	@Test
	void aes()
	{
		for(int keyLength : new int[]{1, 16, 17, 24, 25, 32, 50})
		{
			byte[] key = BytesTest.noise(keyLength, keyLength);
			AesKey aesKey = LowEntry.createAesKey(key);
			for(int size : new int[]{0, 1, 7, 8, 15, 16, 17, 31, 32, 33, 1000, 2400, 2401, 65536})
			{
				byte[] data = BytesTest.noise(size, size);
				for(boolean hash : new boolean[]{false, true})
				{
					String what = "key " + keyLength + ", data " + size + ", hash " + hash;
					// there are two implementations, they have to understand each other
					assertArrayEquals(data, LowEntry.decryptAes(LowEntry.encryptAes(data, key, hash), key, hash), what);
					assertArrayEquals(data, LowEntry.decryptAes(LowEntry.encryptAes(data, aesKey, hash), aesKey, hash), what);
					assertArrayEquals(data, LowEntry.decryptAes(LowEntry.encryptAes(data, aesKey, hash), key, hash), what);
					assertArrayEquals(data, LowEntry.decryptAes(LowEntry.encryptAes(data, key, hash), aesKey, hash), what);
				}
			}
		}
	}
	
	@Test
	void aesWithHashRefusesWrongKeysAndChangedData()
	{
		byte[] key = BytesTest.noise(32, 1);
		byte[] data = BytesTest.noise(200, 2);
		byte[] encrypted = LowEntry.encryptAes(data, key, true);
		assertEquals(0, LowEntry.decryptAes(encrypted, BytesTest.noise(32, 3), true).length);
		int accepted = 0;
		for(int i = 0; i < encrypted.length; i++)
		{
			byte[] changed = encrypted.clone();
			changed[i] ^= 1;
			byte[] decrypted = LowEntry.decryptAes(changed, key, true);
			if((decrypted.length > 0) && !Arrays.equals(decrypted, data))
			{
				accepted++;
			}
		}
		// the hash has 2 bytes, a change goes unnoticed once in 65536 times
		assertTrue(accepted <= 1);
	}
	
	/** Known and kept, because existing data and the plugins use this hash */
	@Test
	void aesHashOnlyLooksAtTheFirst256Bytes()
	{
		byte[] key = BytesTest.noise(32, 1);
		byte[] data = BytesTest.noise(1000, 2);
		byte[] changed = LowEntry.encryptAes(data, key, true);
		changed[600] ^= 1;
		byte[] decrypted = LowEntry.decryptAes(changed, key, true);
		assertEquals(data.length, decrypted.length);
		assertFalse(Arrays.equals(data, decrypted));
	}
	
	/** With java.util.Random the first 4 bytes of a message are one nextInt(), which gives away all but 16 bits of its state, and with that every IV after it */
	@Test
	void aesIvsCanNotBePredicted()
	{
		AesKey key = LowEntry.createAesKey(BytesTest.noise(32, 1));
		byte[] keyBytes = BytesTest.noise(32, 1);
		byte[] data = new byte[16]; // gives 16 bytes of padding, so 4 calls to nextInt()
		assertFalse(isNextIvPredictable(LowEntry.encryptAes(data, keyBytes), LowEntry.encryptAes(data, keyBytes), LowEntry.encryptAes(data, keyBytes)));
		assertFalse(isNextIvPredictable(LowEntry.encryptAes(data, key), LowEntry.encryptAes(data, key), LowEntry.encryptAes(data, key)));
	}
	
	private static boolean isNextIvPredictable(byte[] first, byte[] second, byte[] third)
	{
		for(int low = 0; low < 65536; low++)
		{
			long state = ((iv(first) & 0xffffffffL) << 16) | low;
			state = skipRandom(state, 5);
			if((int) (state >>> 16) != iv(second))
			{
				continue;
			}
			state = skipRandom(state, 5);
			if((int) (state >>> 16) == iv(third))
			{
				return true;
			}
		}
		return false;
	}
	
	private static long skipRandom(long state, int count)
	{
		for(int i = 0; i < count; i++)
		{
			state = ((state * 0x5DEECE66DL) + 0xBL) & ((1L << 48) - 1);
		}
		return state;
	}
	
	private static int iv(byte[] encrypted)
	{
		return (encrypted[0] & 0xff) | ((encrypted[1] & 0xff) << 8) | ((encrypted[2] & 0xff) << 16) | (encrypted[3] << 24);
	}
	
	@Test
	void brokenInputNeverThrows()
	{
		RsaKeys keys = LowEntry.generateRsaKeys(512);
		for(int size = 0; size < 100; size++)
		{
			byte[] bytes = BytesTest.noise(size, size);
			LowEntry.decryptAes(bytes, new byte[]{1, 2, 3}, true);
			LowEntry.decryptAes(bytes, new byte[0], false);
			LowEntry.decryptRsa(bytes, keys.privateKey);
			LowEntry.verifySignatureRsa(bytes, bytes, keys.publicKey);
			LowEntry.bytesToRsaPublicKey(bytes);
			LowEntry.bytesToRsaPrivateKey(bytes);
		}
	}
	
	@Test
	void rsa()
	{
		RsaKeys keys = LowEntry.generateRsaKeys(1024);
		byte[] data = "A short secret".getBytes(StandardCharsets.UTF_8);
		byte[] encrypted = LowEntry.encryptRsa(data, keys.publicKey);
		assertArrayEquals(data, LowEntry.decryptRsa(encrypted, keys.privateKey));
		assertFalse(Arrays.equals(encrypted, LowEntry.encryptRsa(data, keys.publicKey)));
		
		byte[] hash = LowEntry.sha256(data);
		byte[] signature = LowEntry.signRsa(hash, keys.privateKey);
		assertTrue(LowEntry.verifySignatureRsa(signature, hash, keys.publicKey));
		assertFalse(LowEntry.verifySignatureRsa(signature, LowEntry.sha256(encrypted), keys.publicKey));
		signature[signature.length / 2] ^= 1;
		assertFalse(LowEntry.verifySignatureRsa(signature, hash, keys.publicKey));
		
		RsaKeys read = new RsaKeys(LowEntry.bytesToRsaPublicKey(LowEntry.rsaPublicKeyToBytes(keys.publicKey)), LowEntry.bytesToRsaPrivateKey(LowEntry.rsaPrivateKeyToBytes(keys.privateKey)));
		assertNotNull(read.publicKey);
		assertArrayEquals(data, LowEntry.decryptRsa(LowEntry.encryptRsa(data, read.publicKey), read.privateKey));
	}
}
