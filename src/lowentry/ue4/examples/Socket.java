package lowentry.ue4.examples;


import lowentry.ue4.classes.SocketClient;
import lowentry.ue4.classes.SocketServer;
import lowentry.ue4.classes.SocketServerListener;
import lowentry.ue4.library.LowEntry;


public class Socket
{
	public static void main(final String[] args) throws Exception
	{
		SocketServerListener listener = new SocketServerListener()
		{
			@Override
			public void clientConnected(final SocketServer server, final SocketClient client)
			{
				// this function is called when a client connects
				System.out.println("ClientConnected: " + client);
				client.send(LowEntry.stringToBytesUtf8("hello newly connected client!"));
			}
			
			@Override
			public void clientDisconnected(final SocketServer server, final SocketClient client)
			{
				// this function is called after a client disconnects
				System.out.println("ClientDisconnected: " + client);
			}
			
			@Override
			public boolean startReceiving(final SocketServer server, final SocketClient client, final int bytes)
			{
				// this function is called when you start receiving a packet
				// return true to start receiving the packet, return false to disconnect the client
				return (bytes <= (100 * 1024)); // this will only allow packets of 100KB and less
			}
			
			@Override
			public void received(final SocketServer server, final SocketClient client, final byte[] bytes)
			{
				// this function is called when you have received a packet
				System.out.println("Received: \"" + LowEntry.bytesToStringUtf8(bytes) + "\"");
			}
		};
		
		SocketServer server = new SocketServer("localhost", 7780, listener); // remove "localhost" (so it becomes new SocketServer(7780, listener)) if you want to accept external connections
		System.out.println("Listening: " + server);
		
		while(true)
		{
			server.listen();
		}
	}
}
