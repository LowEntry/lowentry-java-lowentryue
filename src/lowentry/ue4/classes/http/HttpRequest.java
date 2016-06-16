package lowentry.ue4.classes.http;


import java.util.HashMap;

import lowentry.ue4.library.LowEntry;


public class HttpRequest
{
	protected final boolean					secure;
	protected final String					type;
	protected final String					path;
	protected final byte[]					content;
	protected final HashMap<String,String>	headers			= new HashMap<String,String>();
	protected final HashMap<String,String>	getVariables	= new HashMap<String,String>();
	protected final HashMap<String,String>	postVariables	= new HashMap<String,String>();
	
	
	public HttpRequest(boolean secure, String type, String path, byte[] content)
	{
		this.secure = secure;
		this.type = type.toUpperCase();
		this.path = path;
		this.content = content;
	}
	
	
	/**
	 * Returns true if the connection uses SSL, returns false otherwise.
	 */
	public boolean isSecure()
	{
		return secure;
	}
	
	/**
	 * Returns the type of the request, like GET, POST, etc.
	 */
	public String getType()
	{
		return type;
	}
	
	/**
	 * Returns the path of the request, like /test/index.html.
	 */
	public String getPath()
	{
		return path;
	}
	
	/**
	 * Returns the value of the Content-Type header, returns null if the header wasn't sent.
	 */
	public String getContentType()
	{
		return getHeader("content-type");
	}
	
	/**
	 * Returns the content of the request as bytes.
	 */
	public byte[] getContentAsBytes()
	{
		return content;
	}
	
	/**
	 * Returns the content of the request as a String.
	 */
	public String getContentAsString()
	{
		return LowEntry.bytesToStringUtf8(content);
	}
	
	/**
	 * Returns the value of the given header, returns null if the header wasn't sent.
	 */
	public String getHeader(String header)
	{
		return headers.get(header);
	}
	
	/**
	 * Returns the value of the given GET variable, returns null if the variable wasn't sent.
	 */
	public String _GET(String key)
	{
		return getVariables.get(key);
	}
	
	/**
	 * Returns the value of the given POST variable, returns null if the variable wasn't sent.
	 */
	public String _POST(String key)
	{
		return postVariables.get(key);
	}
	
	/**
	 * Returns the sent GET variables.
	 */
	public HashMap<String,String> _GET()
	{
		return getVariables;
	}
	
	/**
	 * Returns the sent POST variables.
	 */
	public HashMap<String,String> _POST()
	{
		return postVariables;
	}
}
