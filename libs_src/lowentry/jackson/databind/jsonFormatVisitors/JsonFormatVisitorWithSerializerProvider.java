/**
 * 
 */
package lowentry.jackson.databind.jsonFormatVisitors;

import lowentry.jackson.databind.SerializerProvider;

/**
 * @author jphelan
 */
public interface JsonFormatVisitorWithSerializerProvider {
    public SerializerProvider getProvider();
    public abstract void setProvider(SerializerProvider provider);
}
