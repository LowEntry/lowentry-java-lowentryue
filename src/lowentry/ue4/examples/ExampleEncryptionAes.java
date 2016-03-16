package lowentry.ue4.examples;


import lowentry.ue4.library.LowEntry;


public class ExampleEncryptionAes
{
	public static void main(String[] args) throws Throwable
	{
		byte[] key = LowEntry.stringToBytesUtf8("key");
		System.out.println("key: " + LowEntry.bytesToHex(key));
		
		byte[] data = LowEntry.stringToBytesUtf8("top secret data");
		System.out.println("data: " + LowEntry.bytesToHex(data));
		
		byte[] encrypted = LowEntry.encryptAes(data, key);
		System.out.println("encrypted: " + LowEntry.bytesToHex(encrypted));
		
		byte[] decrypted = LowEntry.decryptAes(encrypted, key);
		System.out.println("decrypted: " + LowEntry.bytesToHex(decrypted));
	}
}
