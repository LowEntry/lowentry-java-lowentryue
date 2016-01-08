package lowentry.ue4.classes.sockets;


import java.io.IOException;
import java.nio.ByteBuffer;

import lowentry.ue4.classes.sockets.SocketConnection.InternalFunctionCall;
import lowentry.ue4.classes.sockets.SocketConnection.InternalLatentFunctionCall;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroClient;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.events.PyroClientListener;


public class SocketConnectionHandler implements PyroClientListener
{
	protected static enum ConnectingStage
	{
		WAITING, UNCONNECTABLE, CONNECTED
	};
	
	protected static enum ReceivingStage
	{
		RECEIVE_TYPE, RECEIVE_FUNCTION_CALL_ID, RECEIVE_PACKET_SIZE, RECEIVE_PACKET
	};
	
	
	protected final SocketConnectionListener	socketListener;
	protected final SocketConnection			connection;
	
	public ConnectingStage						connectingStage					= ConnectingStage.WAITING;
	
	
	protected boolean							socketListenerCalledConnected	= false;
	
	
	protected boolean							stopReceivingAnything			= false;
	
	protected ReceivingStage					receivingStage					= ReceivingStage.RECEIVE_TYPE;
	protected byte								receivingType					= 0;
	protected int								receivingFunctionCallId			= 0;
	protected int								receivingPacketSize				= 0;
	public byte[]								receivingPacket					= null;
	public int									receivingPacketPosition			= 0;
	
	protected ByteBuffer						receivedIntegerBuffer			= ByteBuffer.allocate(4);
	
	
	public SocketConnectionHandler(SocketConnectionListener socketListener, SocketConnection connection)
	{
		this.socketListener = socketListener;
		this.connection = connection;
	}
	
	
	@Override
	public void unconnectableClient(final PyroClient client)
	{
		if(connectingStage == ConnectingStage.WAITING)
		{
			connectingStage = ConnectingStage.UNCONNECTABLE;
		}
	}
	
	@Override
	public void connectedClient(final PyroClient client)
	{
		if(connectingStage == ConnectingStage.WAITING)
		{
			connectingStage = ConnectingStage.CONNECTED;
		}
		
		if(!socketListenerCalledConnected)
		{
			socketListenerCalledConnected = true;
			socketListener.connected(connection);
		}
	}
	
	@Override
	public void droppedClient(final PyroClient client, final IOException cause)
	{
		stopReceivingAnything = true;
		receivingPacket = null;
		receivedIntegerBuffer = null;
		if(socketListenerCalledConnected)
		{
			socketListener.disconnected(connection);
		}
		connection.failAllFunctionCalls();
	}
	
	@Override
	public void disconnectedClient(final PyroClient client)
	{
		stopReceivingAnything = true;
		receivingPacket = null;
		receivedIntegerBuffer = null;
		if(socketListenerCalledConnected)
		{
			socketListener.disconnected(connection);
		}
		connection.failAllFunctionCalls();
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
		connection.disconnect();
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
				// not enough bytes to get the an integer
				return false;
			}
			receivedIntegerBuffer.flip();
			return true;
		}
		else if(data.remaining() < 4)
		{
			// not enough bytes to get the an integer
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
						
						if(receivingType == SocketMessageType.MESSAGE)
						{
							receivingStage = ReceivingStage.RECEIVE_PACKET_SIZE;
						}
						else if(receivingType == SocketMessageType.FUNCTION_CALL_RESPONSE)
						{
							receivingStage = ReceivingStage.RECEIVE_FUNCTION_CALL_ID;
						}
						else if(receivingType == SocketMessageType.LATENT_FUNCTION_CALL_RESPONSE)
						{
							receivingStage = ReceivingStage.RECEIVE_FUNCTION_CALL_ID;
						}
						else if(receivingType == SocketMessageType.LATENT_FUNCTION_CALL_CANCELED)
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
					
					if(receivingType == SocketMessageType.LATENT_FUNCTION_CALL_CANCELED)
					{
						InternalLatentFunctionCall functionCall = null;
						synchronized(connection.latentFunctionCalls)
						{
							functionCall = connection.latentFunctionCalls.remove(receivingFunctionCallId);
						}
						if(functionCall != null)
						{
							if(functionCall.latentAction != null)
							{
								functionCall.latentAction.canceledByServer();
							}
							if(functionCall.listener != null)
							{
								connection.canceledLatentFunctionCall(functionCall.listener);
							}
						}
						
						receivingStage = ReceivingStage.RECEIVE_TYPE;
					}
					else
					{
						receivingStage = ReceivingStage.RECEIVE_PACKET_SIZE;
					}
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
						receivingPacket = new byte[receivingPacketSize];
						receivingStage = ReceivingStage.RECEIVE_PACKET;
					}
				}
			}// get packet size <<
			
			{// receiving packet >>
				if(receivingStage == ReceivingStage.RECEIVE_PACKET)
				{
					int packetBytesRemaining = receivingPacketSize - receivingPacketPosition;
					if(data.remaining() <= packetBytesRemaining)
					{
						int length = data.remaining();
						data.get(receivingPacket, receivingPacketPosition, length);
						receivingPacketPosition += length;
					}
					else
					{
						int length = packetBytesRemaining;
						data.get(receivingPacket, receivingPacketPosition, length);
						receivingPacketPosition += length;
					}
					
					if(receivingPacketPosition >= receivingPacketSize) // packetBytesRemaining <= 0
					{
						if(receivingType == SocketMessageType.MESSAGE)
						{
							socketListener.receivedMessage(connection, receivingPacket);
						}
						else if(receivingType == SocketMessageType.FUNCTION_CALL_RESPONSE)
						{
							InternalFunctionCall functionCall = null;
							synchronized(connection.functionCalls)
							{
								functionCall = connection.functionCalls.remove(receivingFunctionCallId);
							}
							if((functionCall != null) && (functionCall.listener != null))
							{
								connection.receivedResponseFunctionCall(functionCall.listener, receivingPacket);
							}
						}
						else if(receivingType == SocketMessageType.LATENT_FUNCTION_CALL_RESPONSE)
						{
							InternalLatentFunctionCall functionCall = null;
							synchronized(connection.latentFunctionCalls)
							{
								functionCall = connection.latentFunctionCalls.remove(receivingFunctionCallId);
							}
							if(functionCall != null)
							{
								if(functionCall.latentAction != null)
								{
									functionCall.latentAction.done();
								}
								if(functionCall.listener != null)
								{
									connection.receivedResponseLatentFunctionCall(functionCall.listener, receivingPacket);
								}
							}
						}
						else
						{
							// received invalid type
							disconnect();
							return;
						}
						
						receivingStage = ReceivingStage.RECEIVE_TYPE;
						receivingPacket = null;
						receivingPacketPosition = 0;
					}
				}
			}// receiving packet <<
		}
	}
}
