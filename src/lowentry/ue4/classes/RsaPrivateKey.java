package lowentry.ue4.classes;


import lowentry.ue4.classes.internal.rsa.RsaBigInteger;


public class RsaPrivateKey
{
	public final RsaBigInteger	n;
	public final RsaBigInteger	d;
	
	
	public RsaPrivateKey(RsaBigInteger n, RsaBigInteger d)
	{
		this.n = n;
		this.d = d;
	}
}
