package lowentry.ue4.classes;


import java.util.Date;


public class ParsedHashCash
{
	private final boolean	valid;
	
	private final String	resource;
	private final Date		date;
	private final int		bits;
	
	
	public ParsedHashCash(boolean valid, String resource, Date date, int bits)
	{
		this.valid = valid;
		
		this.resource = resource;
		this.date = date;
		this.bits = bits;
	}
	
	
	/**
	 * Returns true if the HashCash is valid, false if not valid.
	 */
	public boolean isValid()
	{
		return valid;
	}
	
	/**
	 * Returns the resource given during the creation of the HashCash.
	 */
	public String getResource()
	{
		return resource;
	}
	
	/**
	 * Returns the date given during the creation of the HashCash.
	 */
	public Date getDate()
	{
		return date;
	}
	
	/**
	 * Returns the bits (the strength) of this HashCash.
	 */
	public int getBits()
	{
		return bits;
	}
	
	
	@Override
	public String toString()
	{
		if(!valid)
		{
			return getClass().getSimpleName() + "{invalid}";
		}
		return getClass().getSimpleName() + "{resource=\"" + resource + "\", date=\"" + date + "\", bits=" + bits + "}";
	}
}
