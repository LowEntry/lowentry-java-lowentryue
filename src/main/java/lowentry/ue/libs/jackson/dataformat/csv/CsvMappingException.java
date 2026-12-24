package lowentry.ue.libs.jackson.dataformat.csv;

import lowentry.ue.libs.jackson.databind.JsonMappingException;

/**
 * Format-specific exception used to indicate problems regarding handling of CSV
 * content above minimal decoding, based on {@link CsvSchema}.
 *
 * @since 2.9
 */
@SuppressWarnings("all")
public class CsvMappingException extends JsonMappingException
{
    private static final long serialVersionUID = 1L;

    protected final CsvSchema _schema;

    public CsvMappingException(CsvParser p, String msg, CsvSchema schema) {
        super(p, msg);
        _schema = schema;
    }

    public CsvMappingException(CsvGenerator gen, String msg, CsvSchema schema) {
        super(gen, msg);
        _schema = schema;
    }

    public static CsvMappingException from(CsvParser p, String msg, CsvSchema schema) {
        return new CsvMappingException(p, msg, schema);
    }

    public static CsvMappingException from(CsvGenerator gen, String msg, CsvSchema schema) {
        return new CsvMappingException(gen, msg, schema);
    }

    public CsvSchema getSchema() {
        return _schema;
    }
}
