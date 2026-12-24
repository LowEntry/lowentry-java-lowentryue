package lowentry.ue.classes;


import lowentry.ue.classes.internal.rsa.RsaBigInteger;


public class RsaPublicKey
{
	public final RsaBigInteger n;
	public final RsaBigInteger e;
	
	
	public RsaPublicKey(RsaBigInteger n, RsaBigInteger e)
	{
		this.n = n;
		this.e = e;
	}
}
