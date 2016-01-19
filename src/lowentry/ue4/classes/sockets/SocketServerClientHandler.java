package lowentry.ue4.classes.sockets;


import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.HashMap;

import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroClient;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.events.PyroClientListener;


public class SocketServerClientHandler implements PyroClientListener
{
	protected static enum ReceivingStage
	{
		RECEIVE_TYPE, RECEIVE_FUNCTION_CALL_ID, RECEIVE_PACKET_SIZE, RECEIVE_PACKET
	};
	
	
	protected final SocketServerListener			socketListener;
	protected final SocketServer					socketServer;
	protected final SocketClient					socketClient;
	
	protected final HashMap<Integer,LatentResponse>	latentResponses			= new HashMap<Integer,LatentResponse>();
	
	public boolean									stopReceivingAnything	= false;
	
	public ReceivingStage							receivingStage			= ReceivingStage.RECEIVE_TYPE;
	public byte										receivingType			= 0;
	public int										receivingFunctionCallId	= 0;
	public int										receivingPacketSize		= 0;
	public byte[]									receivingPacket			= null;
	public int										receivingPacketPosition	= 0;
	
	public ByteBuffer								receivedIntegerBuffer	= ByteBuffer.allocate(4);
	
	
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
		hasDisconnected();
	}
	@Override
	public void disconnectedClient(final PyroClient client)
	{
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
		
		{// canceling all latent function calls >>
			LatentResponse[] latentResponsesArray = null;
			synchronized(latentResponses)
			{
				if(latentResponses.size() > 0)
				{
					latentResponsesArray = new LatentResponse[latentResponses.size()];
					latentResponsesArray = latentResponses.values().toArray(latentResponsesArray);
					latentResponses.clear();
				}
			}
			if(latentResponsesArray != null)
			{
				for(LatentResponse response : latentResponsesArray)
				{
					response.canceledByDisconnecting();
				}
			}
		}// canceling all latent function calls <<
		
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
						
						if(receivingType == SocketMessageType.MESSAGE)
						{
							receivingStage = ReceivingStage.RECEIVE_PACKET_SIZE;
						}
						else if(receivingType == SocketMessageType.FUNCTION_CALL)
						{
							receivingStage = ReceivingStage.RECEIVE_FUNCTION_CALL_ID;
						}
						else if(receivingType == SocketMessageType.LATENT_FUNCTION_CALL)
						{
							receivingStage = ReceivingStage.RECEIVE_FUNCTION_CALL_ID;
						}
						else if(receivingType == SocketMessageType.LATENT_FUNCTION_CALL_CANCELED)
						{
							receivingStage = ReceivingStage.RECEIVE_FUNCTION_CALL_ID;
						}
						else if(receivingType == SocketMessageType.CONNECTION_VALIDATION)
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
						{// cancel latent response >>
							LatentResponse response;
							synchronized(latentResponses)
							{
								response = latentResponses.remove(receivingFunctionCallId);
							}
							if(response != null)
							{
								response.canceledByClient();
							}
						}// cancel latent response <<
						
						receivingStage = ReceivingStage.RECEIVE_TYPE;
					}
					else if(receivingType == SocketMessageType.CONNECTION_VALIDATION)
					{
						socketClient.sendConnectionValidationResponse(receivingFunctionCallId);
						socketListener.receivedConnectionValidation(socketServer, socketClient);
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
						boolean startReceiving = false;
						if(receivingType == SocketMessageType.MESSAGE)
						{
							startReceiving = socketListener.startReceivingMessage(socketServer, socketClient, receivingPacketSize);
						}
						else if(receivingType == SocketMessageType.FUNCTION_CALL)
						{
							startReceiving = socketListener.startReceivingFunctionCall(socketServer, socketClient, receivingPacketSize);
						}
						else if(receivingType == SocketMessageType.LATENT_FUNCTION_CALL)
						{
							startReceiving = socketListener.startReceivingLatentFunctionCall(socketServer, socketClient, receivingPacketSize);
						}
						if(!startReceiving) // received invalid type or it got declined
						{
							disconnect();
							return;
						}
						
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
							socketListener.receivedMessage(socketServer, socketClient, receivingPacket);
						}
						else if(receivingType == SocketMessageType.FUNCTION_CALL)
						{
							byte[] returnBytes = socketListener.receivedFunctionCall(socketServer, socketClient, receivingPacket);
							socketClient.sendFunctionCallResponse(receivingFunctionCallId, returnBytes);
						}
						else if(receivingType == SocketMessageType.LATENT_FUNCTION_CALL)
						{
							socketListener.receivedLatentFunctionCall(socketServer, socketClient, receivingPacket, new LatentResponse(latentResponses, socketClient, receivingFunctionCallId));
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
};
