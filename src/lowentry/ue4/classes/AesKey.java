package lowentry.ue4.classes;


public class AesKey
{
	public final int		length;
	public final byte[][]	subkeys;
	
	
	public AesKey(int length, byte[][] subkeys)
	{
		this.length = length;
		this.subkeys = subkeys;
	}
}
