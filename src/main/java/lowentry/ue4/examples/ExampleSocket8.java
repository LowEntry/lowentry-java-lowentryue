package lowentry.ue4.examples;


import lowentry.ue4.classes.sockets.SimpleSocketClient;
import lowentry.ue4.classes.sockets.SimpleSocketServer;
import lowentry.ue4.classes.sockets.simplification.SimpleSocketServerMain;
import lowentry.ue4.classes.sockets.simplification.SimpleSocketServerMainListener;
import lowentry.ue4.library.LowEntry;


/**
 * This is an example of the Simple Socket Server.
 * 
 * It automatically creates two files, one signals that it's running ("_STATUS__IS_RUNNING_") which also contains the PID of the Java process, and the other file ("_ACTION__SHUTDOWN_") can be deleted to cause the server to gracefully stop (gracefully, meaning: no new connections will be accepted anymore, but the existing connections won't be terminated by the server until the getMaxTimeMsForGracefulShutdown() amount of time has passed).
 * 
 * These classes are great for micro services, since it's a very simple protocol, plus it supports both normal sockets as well as websockets.
 * 
 * The protocol is:
 * 1) the client sends \r\n\r\n (or for websockets, the HTTP header ending with \r\n\r\n), based on this, the client will be treated as a normal tcp socket or as a websocket
 * 2a) if the client is a normal socket, then each packet (send or received) will simply be the length of the bytes (int32, so 4 bytes, in big endian) plus of course the bytes
 * 2b) if the client is a websocket, then each packet is simply the bytes and nothing more than that, since the websocket protocol internally handles sending the length of the bytes
 */
public class ExampleSocket8 extends SimpleSocketServerMainListener
{
	public static void main(String[] args) throws Throwable
	{
		SimpleSocketServer.setDebuggingEnabled(); // you probably want to comment this out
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
	public boolean canReceivePacket(SimpleSocketClient client, int bytes)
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
