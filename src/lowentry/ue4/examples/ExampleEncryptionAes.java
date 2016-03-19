package lowentry.ue4.examples;


import lowentry.ue4.classes.AesKey;
import lowentry.ue4.library.LowEntry;


public class ExampleEncryptionAes
{
	public static void main(String[] args) throws Throwable
	{
		byte[] key = LowEntry.stringToBytesUtf8("key");
		System.out.println("key: " + LowEntry.bytesToHex(key));
		
		
		System.out.println();
		
		
		// simple encryption and decryption
		
		byte[] data = LowEntry.stringToBytesUtf8("top secret data");
		System.out.println("data: " + LowEntry.bytesToHex(data));
		
		byte[] encrypted = LowEntry.encryptAes(data, key);
		System.out.println("encrypted: " + LowEntry.bytesToHex(encrypted));
		
		byte[] decrypted = LowEntry.decryptAes(encrypted, key);
		System.out.println("decrypted: " + LowEntry.bytesToHex(decrypted));
		
		
		System.out.println();
		
		
		// for better performance at the cost of increased memory usage, you can encrypt and decrypt with an AesKey
		
		AesKey key2 = LowEntry.createAesKey(key);
		
		byte[] data2 = LowEntry.stringToBytesUtf8("top secret data");
		System.out.println("data2: " + LowEntry.bytesToHex(data2));
		
		byte[] encrypted2 = LowEntry.encryptAes(data2, key2);
		System.out.println("encrypted2: " + LowEntry.bytesToHex(encrypted2));
		
		byte[] decrypted2 = LowEntry.decryptAes(encrypted2, key2);
		System.out.println("decrypted2: " + LowEntry.bytesToHex(decrypted2));
	}
}
