package lowentry.ue.classes;


import lowentry.ue.libs.jackson.databind.JsonNode;


public class JsonArrayItem
{
	public final int      index;
	public final JsonNode value;
	
	
	public JsonArrayItem(int index, JsonNode value)
	{
		this.index = index;
		this.value = value;
	}
}
