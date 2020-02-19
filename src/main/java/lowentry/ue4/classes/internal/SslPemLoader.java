package lowentry.ue4.classes.internal;


import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import javax.security.auth.x500.X500Principal;
import java.io.ByteArrayInputStream;
import java.security.KeyFactory;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.ArrayList;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


public class SslPemLoader
{
	public static final String[] STANDARD_SUPPORTED_PROTOCOLS = new String[]{"TLSv1.2"}; // java doesn't support 1.3 yet, see:  https://stackoverflow.com/questions/52830481/java-11-chrome-firefox-tls-decrypt-error
	
	
	@SuppressWarnings("unused")
	private static class CertificateData
	{
		public final String outer; // includes  ---- BEGIN -----  etc
		public final String type;  // the type (shown after BEGIN and END)
		public final String inner; // the data in between  ----- BEGIN -----  and  ----- END -----
		
		public CertificateData(String outer, String type, String inner)
		{
			this.outer = outer;
			this.type = type;
			this.inner = inner;
		}
	}
	
	@SuppressWarnings("RedundantThrows")
	private static CertificateData[] getCertificateParts(String fileContent, String type) throws Exception
	{
		type = type.toUpperCase();
		ArrayList<CertificateData> result = new ArrayList<>();
		Matcher m = Pattern.compile("(?m)(?s)^---*BEGIN ([^-]+)---*$([^-]+)^---*END[^-]+-+$").matcher(fileContent);
		int start = 0;
		while(m.find(start))
		{
			String hit = m.group(0);
			String hitType = m.group(1).toUpperCase();
			String hitData = m.group(2);
			start += hit.length();
			if(hitType.contains(type))
			{
				result.add(new CertificateData(hit, hitType, hitData));
			}
		}
		return result.toArray(new CertificateData[0]);
	}
	
	
	private static X509Certificate getCertificate(CertificateData certificateData) throws Exception
	{
		return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(Base64.getMimeDecoder().decode(certificateData.inner)));
	}
	
	private static PrivateKey getPrivateKey(CertificateData keyData) throws Exception
	{
		if(!keyData.type.equals("PRIVATE KEY"))
		{
			throw new RuntimeException("only non-encrypted private keys are supported, tried opening a: " + keyData.type);
		}
		return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Base64.getMimeDecoder().decode(keyData.inner)));
	}
	
	
	public static SSLContext load(final String[] supportedProtocols, final String certificatesContent) throws Exception
	{
		final char[] passwordChars = null; //(password == null) ? null : password.toCharArray();
		
		if((supportedProtocols == null) || (supportedProtocols.length <= 0))
		{
			throw new RuntimeException("no supported protocols were given to SslPemLoader.load()");
		}
		
		
		KeyStore certificates = KeyStore.getInstance(KeyStore.getDefaultType());
		certificates.load(null, null);
		
		
		ArrayList<X509Certificate> certificateArrayList = new ArrayList<>();
		
		{// certificates >>
			final CertificateData[] certchainParts = getCertificateParts(certificatesContent, "CERTIFICATE");
			
			int i = 0;
			for(CertificateData certData : certchainParts)
			{
				i++;
				X509Certificate cert = getCertificate(certData);
				certificateArrayList.add(cert);
				certificates.setCertificateEntry("cert-" + i, cert);
			}
		}// certificates <<
		
		
		ArrayList<X509Certificate> orderedCertificateArrayList = new ArrayList<>();
		
		{// order the cert chain >>
			if(certificateArrayList.size() > 1)
			{
				X509Certificate root = null;
				
				{// find root >>
					for(X509Certificate a : certificateArrayList)
					{
						boolean hasParent = false;
						for(X509Certificate b : certificateArrayList)
						{
							X500Principal issuerDN = b.getIssuerX500Principal();
							X500Principal subjectDN = a.getSubjectX500Principal();
							if(issuerDN.equals(subjectDN))
							{
								// b is parent of a
								hasParent = true;
								break;
							}
						}
						if(!hasParent)
						{
							if(root != null)
							{
								throw new RuntimeException("the certificate chain has 2 roots");
							}
							root = a;
						}
					}
					
					if(root == null)
					{
						throw new RuntimeException("the certificate chain has no root");
					}
				}// find root <<
				
				orderedCertificateArrayList.add(root);
				certificateArrayList.remove(root);
				
				{// keep going through the children till the entire order is known >>
					while(certificateArrayList.size() > 0)
					{
						X509Certificate nextRoot = null;
						
						for(X509Certificate b : certificateArrayList)
						{
							X500Principal issuerDN = root.getIssuerX500Principal();
							X500Principal subjectDN = b.getSubjectX500Principal();
							if(issuerDN.equals(subjectDN))
							{
								// root is parent of b
								if(nextRoot != null)
								{
									throw new RuntimeException("the certificate chain has a certificate with more than 1 child certificate");
								}
								nextRoot = b;
							}
						}
						
						if(nextRoot == null)
						{
							throw new RuntimeException("the certificate chain has a certificate that has no children while it isn't the last certificate in the chain");
						}
						
						root = nextRoot;
						orderedCertificateArrayList.add(root);
						certificateArrayList.remove(root);
					}
				}// keep going through the children till the entire order is known <<
			}
			else
			{
				orderedCertificateArrayList.addAll(certificateArrayList);
				certificateArrayList.clear();
			}
		}// order the cert chain >>
		
		
		{// private key(s) >>
			final CertificateData[] keyParts = getCertificateParts(certificatesContent, "PRIVATE KEY");
			final X509Certificate[] orderedCertificateArray = orderedCertificateArrayList.toArray(new X509Certificate[certificateArrayList.size()]);
			
			int i = 0;
			for(CertificateData keyData : keyParts)
			{
				i++;
				certificates.setKeyEntry("key-" + i, getPrivateKey(keyData), passwordChars, orderedCertificateArray);
			}
		}// private key(s) <<
		
		
		TrustManagerFactory trustManagerFactory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
		trustManagerFactory.init(certificates);
		
		KeyManagerFactory keyManagerFactory = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
		keyManagerFactory.init(certificates, passwordChars);
		
		String maxProtocol = null;
		boolean maxProtocolIsTls = false;
		for(String p : supportedProtocols)
		{
			boolean pIsTls = p.toUpperCase().startsWith("TLS");
			if((maxProtocol == null) || (pIsTls && !maxProtocolIsTls) || (p.compareToIgnoreCase(maxProtocol) > 0))
			{
				maxProtocol = p;
				maxProtocolIsTls = pIsTls;
			}
		}
		SSLContext context = SSLContext.getInstance(maxProtocol);
		context.init(keyManagerFactory.getKeyManagers(), trustManagerFactory.getTrustManagers(), new SecureRandom());
		
		
		return context;
	}
}
