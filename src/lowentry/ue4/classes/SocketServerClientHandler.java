package lowentry.ue4.classes;


import java.io.IOException;
import java.nio.ByteBuffer;

import jawnae.pyronet.PyroClient;
import jawnae.pyronet.events.PyroClientListener;
import lowentry.ue4.classes.SocketServer.ReceivingStage;


public class SocketServerClientHandler implements PyroClientListener
{
	protected final SocketServerListener	socketListener;
	protected final SocketServer			socketServer;
	protected final SocketClient			socketClient;
	
	
	public boolean							stopReceivingAnything	= false;
	
	public ReceivingStage					receivingStage			= ReceivingStage.RECEIVE_TYPE;
	public byte								receivingType			= 0;
	public int								receivingFunctionCallId	= 0;
	public int								receivingPacketSize		= 0;
	public ByteBuffer						receivingPacket			= null;
	
	public ByteBuffer						receivedIntegerBuffer	= ByteBuffer.allocate(4);
	
	
	public SocketServerClientHandler(SocketServerListener socketListener, SocketServer socketServer, SocketClient socketClient)
	{
		this.socketListener = socketListener;
		this.socketServer = socketServer;
		this.socketClient = socketClient;
	}
	
	
	@Override
	public void unconnectableClient(final PyroClient client)
	{
	}
	
	@Override
	public void connectedClient(final PyroClient client)
	{
		synchronized(socketServer.clients)
		{
			socketServer.clients.add(socketClient);
		}
		socketListener.clientConnected(socketServer, socketClient);
	}
	
	@Override
	public void droppedClient(final PyroClient client, final IOException cause)
	{
		synchronized(socketServer.clients)
		{
			socketServer.clients.remove(socketClient);
		}
		stopReceivingAnything = true;
		receivedIntegerBuffer = null;
		receivingPacket = null;
		receivingStage = ReceivingStage.RECEIVE_TYPE;
		socketListener.clientDisconnected(socketServer, socketClient);
	}
	
	@Override
	public void disconnectedClient(final PyroClient client)
	{
		synchronized(socketServer.clients)
		{
			socketServer.clients.remove(socketClient);
		}
		stopReceivingAnything = true;
		receivedIntegerBuffer = null;
		receivingPacket = null;
		receivingStage = ReceivingStage.RECEIVE_TYPE;
		socketListener.clientDisconnected(socketServer, socketClient);
	}
	
	@Override
	public void sentData(final PyroClient client, final int bytes)
	{
	}
	
	public void disconnect()
	{
		stopReceivingAnything = true;
		receivedIntegerBuffer = null;
		receivingPacket = null;
		receivingStage = ReceivingStage.RECEIVE_TYPE;
		socketClient.disconnect();
	}
	
	protected boolean receiveInteger(final ByteBuffer data)
	{
		if(receivedIntegerBuffer.position() > 0)
		{
			for(int i = receivedIntegerBuffer.position(); i < 4; i++)
			{
				if(!data.hasRemaining())
				{
					break;
				}
				receivedIntegerBuffer.put(data.get());
			}
			if(receivedIntegerBuffer.position() < 4)
			{
				// not enough bytes to get an integer
				return false;
			}
			receivedIntegerBuffer.flip();
			return true;
		}
		else if(data.remaining() < 4)
		{
			// not enough bytes to get an integer
			receivedIntegerBuffer.put(data);
			return false;
		}
		else
		{
			receivedIntegerBuffer.putInt(data.getInt());
			receivedIntegerBuffer.flip();
			return true;
		}
	}
	protected int getReceivedInteger()
	{
		int integer = receivedIntegerBuffer.getInt();
		receivedIntegerBuffer.clear();
		return integer;
	}
	
	@Override
	public void receivedData(final PyroClient client, final ByteBuffer data)
	{
		if(stopReceivingAnything)
		{
			return;
		}
		while(data.hasRemaining())
		{
			{// get type >>
				if(receivingStage == ReceivingStage.RECEIVE_TYPE)
				{
					if(data.remaining() >= 1)
					{
						receivingType = data.get();
						
						if(receivingType == (byte) 1) // message
						{
							receivingStage = ReceivingStage.RECEIVE_PACKET_SIZE;
						}
						else if(receivingType == (byte) 2) // function call
						{
							receivingStage = ReceivingStage.RECEIVE_FUNCTION_CALL_ID;
						}
						else
						{
							// received invalid type
							disconnect();
							return;
						}
					}
					else
					{
						// not enough bytes to get the type byte
						return;
					}
				}
			}// get type <<
			
			{// get function call id >>
				if(receivingStage == ReceivingStage.RECEIVE_FUNCTION_CALL_ID)
				{
					if(!receiveInteger(data))
					{
						return;
					}
					receivingFunctionCallId = getReceivedInteger();
					
					receivingStage = ReceivingStage.RECEIVE_PACKET_SIZE;
				}
			}// get function call id <<
			
			{// get packet size >>
				if(receivingStage == ReceivingStage.RECEIVE_PACKET_SIZE)
				{
					if(!receiveInteger(data))
					{
						return;
					}
					receivingPacketSize = getReceivedInteger();
					
					if(receivingPacketSize < 0)
					{
						// received invalid packet size integer, disconnect
						disconnect();
						return;
					}
					else
					{
						boolean startReceiving = false;
						if(receivingType == (byte) 1) // message
						{
							startReceiving = socketListener.startReceivingMessage(socketServer, socketClient, receivingPacketSize);
						}
						else if(receivingType == (byte) 2) // function call
						{
							startReceiving = socketListener.startReceivingFunctionCall(socketServer, socketClient, receivingPacketSize);
						}
						if(!startReceiving) // received invalid type or it got declined
						{
							disconnect();
							return;
						}
						
						receivingPacket = ByteBuffer.allocate(receivingPacketSize);
						receivingStage = ReceivingStage.RECEIVE_PACKET;
					}
				}
			}// get packet size <<
			
			{// receiving packet >>
				if(receivingStage == ReceivingStage.RECEIVE_PACKET)
				{
					int packetBytesRemaining = receivingPacketSize - receivingPacket.position();
					if(data.remaining() <= packetBytesRemaining)
					{
						receivingPacket.put(data);
					}
					else
					{
						while(receivingPacket.position() < receivingPacketSize) // packetBytesRemaining > 0
						{
							receivingPacket.put(data.get());
						}
					}
					
					if(receivingPacket.position() >= receivingPacketSize) // packetBytesRemaining <= 0
					{
						byte[] bytes = new byte[receivingPacket.position()];
						receivingPacket.flip();
						receivingPacket.get(bytes);
						
						if(receivingType == (byte) 1) // message
						{
							socketListener.receivedMessage(socketServer, socketClient, bytes);
						}
						else if(receivingType == (byte) 2) // function call
						{
							byte[] returnBytes = socketListener.receivedFunctionCall(socketServer, socketClient, bytes);
							socketClient.sendFunctionCallResponse(receivingFunctionCallId, returnBytes);
						}
						else
						{
							// received invalid type
							disconnect();
							return;
						}
						
						receivingStage = ReceivingStage.RECEIVE_TYPE;
						receivingPacket = null;
					}
				}
			}// receiving packet <<
		}
	}
};
