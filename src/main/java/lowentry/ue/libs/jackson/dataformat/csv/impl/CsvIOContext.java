package lowentry.ue.libs.jackson.dataformat.csv.impl;

import lowentry.ue.libs.jackson.core.io.IOContext;
import lowentry.ue.libs.jackson.core.util.BufferRecycler;

@SuppressWarnings("all")
public class CsvIOContext extends IOContext
{
    public CsvIOContext(BufferRecycler br, Object sourceRef, boolean managedResource) {
        super(br, sourceRef, managedResource);
    }

    public TextBuffer csvTextBuffer() {
        return new TextBuffer(_bufferRecycler);
    }
}
