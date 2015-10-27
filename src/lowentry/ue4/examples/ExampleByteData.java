package lowentry.ue4.examples;


import lowentry.ue4.classes.ByteDataReader;
import lowentry.ue4.classes.ByteDataWriter;
import lowentry.ue4.library.LowEntry;


public class ExampleByteData
{
	public static void main(final String[] args) throws Throwable
	{
		ByteDataWriter writer = new ByteDataWriter();
		
		
		// checked type functions
		writer.addInteger(50);
		writer.addInteger(60);
		writer.addInteger(70);
		writer.addInteger(80);
		writer.addInteger(90);
		
		writer.addStringUtf8("test");
		writer.addStringUtf8("test2");
		writer.addStringUtf8("test3");
		
		writer.addBooleanArray(new boolean[]{true, true, false, false});
		
		writer.addStringUtf8Array(new String[]{"a1", "a2", "b1", "b2", "c1", "c2"});
		
		
		// ambiguous functions
		writer.add(50);
		writer.add(60);
		
		writer.add("test2");
		
		writer.add(new int[]{50, 60, 70, 80, 90, 100});
		
		
		
		
		ByteDataReader reader = new ByteDataReader(writer.getBytes());
		
		
		System.out.println(reader.getInteger());
		System.out.println(reader.getInteger());
		System.out.println(reader.getInteger());
		System.out.println(reader.getInteger());
		System.out.println(reader.getInteger());
		
		System.out.println(reader.getStringUtf8());
		System.out.println(reader.getStringUtf8());
		System.out.println(reader.getStringUtf8());
		
		System.out.println(LowEntry.toJsonString(reader.getBooleanArray()));
		
		System.out.println(LowEntry.toJsonString(reader.getStringUtf8Array()));
		
		
		System.out.println(reader.getInteger());
		System.out.println(reader.getInteger());
		
		System.out.println(reader.getStringUtf8());
		
		System.out.println(LowEntry.toJsonString(reader.getIntegerArray()));
	}
}
