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
	protected final PyroSelector			selector;
	protected final PyroServer				server;
	
	protected final SocketServerListener	socketListener;
	
	
	public SocketServer(int port, SocketServerListener listener) throws IOException
	{
		this.socketListener = listener;
		selector = new PyroSelector();
		server = selector.listen(port);
		setupListeners();
	}
	
	public SocketServer(String host, int port, SocketServerListener listener) throws IOException
	{
		this.socketListener = listener;
		selector = new PyroSelector();
		server = selector.listen(new InetSocketAddress(host, port));
		setupListeners();
	}
	
	public SocketServer(InetSocketAddress end, SocketServerListener listener) throws IOException
	{
		this.socketListener = listener;
		selector = new PyroSelector();
		server = selector.listen(end);
		setupListeners();
	}
	
	public SocketServer(InetSocketAddress end, int backlog, SocketServerListener listener) throws IOException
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
				final SocketServer socketServer = SocketServer.this;
				final SocketClient socketClient = new SocketClient(socketServer, client);
				final PyroClientListener listener = new PyroClientListener()
				{
					protected boolean		isReceivingPacket		= false;
					protected ByteBuffer	receivedPacketSizeBytes	= ByteBuffer.allocate(4);
					protected int			receivingPacketSize		= 0;
					protected ByteBuffer	receivingPacket			= null;
					protected boolean		stopReceivingAnything	= false;
					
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
						socketListener.clientDisconnected(socketServer, socketClient);
					}
					
					@Override
					public void disconnectedClient(final PyroClient client)
					{
						socketListener.clientDisconnected(socketServer, socketClient);
					}
					
					@Override
					public void sentData(final PyroClient client, final int bytes)
					{
					}
					
					public void disconect(final PyroClient client)
					{
						stopReceivingAnything = true;
						receivedPacketSizeBytes = null;
						receivingPacket = null;
						socketClient.disconnect();
					}
					
					@Override
					public void receivedData(final PyroClient client, final ByteBuffer data)
					{
						if(stopReceivingAnything)
						{
							return;
						}
						while(true)
						{
							{// get packet size >>
								if(!isReceivingPacket)
								{
									if(receivedPacketSizeBytes.position() > 0)
									{
										for(int i = receivedPacketSizeBytes.position(); i < 4; i++)
										{
											if(!data.hasRemaining())
											{
												break;
											}
											receivedPacketSizeBytes.put(data.get());
										}
										if(receivedPacketSizeBytes.position() < 4)
										{
											// not enough bytes to get the packet size integer
											return;
										}
										receivedPacketSizeBytes.flip();
										receivingPacketSize = receivedPacketSizeBytes.getInt();
										receivedPacketSizeBytes.clear();
									}
									else if(data.remaining() < 4)
									{
										// not enough bytes to get the packet size integer
										receivedPacketSizeBytes.put(data);
										return;
									}
									else
									{
										receivingPacketSize = data.getInt();
									}
									
									if(receivingPacketSize < 0)
									{
										// received invalid packet size integer, disconnect
										disconect(client);
										return;
									}
									else if(receivingPacketSize == 0)
									{
										// empty packet, skip
										continue;
									}
									else
									{
										boolean startReceiving = socketListener.startReceiving(socketServer, socketClient, receivingPacketSize);
										if(!startReceiving)
										{
											disconect(client);
											return;
										}
										
										if((receivingPacket == null) || (receivingPacket.capacity() < receivingPacketSize))
										{
											receivingPacket = ByteBuffer.allocate(receivingPacketSize);
										}
										else
										{
											receivingPacket.clear();
										}
										isReceivingPacket = true;
									}
								}
							}// get packet size <<
							
							{// receiving packet >>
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
									socketListener.received(socketServer, socketClient, bytes);
									isReceivingPacket = false;
								}
								
								if(!data.hasRemaining())
								{
									return;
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
	 * Returns the amount of connected client.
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
