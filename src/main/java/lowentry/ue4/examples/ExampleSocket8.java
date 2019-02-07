package lowentry.ue4.examples;


import lowentry.ue4.classes.sockets.SimpleSocketClient;
import lowentry.ue4.classes.sockets.SimpleSocketServer;
import lowentry.ue4.classes.sockets.simplification.SimpleSocketServerMain;
import lowentry.ue4.classes.sockets.simplification.SimpleSocketServerMainListener;
import lowentry.ue4.library.LowEntry;


/**
 * This is an example of the Simple Socket Server.
 * 
 * It automatically creates two files, one signals that it's running ("_STATUS__IS_RUNNING_"), and the other file ("_ACTION__SHUTDOWN_") can be deleted to cause the server to gracefully stop (gracefully, meaning: no new connections will be accepted anymore, but the existing connections won't be terminated by the server until the getMaxTimeMsForGracefulShutdown() amount of time has passed).
 * 
 * These classes are great for micro services, since it's a very simple protocol (each packet is simply the bytes length (4 bytes) plus the bytes), so you can easily create socket clients in other languages and with that connect to this server.
 */
public class ExampleSocket8 extends SimpleSocketServerMainListener
{
	public static void main(String[] args) throws Throwable
	{
		// SimpleSocketServer.setDebuggingEnabled();
		SimpleSocketServerMain.run(new ExampleSocket8(), 7780);
	}
	
	@Override
	public void hasStarted()
	{
		System.out.println("Server listening: " + this);
	}
	
	@Override
	public void beforeGracefulShutdown()
	{
		System.out.println("Server is gracefully stopping...");
	}
	
	@Override
	public long getMaxTimeMsForGracefulShutdown()
	{
		return LowEntry.Millis.MINUTES(10);
	}
	
	@Override
	public void hasStopped()
	{
		System.out.println("Server stopped");
	}
	
	@Override
	public void serverErrored(Exception e)
	{
		System.out.println(LowEntry.getStackTrace(e));
	}
	
	@Override
	public void clientErrored(Exception e)
	{
		if(SimpleSocketServer.IS_DEBUGGING)
		{
			System.out.println(LowEntry.getStackTrace(e));
		}
	}
	
	
	// -------------------------------- //
	
	
	@Override
	public void clientConnected(SimpleSocketClient client)
	{
		// client.setAttachment(new Session(client));
	}
	
	@Override
	public void clientDisconnected(SimpleSocketClient client)
	{
	}
	
	
	// -------------------------------- //
	
	
	@Override
	public long getTimeMsBeforeNextTick()
	{
		return 300000; // 5 minutes
	}
	
	@Override
	public void tick()
	{
		// for(SimpleSocketClient client : this)
		// {
		//     client.sendPacket(LowEntry.stringToBytesUtf8("you're still connected huh"));
		// }
	}
	
	
	// -------------------------------- //
	
	
	@Override
	public boolean startReceivingPacket(SimpleSocketClient client, int bytes)
	{
		return ((bytes >= 1) && (bytes <= 5000));
	}
	
	@Override
	public void receivedPacket(SimpleSocketClient client, byte[] bytes)
	{
		if(SimpleSocketServer.IS_DEBUGGING)
		{
			SimpleSocketServer.DEBUGGING_PRINTSTREAM.println(" > " + client + " has send message: " + LowEntry.bytesToHex(bytes));
		}
		// Session session = client.getAttachment();
		// if(session == null)
		// {
		//     client.disconnect();
		//     return;
		// }
		// session.doSomethingWith(bytes);
	}
}
