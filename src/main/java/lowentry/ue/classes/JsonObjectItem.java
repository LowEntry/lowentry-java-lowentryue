package lowentry.ue.classes;


import lowentry.ue.libs.jackson.databind.JsonNode;


public class JsonObjectItem
{
	public final String   key;
	public final JsonNode value;
	
	
	public JsonObjectItem(String key, JsonNode value)
	{
		this.key = key;
		this.value = value;
	}
}
