package lowentry.ue4.classes.http;


import java.io.ByteArrayOutputStream;
import java.util.HashMap;

import lowentry.ue4.library.LowEntry;


public class HttpResponse
{
	protected int							responseCode	= 200;
	protected final HashMap<String,String>	headers			= new HashMap<String,String>();
	protected final ByteArrayOutputStream	content			= new ByteArrayOutputStream();
	
	
	public HttpResponse()
	{
	}
	
	
	/**
	 * Returns the set response code.
	 */
	public int getReponseCode()
	{
		return responseCode;
	}
	
	/**
	 * Sets the response code.
	 */
	public void setResponseCode(int responseCode)
	{
		this.responseCode = responseCode;
	}
	
	/**
	 * Returns the value of the given header, returns null if the header wasn't sent.
	 */
	public String getHeader(String header)
	{
		return headers.get(header);
	}
	
	/**
	 * Sets the value of the given header, set the value to null to remove the header.
	 */
	public void setHeader(String header, String value)
	{
		if(value == null)
		{
			headers.remove(header);
		}
		else
		{
			headers.put(header, value.toLowerCase());
		}
	}
	
	/**
	 * Adds the given content.
	 */
	public void addContent(byte[] bytes)
	{
		if((bytes == null) || (bytes.length <= 0))
		{
			return;
		}
		try
		{
			content.write(bytes);
		}
		catch(Throwable e)
		{
		}
	}
	
	/**
	 * Adds the given content.
	 */
	public void addContent(String text)
	{
		if((text == null) || (text.length() <= 0))
		{
			return;
		}
		try
		{
			content.write(LowEntry.stringToBytesUtf8(text));
		}
		catch(Throwable e)
		{
		}
	}
	
	/**
	 * Clears the added content.
	 */
	public void clearContent()
	{
		content.reset();
	}
	
	/**
	 * Returns the added content.
	 */
	public byte[] getContentAsBytes()
	{
		return content.toByteArray();
	}
	
	/**
	 * Returns the added content.
	 */
	public String getContentAsString()
	{
		return LowEntry.bytesToStringUtf8(content.toByteArray());
	}
	
	/**
	 * Converts the data in this class into an actual response.
	 */
	public byte[] toBytes()
	{
		// TODO_NOW
		return new byte[0];
	}
}
