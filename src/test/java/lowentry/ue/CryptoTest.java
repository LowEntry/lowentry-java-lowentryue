package lowentry.ue;


import lowentry.ue.classes.AesKey;
import lowentry.ue.classes.RsaKeys;
import lowentry.ue.classes.RsaPrivateKey;
import lowentry.ue.classes.RsaPublicKey;
import lowentry.ue.library.LowEntry;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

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
	void aesIvsAreDifferentEveryTime()
	{
		AesKey key = LowEntry.createAesKey(BytesTest.noise(32, 1));
		byte[] keyBytes = BytesTest.noise(32, 1);
		Set<Integer> ivs = new HashSet<>();
		for(int i = 0; i < 100; i++)
		{
			ivs.add(iv(LowEntry.encryptAes(new byte[16], keyBytes)));
			ivs.add(iv(LowEntry.encryptAes(new byte[16], key)));
		}
		assertTrue(ivs.size() > 195, "only " + ivs.size() + " different IVs in 200 messages");
	}
	
	/** Made with version 4.0.0, the plugins and the PHP library have the same test: data that was encrypted before always has to stay readable */
	@Test
	void dataOfOlderVersionsStaysReadable()
	{
		byte[] key = "a key that both sides know".getBytes(StandardCharsets.UTF_8);
		byte[] data = new byte[300];
		for(int i = 0; i < data.length; i++)
		{
			data[i] = (byte) (i * 7);
		}
		byte[] aes = BytesTest.hex("39c01efaaa43fec1bdef238ff3d5f244b4df37e7cdae3e3b66308366c12c8eef7001a9bfd285a269678f4009c7b4b81cfe42d44d42cf1b8fab41314804d41e628b3b70b0bf6bce15e8900e237999d4ab27b93046bd314812b7685c03f05d902fa270db0725ea1a3e6b770b683fc0002b58095f1b0c4f8bd2a801aaf58f2cee1631baa47cae1c27a60a55e6e1f8c7632000e68aad66c35103886d9f32a71c54e1eacb1345caf1138b192b32d6ab57ed18d3a5fc0ccc9fd162855eac55c50479a9d422142962436987234b2efcf4fdb1d44c5f2b34c88abfff40d74622ff411a68ca4b1e0ba5e62d6f851eee2ff731047dbd48ea119b7592b0cbcd9bb9c94326c4b412db0c44c40083ec621a067f15259d0a13f42dfa20b640a37af4ffaa48ed0b8298c7f10e9bee9b7d92cef0a892a20a1d347a1e");
		assertArrayEquals(data, LowEntry.decryptAes(aes, key, true));
		assertArrayEquals(data, LowEntry.decryptAes(aes, LowEntry.createAesKey(key), true));
		assertEquals(0, LowEntry.decryptAes(BytesTest.hex("069ffc0bea8c19c6f94f5808cab8bb7d4c5393c2"), key, true).length);
		
		RsaPublicKey publicKey = LowEntry.bytesToRsaPublicKey(BytesTest.hex("4050c5935cefbd636bd1d17ece1c2079602ce056dde1f487b33dab4be11a46005d107e2c36d514d330c122d0d8407abc294af5779157e105b69898b5410fe796018968d696c4d3c501f27a50215be3c7db"));
		RsaPrivateKey privateKey = LowEntry.bytesToRsaPrivateKey(BytesTest.hex("4050c5935cefbd636bd1d17ece1c2079602ce056dde1f487b33dab4be11a46005d107e2c36d514d330c122d0d8407abc294af5779157e105b69898b5410fe7960140377bf07fbcfad7b9010e19c7487a9a87847a2d0c196c2723fbf514aacf74445afe33caa40a1c8cb37283f2aa4ce79904301f83e34a6e9447c459230ce529dbff209eb87471916701115fd0afa63178c59b354a9730cb9c15ebcf9b6fb5c25be4ef8246d1587182e67b9fbc95560d9011686ef606629d73fab9898351922485940f"));
		assertArrayEquals("secret".getBytes(StandardCharsets.UTF_8), LowEntry.decryptRsa(BytesTest.hex("18f3a86cb7d739e371144f78f2079dcd8ca26dd6f1ac53900bd3359389eb84ed8d3b250beb6b044ec06ba6c6bd5d010a1075c813a2f9447feb571028359370d3"), privateKey));
		assertTrue(LowEntry.verifySignatureRsa(BytesTest.hex("19efdf427ce35071d9760220cfd04244e5d23f571f881fe0cd0d307bc28492667f4cad0641617ceabb894bf2008d318c0f72146f8a544a518f489afe147c2c1d"), LowEntry.md5(data), publicKey));
		assertArrayEquals(BytesTest.hex("4050c5935cefbd636bd1d17ece1c2079602ce056dde1f487b33dab4be11a46005d107e2c36d514d330c122d0d8407abc294af5779157e105b69898b5410fe796018968d696c4d3c501f27a50215be3c7db"), LowEntry.rsaPublicKeyToBytes(publicKey));
		assertArrayEquals(BytesTest.hex("4050c5935cefbd636bd1d17ece1c2079602ce056dde1f487b33dab4be11a46005d107e2c36d514d330c122d0d8407abc294af5779157e105b69898b5410fe7960140377bf07fbcfad7b9010e19c7487a9a87847a2d0c196c2723fbf514aacf74445afe33caa40a1c8cb37283f2aa4ce79904301f83e34a6e9447c459230ce529dbff209eb87471916701115fd0afa63178c59b354a9730cb9c15ebcf9b6fb5c25be4ef8246d1587182e67b9fbc95560d9011686ef606629d73fab9898351922485940f"), LowEntry.rsaPrivateKeyToBytes(privateKey));
	}
	
	@Test
	void rsaMessagesOfEveryLength()
	{
		RsaKeys keys = LowEntry.generateRsaKeys(1024);
		RsaKeys largeKeys = LowEntry.generateRsaKeys(2560); // more than 225 bytes of padding is stored in another way
		for(int size = 1; size <= 94; size++)
		{
			byte[] data = BytesTest.noise(size, size);
			assertArrayEquals(data, LowEntry.decryptRsa(LowEntry.encryptRsa(data, keys.publicKey), keys.privateKey), "size " + size);
			if((size <= 3) || (size % 20 == 0))
			{
				assertArrayEquals(data, LowEntry.decryptRsa(LowEntry.encryptRsa(data, largeKeys.publicKey), largeKeys.privateKey), "large key, size " + size);
			}
		}
		// known and kept: what doesn't fit is left out
		byte[] data = BytesTest.noise(200, 1);
		assertArrayEquals(Arrays.copyOf(data, 94), LowEntry.decryptRsa(LowEntry.encryptRsa(data, keys.publicKey), keys.privateKey));
		assertEquals(0, LowEntry.encryptRsa(new byte[0], keys.publicKey).length);
	}
	
	@Test
	void missingInputGivesNothing()
	{
		RsaKeys keys = LowEntry.generateRsaKeys(512);
		byte[] key = {1, 2, 3};
		assertEquals(0, LowEntry.encryptAes(null, key).length);
		assertEquals(0, LowEntry.decryptAes(null, key).length);
		assertEquals(0, LowEntry.encryptRsa(null, keys.publicKey).length);
		assertEquals(0, LowEntry.encryptRsa(key, null).length);
		assertEquals(0, LowEntry.decryptRsa(null, keys.privateKey).length);
		assertEquals(0, LowEntry.decryptRsa(key, null).length);
		assertEquals(0, LowEntry.signRsa(null, keys.privateKey).length);
		assertEquals(0, LowEntry.signRsa(key, null).length);
		assertEquals(0, LowEntry.signRsa(new byte[64], keys.privateKey).length, "the hash is too long for the key");
		assertFalse(LowEntry.verifySignatureRsa(null, key, keys.publicKey));
		assertFalse(LowEntry.verifySignatureRsa(key, null, keys.publicKey));
		assertFalse(LowEntry.verifySignatureRsa(key, key, null));
		assertEquals(0, LowEntry.rsaPublicKeyToBytes(null).length);
		assertEquals(0, LowEntry.rsaPrivateKeyToBytes(null).length);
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
