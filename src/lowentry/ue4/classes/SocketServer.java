package lowentry.ue4.classes;


import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

import jawnae.pyronet.PyroClient;
import jawnae.pyronet.PyroSelector;
import jawnae.pyronet.PyroServer;
import jawnae.pyronet.events.PyroClientListener;
import jawnae.pyronet.events.PyroServerListener;


public class SocketServer implements Iterable<SocketClient>
{
	public enum ReceivingStage
	{
		RECEIVE_TYPE, RECEIVE_FUNCTION_CALL_ID, RECEIVE_PACKET_SIZE, RECEIVE_PACKET
	};
	
	
	protected final PyroSelector			selector;
	protected final PyroServer				server;
	
	protected final SocketServerListener	socketListener;
	
	
	public SocketServer(int port, SocketServerListener listener) throws Throwable
	{
		this.socketListener = listener;
		selector = new PyroSelector();
		server = selector.listen(port);
		setupListeners();
	}
	
	public SocketServer(String host, int port, SocketServerListener listener) throws Throwable
	{
		this.socketListener = listener;
		selector = new PyroSelector();
		server = selector.listen(new InetSocketAddress(host, port));
		setupListeners();
	}
	
	public SocketServer(InetSocketAddress end, SocketServerListener listener) throws Throwable
	{
		this.socketListener = listener;
		selector = new PyroSelector();
		server = selector.listen(end);
		setupListeners();
	}
	
	public SocketServer(InetSocketAddress end, int backlog, SocketServerListener listener) throws Throwable
	{
		this.socketListener = listener;
		selector = new PyroSelector();
		server = selector.listen(end, backlog);
		setupListeners();
	}
	
	
	protected void setupListeners()
	{
		server.addListener(new PyroServerListener()
		{
			@Override
			public void acceptedClient(final PyroClient client)
			{
				try
				{
					client.setKeepAlive(false);
					client.setLinger(false, 0);
				}
				catch(Throwable e)
				{
				}
				
				final SocketServer socketServer = SocketServer.this;
				final SocketClient socketClient = new SocketClient(socketServer, client);
				final PyroClientListener listener = new PyroClientListener()
				{
					protected boolean			stopReceivingAnything	= false;
					
					protected ReceivingStage	receivingStage			= ReceivingStage.RECEIVE_TYPE;
					protected byte				receivingType			= 0;
					protected int				receivingFunctionCallId	= 0;
					protected int				receivingPacketSize		= 0;
					protected ByteBuffer		receivingPacket			= null;
					
					protected ByteBuffer		receivedIntegerBuffer	= ByteBuffer.allocate(4);
					
					@Override
					public void unconnectableClient(final PyroClient client)
					{
					}
					
					@Override
					public void connectedClient(final PyroClient client)
					{
						socketListener.clientConnected(socketServer, socketClient);
					}
					
					@Override
					public void droppedClient(final PyroClient client, final IOException cause)
					{
						stopReceivingAnything = true;
						receivedIntegerBuffer = null;
						receivingPacket = null;
						receivingStage = ReceivingStage.RECEIVE_TYPE;
						socketListener.clientDisconnected(socketServer, socketClient);
					}
					
					@Override
					public void disconnectedClient(final PyroClient client)
					{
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
				client.addListener(listener);
				listener.connectedClient(client);
			}
		});
	}

	
	/**
	 * Executes pending tasks.
	 */
	public void listen()
	{
		selector.select(100);
	}
	
	/**
	 * Executes pending tasks.
	 */
	public void listen(long eventTimeout)
	{
		selector.select(eventTimeout);
	}
	
	
	/**
	 * Closes the server socket. This will only prevent new connections from being made, the existing connections will stay open.
	 */
	public void close()
	{
		selector.scheduleTask(new Runnable()
		{
			@Override
			public void run()
			{
				try
				{
					server.close();
				}
				catch(IOException e)
				{
				}
			}
		});
	}
	
	/**
	 * Closes the server socket. Calls {@link SocketClient#disconnect()} on every open connection.
	 */
	public void terminate()
	{
		selector.scheduleTask(new Runnable()
		{
			@Override
			public void run()
			{
				try
				{
					server.close();
				}
				catch(IOException e)
				{
				}
				
				for(PyroClient client : server)
				{
					client.shutdown();
				}
			}
		});
	}
	
	/**
	 * Closes the server socket. Calls {@link SocketClient#disconnectImmediately()} on every open connection.
	 */
	public void terminateImmediately()
	{
		selector.scheduleTask(new Runnable()
		{
			@Override
			public void run()
			{
				try
				{
					server.close();
				}
				catch(IOException e)
				{
				}
				
				for(PyroClient client : server)
				{
					client.dropConnection();
				}
			}
		});
	}
	
	
	/**
	 * Returns an iterator to access all connected clients of this server.
	 */
	@Override
	public Iterator<SocketClient> iterator()
	{
		selector.checkThread();
		
		List<SocketClient> copy = new ArrayList<SocketClient>();
		for(PyroClient client : server)
		{
			copy.add(new SocketClient(this, client));
		}
		return copy.iterator();
	}
	
	/**
	 * Returns an iterator to access all connected clients of this server.
	 */
	public Iterator<PyroClient> getClientIterator()
	{
		return server.iterator();
	}
	
	/**
	 * Performs the given action for each element of the {@code Iterable} until all elements have been processed or the action throws an
	 * exception. Unless otherwise specified by the implementing class,
	 * actions are performed in the order of iteration (if an iteration order
	 * is specified). Exceptions thrown by the action are relayed to the
	 * caller.
	 */
	public void forEachClient(Consumer<? super SocketClient> action)
	{
		forEach(action);
	}
	
	/**
	 * Returns the amount of connected clients.
	 */
	public int getClientCount()
	{
		int i = 0;
		for(@SuppressWarnings("unused") PyroClient client : server)
		{
			i++;
		}
		return i;
	}
	
	
	public PyroSelector getPyroSelector()
	{
		return selector;
	}
	
	public PyroServer getPyroServer()
	{
		return server;
	}
	
	
	@Override
	public int hashCode()
	{
		return server.hashCode();
	}
	
	@Override
	public String toString()
	{
		return server.toString();
	}
}
