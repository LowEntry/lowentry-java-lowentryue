package lowentry.ue4.classes.sockets;


import java.io.IOException;
import java.nio.ByteBuffer;

import lowentry.ue4.library.LowEntry;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroClient;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.events.PyroClientListener;


public class SimpleSocketServerClientHandler implements PyroClientListener
{
	protected final SimpleSocketServerListener socketListener;
	protected final SimpleSocketServer         socketServer;
	protected final SimpleSocketClient         socketClient;
	
	protected boolean                          stopReceivingAnything   = false;
	
	protected byte[]                           receivingPacket         = null;
	protected int                              receivingPacketPosition = 0;
	
	protected ByteBuffer                       receivedIntegerBuffer   = ByteBuffer.allocate(4);
	
	
	public SimpleSocketServerClientHandler(SimpleSocketServerListener socketListener, SimpleSocketServer socketServer, SimpleSocketClient socketClient)
	{
		this.socketListener = socketListener;
		this.socketServer = socketServer;
		this.socketClient = socketClient;
	}
	
	
	@Override
	public void unconnectableClient(final PyroClient client)
	{
		if(SimpleSocketServer.IS_DEBUGGING)
		{
			SimpleSocketServer.DEBUGGING_PRINTSTREAM.println("[DEBUG] Client was unconnectable");
		}
	}
	
	@Override
	public void connectedClient(final PyroClient client)
	{
		if(SimpleSocketServer.IS_DEBUGGING)
		{
			SimpleSocketServer.DEBUGGING_PRINTSTREAM.println("[DEBUG] Client has connected");
		}
		synchronized(socketServer.clients)
		{
			socketServer.clients.add(socketClient);
		}
		socketListener.clientConnected(socketServer, socketClient);
	}
	
	@Override
	public void droppedClient(final PyroClient client, final IOException cause)
	{
		if(SimpleSocketServer.IS_DEBUGGING)
		{
			SimpleSocketServer.DEBUGGING_PRINTSTREAM.println("[DEBUG] Client was dropped:");
			SimpleSocketServer.DEBUGGING_PRINTSTREAM.println(LowEntry.getStackTrace(cause));
		}
		hasDisconnected();
	}
	@Override
	public void disconnectedClient(final PyroClient client)
	{
		if(SimpleSocketServer.IS_DEBUGGING)
		{
			SimpleSocketServer.DEBUGGING_PRINTSTREAM.println("[DEBUG] Client was disconnected");
		}
		hasDisconnected();
	}
	public void hasDisconnected()
	{
		synchronized(socketServer.clients)
		{
			socketServer.clients.remove(socketClient);
		}
		
		stopReceivingAnything = true;
		receivingPacket = null;
		receivedIntegerBuffer = null;
		
		socketListener.clientDisconnected(socketServer, socketClient);
	}
	
	@Override
	public void sentData(final PyroClient client, final int bytes)
	{
	}
	
	public void disconnect()
	{
		stopReceivingAnything = true;
		receivingPacket = null;
		receivedIntegerBuffer = null;
		socketClient.disconnect();
	}
	
	@Override
	public void receivedData(final PyroClient client, final ByteBuffer data)
	{
		if(stopReceivingAnything)
		{
			return;
		}

		//SimpleSocketServer.DEBUGGING_PRINTSTREAM.println("[DEBUG] Declined a client packet, packet size: " + receivingPacketSize + " bytes");
		while(data.hasRemaining())
		{
			while(data.hasRemaining())
			{
				if(receivingPacket == null)
				{
					while(data.hasRemaining() && (receivedIntegerBuffer.position() < 4))
					{
						receivedIntegerBuffer.put(data.get());
					}
					if(receivedIntegerBuffer.position() < 4)
					{
						// not enough bytes to get the integer
						return;
					}
					receivedIntegerBuffer.flip();
					byte b1 = receivedIntegerBuffer.get();
					byte b2 = receivedIntegerBuffer.get();
					byte b3 = receivedIntegerBuffer.get();
					byte b4 = receivedIntegerBuffer.get();
					receivedIntegerBuffer.clear();
					int receivingPacketSize = ((b1 & 0xFF) << 24) | ((b2 & 0xFF) << 16) | ((b3 & 0xFF) << 8) | (b4 & 0xFF);
					
					if(!socketListener.startReceivingPacket(socketServer, socketClient, receivingPacketSize))
					{
						// it got declined
						if(SimpleSocketServer.IS_DEBUGGING)
						{
							SimpleSocketServer.DEBUGGING_PRINTSTREAM.println("[DEBUG] Declined a client packet, packet size: " + receivingPacketSize + " bytes");
						}
						disconnect();
						return;
					}
					receivingPacket = new byte[receivingPacketSize];
				}
				else
				{
					int packetBytesRemaining = receivingPacket.length - receivingPacketPosition;
					int length = data.remaining();
					if(length <= packetBytesRemaining)
					{
						data.get(receivingPacket, receivingPacketPosition, length);
						receivingPacketPosition += length;
					}
					else
					{
						data.get(receivingPacket, receivingPacketPosition, packetBytesRemaining);
						receivingPacketPosition += packetBytesRemaining;
					}
					
					if(receivingPacketPosition >= receivingPacket.length) // packetBytesRemaining <= 0
					{
						socketListener.receivedPacket(socketServer, socketClient, receivingPacket);
						receivingPacket = null;
						receivingPacketPosition = 0;
					}
				}
			}
		}
	}
}
