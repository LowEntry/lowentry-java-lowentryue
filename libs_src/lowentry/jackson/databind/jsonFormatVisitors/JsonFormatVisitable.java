package lowentry.jackson.databind.jsonFormatVisitors;

import lowentry.jackson.databind.JavaType;
import lowentry.jackson.databind.JsonMappingException;

/**
 * Interface {@link lowentry.jackson.databind.JsonSerializer} implements
 * to allow for visiting type hierarchy.
 */
public interface JsonFormatVisitable
{
    /**
     * Get the representation of the schema to which this serializer will conform.
     * 
     * @param typeHint Type of element (entity like property) being visited
     */
    public void acceptJsonFormatVisitor(JsonFormatVisitorWrapper visitor, JavaType typeHint)
        throws JsonMappingException;
}
