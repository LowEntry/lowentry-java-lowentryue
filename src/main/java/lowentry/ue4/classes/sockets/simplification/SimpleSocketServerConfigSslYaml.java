package lowentry.ue4.classes.sockets.simplification;


import lowentry.ue4.libs.jackson.annotation.JsonIgnoreProperties;
import lowentry.ue4.libs.jackson.annotation.JsonInclude;

import java.util.ArrayList;
import java.util.List;


@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SimpleSocketServerConfigSslYaml
{
	public boolean      enabled;
	public String       supportedProtocols;
	public String       domain;
	public List<String> certificates;
	
	
	public static SimpleSocketServerConfigSslYaml getDefault()
	{
		SimpleSocketServerConfigSslYaml instance = new SimpleSocketServerConfigSslYaml();
		instance.enabled = false;
		instance.supportedProtocols = null;
		instance.domain = "backend.lowentry.com";
		instance.certificates = new ArrayList<>();
		instance.certificates.add("/some/path/to/certchain.pem");
		instance.certificates.add("/some/path/to/privatekey.pem");
		return instance;
	}
}
