package lowentry.ue;


import lowentry.ue.classes.RsaKeys;
import lowentry.ue.classes.RsaPrivateKey;
import lowentry.ue.classes.RsaPublicKey;
import lowentry.ue.classes.internal.rsa.RsaBigInteger;
import lowentry.ue.library.LowEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.math.BigInteger;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;


/** The numbers of the library are compared with the ones of Java. EncryptionTests.cpp of the plugins checks the same things. */
class RsaTest
{
	/** Many zeros and ones, mistakes in carries and lengths don't show up with ordinary random numbers */
	private static BigInteger number(Random random, int maxWords)
	{
		int words = 1 + random.nextInt(maxWords);
		boolean ordinary = (random.nextInt(4) == 0);
		int[] special = {0, 0, 0, -1, -1, -1, 1, 0x80000000};
		BigInteger value = BigInteger.ZERO;
		for(int i = 0; i < words; i++)
		{
			int word = (ordinary || random.nextInt(4) == 0) ? random.nextInt() : special[random.nextInt(special.length)];
			value = value.shiftLeft(32).or(BigInteger.valueOf(word & 0xffffffffL));
		}
		return value;
	}
	
	private static RsaBigInteger rsa(BigInteger value)
	{
		return new RsaBigInteger(1, value.toByteArray());
	}
	
	private static void same(BigInteger expected, RsaBigInteger actual, String what)
	{
		assertNotNull(actual, what);
		assertEquals(expected.signum(), actual.signum, what);
		RsaBigInteger positive = (actual.signum < 0) ? RsaBigInteger.ZERO.subtract(actual) : actual;
		assertEquals(expected.abs(), new BigInteger(1, positive.toByteArray()), what); // the bytes don't have a sign
	}
	
	private static byte[] publicKey(BigInteger n, BigInteger e)
	{
		return LowEntry.rsaPublicKeyToBytes(new RsaPublicKey(rsa(n), rsa(e)));
	}
	
	
	@Test
	void numbers()
	{
		Random random = new Random(1);
		for(int i = 0; i < 6000; i++)
		{
			int max = (i % 20 == 0) ? 300 : 40; // large numbers are multiplied and divided in another way
			BigInteger a = number(random, max);
			BigInteger b = number(random, max);
			String what = a.toString(16) + " and " + b.toString(16);
			same(a.add(b), rsa(a).add(rsa(b)), "add " + what);
			same(a.subtract(b), rsa(a).subtract(rsa(b)), "subtract " + what);
			same(a.multiply(b), rsa(a).multiply(rsa(b)), "multiply " + what);
			RsaBigInteger number = rsa(a);
			same(a.multiply(a), number.multiply(number), "square " + what);
			same(a.gcd(b), rsa(a).gcd(rsa(b)), "gcd " + what);
			assertEquals(a.compareTo(b), rsa(a).compareTo(rsa(b)), "compare " + what);
			assertEquals(a.equals(b), rsa(a).equals(rsa(b)), "equals " + what);
			assertEquals(a.bitLength(), rsa(a).bitLength(), "bit length " + what);
			if(b.signum() != 0)
			{
				BigInteger c = number(random, 2 * max);
				same(c.remainder(b), rsa(c).remainder(rsa(b)), "remainder " + c.toString(16) + " by " + b.toString(16));
			}
		}
	}
	
	@Test
	void largeNumbers()
	{
		Random random = new Random(2);
		for(int words : new int[]{79, 80, 81, 127, 128, 160, 215, 216, 239, 240, 241, 320, 500, 750})
		{
			BigInteger a = new BigInteger(words * 32, random).setBit((words * 32) - 1);
			BigInteger b = new BigInteger(words * 32, random).setBit((words * 32) - 1);
			same(a.multiply(b), rsa(a).multiply(rsa(b)), "multiply, words " + words);
			RsaBigInteger number = rsa(a);
			same(a.multiply(a), number.multiply(number), "square, words " + words);
			for(int extra : new int[]{0, 1, 39, 40, 41, words, 2 * words})
			{
				BigInteger c = new BigInteger((words + extra) * 32, random).setBit(((words + extra) * 32) - 1);
				same(c.remainder(b), rsa(c).remainder(rsa(b)), "remainder, words " + (words + extra) + " by " + words);
				// parts that are zero
				c = a.shiftLeft(extra * 32);
				same(c.remainder(b), rsa(c).remainder(rsa(b)), "remainder with zeros, words " + (words + extra) + " by " + words);
			}
		}
	}
	
	@Test
	void inverses()
	{
		Random random = new Random(3);
		for(int i = 0; i < 3000; i++)
		{
			BigInteger a = number(random, 40);
			BigInteger m = number(random, 40).setBit(0).shiftLeft((i % 3 == 0) ? 0 : random.nextInt(200));
			String what = a.toString(16) + " mod " + m.toString(16);
			if(a.gcd(m).equals(BigInteger.ONE) && !m.equals(BigInteger.ONE))
			{
				same(a.modInverse(m), rsa(a).modInverse(rsa(m)), what);
			}
			else if(!m.equals(BigInteger.ONE))
			{
				assertNull(rsa(a).modInverse(rsa(m)), what);
			}
		}
	}
	
	@Test
	void powers()
	{
		Random random = new Random(4);
		BigInteger[] exponents = {BigInteger.ZERO, BigInteger.ONE, BigInteger.TWO, BigInteger.valueOf(3), BigInteger.valueOf(17), BigInteger.valueOf(65536), BigInteger.valueOf(65537), BigInteger.valueOf(0xffffffffL)};
		for(int i = 0; i < 2000; i++)
		{
			BigInteger a = number(random, (i % 5 == 0) ? 1 : 12);
			BigInteger e = (i % 2 == 0) ? exponents[random.nextInt(exponents.length)] : number(random, 8);
			BigInteger m = number(random, (i % 7 == 0) ? 1 : 12);
			if(i % 3 != 0)
			{
				m = m.setBit(0);
			}
			if(m.signum() != 0)
			{
				same(a.modPow(e, m), rsa(a).modPow(rsa(e), rsa(m)), a.toString(16) + " ^ " + e.toString(16) + " mod " + m.toString(16));
			}
		}
		for(int bits : new int[]{1024, 2559, 2560, 2592, 4096, 6000})
		{
			BigInteger m = new BigInteger(bits, random).setBit(bits - 1).setBit(0);
			BigInteger a = new BigInteger(bits - 1, random);
			same(a.modPow(BigInteger.valueOf(65537), m), rsa(a).modPow(rsa(BigInteger.valueOf(65537)), rsa(m)), "bits " + bits);
		}
	}
	
	@Test
	void primes()
	{
		Random random = new Random(5);
		for(int value = 3; value < 3000; value += 2)
		{
			assertEquals(BigInteger.valueOf(value).isProbablePrime(50), rsa(BigInteger.valueOf(value)).primeToCertainty(100), "" + value);
		}
		for(int bits : new int[]{16, 32, 33, 48, 64, 94, 95, 96, 99, 100, 101, 128, 192, 256, 512, 1024})
		{
			for(int i = 0; i < 25; i++)
			{
				BigInteger prime = BigInteger.probablePrime(bits, random);
				assertTrue(rsa(prime).primeToCertainty(100), prime + " is a prime");
				BigInteger other = prime.add(BigInteger.TWO);
				if(!other.isProbablePrime(80))
				{
					assertFalse(rsa(other).primeToCertainty(100), other + " isn't a prime");
				}
			}
		}
		// these pass simple tests: Carmichael numbers, and strong pseudoprimes for the bases 2 to 37
		for(String value : new String[]{"561", "1105", "294409", "3215031751", "3825123056546413051", "318665857834031151167461"})
		{
			assertFalse(rsa(new BigInteger(value)).primeToCertainty(100), value);
		}
	}
	
	@Test
	@Timeout(60)
	void generatedPrimesAreRandomPrimesOfTheRightLength()
	{
		assertNull(RsaBigInteger.probablePrime(1));
		for(int bits : new int[]{2, 3, 5, 8, 13, 16, 19, 20, 32, 40, 64, 94, 95, 96, 128, 200, 256})
		{
			for(int i = 0; i < 20; i++)
			{
				BigInteger prime = new BigInteger(1, RsaBigInteger.probablePrime(bits).toByteArray());
				assertEquals(bits, prime.bitLength());
				assertTrue(prime.isProbablePrime(80), prime + " isn't a prime, bits " + bits);
			}
		}
		assertFalse(RsaBigInteger.probablePrime(128).equals(RsaBigInteger.probablePrime(128)));
	}
	
	@Test
	@Timeout(120)
	void everyGeneratedKeyWorks()
	{
		int[][] amounts = {{64, 50}, {96, 50}, {128, 50}, {160, 50}, {192, 50}, {200, 50}, {256, 30}, {384, 20}, {512, 20}, {1024, 5}, {2048, 1}, {3072, 1}};
		for(int[] amount : amounts)
		{
			int bits = amount[0];
			for(int i = 0; i < amount[1]; i++)
			{
				RsaKeys keys = LowEntry.generateRsaKeys(bits);
				assertNotNull(keys, "bits " + bits);
				BigInteger n = new BigInteger(1, keys.publicKey.n.toByteArray());
				BigInteger e = new BigInteger(1, keys.publicKey.e.toByteArray());
				BigInteger d = new BigInteger(1, keys.privateKey.d.toByteArray());
				BigInteger p = new BigInteger(1, keys.privateKey.p.toByteArray());
				BigInteger q = new BigInteger(1, keys.privateKey.q.toByteArray());
				assertTrue(p.isProbablePrime(80) && q.isProbablePrime(80), "primes, bits " + bits);
				assertEquals(n, p.multiply(q));
				assertEquals(BigInteger.ONE, e.multiply(d).mod(p.subtract(BigInteger.ONE).multiply(q.subtract(BigInteger.ONE))));
				if(bits >= 96)
				{
					byte[] hash = {1, (byte) i};
					byte[] signature = LowEntry.signRsa(hash, keys.privateKey);
					assertTrue(LowEntry.verifySignatureRsa(signature, hash, keys.publicKey), "signature, bits " + bits);
				}
				if(bits >= 512)
				{
					byte[] data = BytesTest.noise(20, i);
					assertArrayEquals(data, LowEntry.decryptRsa(LowEntry.encryptRsa(data, keys.publicKey), keys.privateKey), "decrypt, bits " + bits);
				}
			}
		}
	}
	
	/** Keys of other software nearly always use 65537 */
	@Test
	void keysWithAnOrdinaryExponent()
	{
		Random random = new Random(6);
		for(int bits : new int[]{512, 1024, 2048, 4096})
		{
			for(int exponent : new int[]{3, 17, 65537})
			{
				BigInteger e = BigInteger.valueOf(exponent);
				BigInteger p, q, phi;
				do
				{
					p = BigInteger.probablePrime(bits / 2, random);
					q = BigInteger.probablePrime(bits / 2, random);
					phi = p.subtract(BigInteger.ONE).multiply(q.subtract(BigInteger.ONE));
				}
				while(!phi.gcd(e).equals(BigInteger.ONE) || p.equals(q));
				BigInteger n = p.multiply(q);
				RsaPublicKey publicKey = LowEntry.bytesToRsaPublicKey(publicKey(n, e));
				RsaPrivateKey privateKey = LowEntry.bytesToRsaPrivateKey(LowEntry.rsaPrivateKeyToBytes(new RsaPrivateKey(rsa(n), rsa(e.modInverse(phi)), rsa(p), rsa(q))));
				byte[] data = BytesTest.noise(20, bits + exponent);
				assertArrayEquals(data, LowEntry.decryptRsa(LowEntry.encryptRsa(data, publicKey), privateKey), "bits " + bits + ", exponent " + exponent);
				byte[] signature = LowEntry.signRsa(data, privateKey);
				assertTrue(LowEntry.verifySignatureRsa(signature, data, publicKey), "bits " + bits + ", exponent " + exponent);
				assertFalse(LowEntry.verifySignatureRsa(signature, BytesTest.noise(20, 0), publicKey), "bits " + bits + ", exponent " + exponent);
			}
		}
	}
}
