package lowentry.ue4.examples;


import lowentry.ue4.library.LowEntry;


public class ExampleHashes
{
	public static void main(String[] args) throws Throwable
	{
		byte[] bytes = LowEntry.stringToBytesUtf8("example data");
		System.out.println("bytes: " + LowEntry.bytesToHex(bytes));
		
		byte[] md5 = LowEntry.md5(bytes);
		System.out.println("md5: " + LowEntry.bytesToHex(md5));
		
		byte[] sha1 = LowEntry.sha1(bytes);
		System.out.println("sha1: " + LowEntry.bytesToHex(sha1));
		
		byte[] sha256 = LowEntry.sha256(bytes);
		System.out.println("sha256: " + LowEntry.bytesToHex(sha256));
		
		byte[] sha512 = LowEntry.sha512(bytes);
		System.out.println("sha512: " + LowEntry.bytesToHex(sha512));
		
		byte[] bcryptSalt = LowEntry.generateRandomBytes(16);
		byte[] bcrypt = LowEntry.bcrypt(bytes, bcryptSalt, 10);
		System.out.println("bcrypt salt: " + LowEntry.bytesToHex(bcryptSalt));
		System.out.println("bcrypt: " + LowEntry.bytesToHex(bcrypt));
	}
}
