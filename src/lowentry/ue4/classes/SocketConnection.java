package lowentry.ue4.classes;


import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.Map.Entry;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import jawnae.pyronet.PyroClient;
import jawnae.pyronet.PyroException;
import jawnae.pyronet.PyroSelector;
import jawnae.pyronet.events.PyroClientListener;


public class SocketConnection
{
	protected enum ReceivingStage
	{
		RECEIVE_TYPE, RECEIVE_FUNCTION_CALL_ID, RECEIVE_PACKET_SIZE, RECEIVE_PACKET
	};
	
	
	protected static class FunctionCall
	{
		FunctionCallListener	listener;
		long					timeoutTime;
	};
	
	public static interface FunctionCallListener
	{
		public void receivedResponse(final SocketConnection connection, final byte[] bytes);
		public void failed(final SocketConnection connection);
	};
	
	
	protected final PyroSelector					selector;
	protected final InetSocketAddress				address;
	protected final SocketConnectionListener		socketListener;
	
	protected PyroClient							connection;
	protected final AtomicReference<Object>			attachment						= new AtomicReference<Object>();
	protected final AtomicBoolean					isDisconnecting					= new AtomicBoolean(false);
	
	protected int									nextFunctionCallId				= 0;
	protected final HashMap<Integer,FunctionCall>	functionCalls					= new HashMap<Integer,SocketConnection.FunctionCall>();
	
	protected final AtomicLong						time							= new AtomicLong(System.nanoTime() / 1000000);
	protected long									lastFunctionCallTimeoutCheck	= time.get();
	
	
	public SocketConnection(String host, int port, SocketConnectionListener listener)
	{
		this.socketListener = listener;
		selector = new PyroSelector();
		address = new InetSocketAddress(host, port);
	}
	
	public SocketConnection(InetSocketAddress end, SocketConnectionListener listener)
	{
		this.socketListener = listener;
		selector = new PyroSelector();
		address = end;
	}
	
	
	/**
	 * Tries to connect, returns true if the connection was successful.<br>
	 * <br>
	 * <b>WARNING:</b> Only call this on the same thread this object was created in! Use {@link #execute(Runnable)} in case of doubt.<br>
	 */
	public boolean connect()
	{
		if(isConnected())
		{
			disconnect();
		}
		failAllFunctionCalls();
		try
		{
			isDisconnecting.set(false);
			connection = selector.connect(address);
			connection.setKeepAlive(true);
			connection.setLinger(false, 0);
			if(connection.isDisconnected())
			{
				disconnect();
				return false;
			}
		}
		catch(Throwable e)
		{
			return false;
		}
		setupListeners();
		listen();
		return true;
	}
	
	
	protected void setupListeners()
	{
		if(connection == null)
		{
			return;
		}
		final SocketConnection connection = SocketConnection.this;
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
				socketListener.connected(connection);
			}
			
			@Override
			public void droppedClient(final PyroClient client, final IOException cause)
			{
				stopReceivingAnything = true;
				receivedIntegerBuffer = null;
				receivingPacket = null;
				receivingStage = ReceivingStage.RECEIVE_TYPE;
				socketListener.disconnected(connection);
				failAllFunctionCalls();
			}
			
			@Override
			public void disconnectedClient(final PyroClient client)
			{
				stopReceivingAnything = true;
				receivedIntegerBuffer = null;
				receivingPacket = null;
				receivingStage = ReceivingStage.RECEIVE_TYPE;
				socketListener.disconnected(connection);
				failAllFunctionCalls();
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
								
								if(receivingType == (byte) 1) // message
								{
									receivingStage = ReceivingStage.RECEIVE_PACKET_SIZE;
								}
								else if(receivingType == (byte) 3) // function call response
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
									socketListener.receivedMessage(connection, bytes);
								}
								else if(receivingType == (byte) 3) // function call response
								{
									FunctionCall functionCall = null;
									synchronized(functionCalls)
									{
										functionCall = functionCalls.remove(receivingFunctionCallId);
									}
									if((functionCall != null) && (functionCall.listener != null))
									{
										functionCall.listener.receivedResponse(connection, bytes);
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
							}
						}
					}// receiving packet <<
				}
			}
		};
		connection.connection.addListener(listener);
	}
	
	
	/**
	 * Executes pending tasks.<br>
	 * <br>
	 * <b>WARNING:</b> Only call this on the same thread this object was created in! Use {@link #execute(Runnable)} in case of doubt.<br>
	 */
	public void listen()
	{
		updateTime();
		handleFunctionCallTimeouts();
		selector.select(100);
	}
	
	/**
	 * Executes pending tasks.<br>
	 * <br>
	 * <b>WARNING:</b> Only call this on the same thread this object was created in! Use {@link #execute(Runnable)} in case of doubt.<br>
	 */
	public void listen(long eventTimeout)
	{
		updateTime();
		handleFunctionCallTimeouts();
		selector.select(eventTimeout);
	}
	
	
	/**
	 * Takes care of the timeout functionality of the function calls.
	 */
	protected void updateTime()
	{
		time.set(System.nanoTime() / 1000000);
	}
	
	/**
	 * Returns a timestamp in milliseconds.<br>
	 * This value is updated by the {@link #listen()} and {@link #listen(long)} function.
	 */
	public long time()
	{
		return time.get();
	}
	
	
	/**
	 * Takes care of the timeout functionality of the function calls.
	 */
	protected void handleFunctionCallTimeouts()
	{
		long time = this.time.get();
		if(time < (lastFunctionCallTimeoutCheck + 1000))
		{
			return;
		}
		lastFunctionCallTimeoutCheck = time;
		
		LinkedList<FunctionCallListener> functionCallListeners = new LinkedList<FunctionCallListener>();
		synchronized(functionCalls)
		{
			for(Iterator<Entry<Integer,FunctionCall>> iterator = functionCalls.entrySet().iterator(); iterator.hasNext();)
			{
				Entry<Integer,FunctionCall> entry = iterator.next();
				FunctionCall functionCall = entry.getValue();
				if(time >= functionCall.timeoutTime)
				{
					iterator.remove();
					if(functionCall.listener != null)
					{
						functionCallListeners.add(functionCall.listener);
					}
				}
			}
		}
		for(FunctionCallListener listener : functionCallListeners)
		{
			listener.failed(this);
		}
	}
	
	
	/**
	 * Fails all remaining function calls.
	 */
	public void failAllFunctionCalls()
	{
		LinkedList<FunctionCallListener> functionCallListeners = new LinkedList<FunctionCallListener>();
		synchronized(functionCalls)
		{
			for(Iterator<Entry<Integer,FunctionCall>> iterator = functionCalls.entrySet().iterator(); iterator.hasNext();)
			{
				Entry<Integer,FunctionCall> entry = iterator.next();
				FunctionCall functionCall = entry.getValue();
				if(functionCall.listener != null)
				{
					functionCallListeners.add(functionCall.listener);
				}
			}
			functionCalls.clear();
		}
		for(FunctionCallListener listener : functionCallListeners)
		{
			listener.failed(this);
		}
	}
	
	
	/**
	 * Attach any object to the connection, for example to store session information.<br>
	 * Only one object can be attached at a time!
	 */
	public void setAttachment(Object attachment)
	{
		this.attachment.set(attachment);
	}
	
	/**
	 * Returns the previously attached object, or <code>null</code> if none is set.<br>
	 * Call this function like this:<br>
	 * <br>
	 * <code>YourClass object = connection.getAttachment();</code><br>
	 * <br>
	 * This will automatically take the type that the compiler thinks it has to be.<br>
	 * To control the type manually, call this function like this:<br>
	 * <br>
	 * <code>YourClass object = connection.&lt;YourClass&gt;getAttachment();</code>
	 */
	@SuppressWarnings("unchecked")
	public <T> T getAttachment()
	{
		return (T) this.attachment.get();
	}
	
	/**
	 * Returns true if the connection has an attachment.
	 */
	public boolean hasAttachment()
	{
		return (attachment.get() != null);
	}
	
	
	/**
	 * Returns the local socket address (host and port).
	 */
	public InetSocketAddress getLocalAddress()
	{
		if(connection == null)
		{
			return null;
		}
		return connection.getLocalAddress();
	}
	
	/**
	 * Returns the remove socket address (host and port).
	 */
	public InetSocketAddress getRemoteAddress()
	{
		if(connection == null)
		{
			return null;
		}
		return connection.getRemoteAddress();
	}
	
	
	/**
	 * Will enqueue the bytes to send them.
	 */
	public void sendMessage(final byte[] bytes)
	{
		if(selector.isNetworkThread())
		{
			sendMessageCode(bytes);
		}
		else
		{
			selector.scheduleTask(new Runnable()
			{
				@Override
				public void run()
				{
					sendMessageCode(bytes);
				}
			});
		}
	}
	protected void sendMessageCode(final byte[] bytes)
	{
		if(!isConnected())
		{
			return;
		}
		
		ByteBuffer metaBytes = ByteBuffer.allocate(5); // 1 + 4
		metaBytes.put((byte) 1);
		if(bytes == null)
		{
			metaBytes.putInt(0);
		}
		else
		{
			metaBytes.putInt(bytes.length);
		}
		metaBytes.flip();
		
		try
		{
			connection.write(metaBytes);
			if(bytes != null)
			{
				connection.write(ByteBuffer.wrap(bytes));
			}
		}
		catch(PyroException e)
		{
		}
	}
	
	/**
	 * Will enqueue the bytes to send them.
	 */
	public void sendFunctionCall(final byte[] bytes, final FunctionCallListener functionCallListener)
	{
		sendFunctionCall(30, bytes, functionCallListener);
	}
	
	/**
	 * Will enqueue the bytes to send them.<br>
	 * <br>
	 * Timeout is the timeout in seconds.
	 */
	public void sendFunctionCall(final float timeout, final byte[] bytes, final FunctionCallListener functionCallListener)
	{
		if(selector.isNetworkThread())
		{
			sendFunctionCallCode(bytes, timeout, functionCallListener);
		}
		else
		{
			selector.scheduleTask(new Runnable()
			{
				@Override
				public void run()
				{
					sendFunctionCallCode(bytes, timeout, functionCallListener);
				}
			});
		}
	}
	protected void sendFunctionCallCode(final byte[] bytes, final float timeout, final FunctionCallListener functionCallListener)
	{
		if(!isConnected())
		{
			return;
		}
		
		FunctionCall functionCall = new FunctionCall();
		functionCall.listener = functionCallListener;
		functionCall.timeoutTime = time.get() + (long) (timeout * 1000);
		
		int functionCallId = 0;
		
		{// reserve function call id >>
			synchronized(functionCalls)
			{
				while(true)
				{
					if(nextFunctionCallId >= Integer.MAX_VALUE)
					{
						nextFunctionCallId = 0;
					}
					nextFunctionCallId++;
					if(!functionCalls.containsKey(nextFunctionCallId))
					{
						functionCallId = nextFunctionCallId;
						functionCalls.put(functionCallId, functionCall);
						break;
					}
				}
			}
		}// reserve function call id <<
		
		ByteBuffer metaBytes = ByteBuffer.allocate(9); // 1 + 4 + 4
		metaBytes.put((byte) 2);
		metaBytes.putInt(functionCallId);
		if(bytes == null)
		{
			metaBytes.putInt(0);
		}
		else
		{
			metaBytes.putInt(bytes.length);
		}
		metaBytes.flip();
		
		try
		{
			connection.write(metaBytes);
			if(bytes != null)
			{
				connection.write(ByteBuffer.wrap(bytes));
			}
		}
		catch(PyroException e)
		{
		}
	}
	
	
	/**
	 * Gracefully shuts down the connection. The connection
	 * is closed after the last outbound bytes are sent.
	 * Enqueuing new bytes after shutdown will not do anything.
	 */
	public void disconnect()
	{
		isDisconnecting.set(true);
		if(selector.isNetworkThread())
		{
			if(!isConnected())
			{
				return;
			}
			
			connection.shutdown();
			connection = null;
		}
		else
		{
			selector.scheduleTask(new Runnable()
			{
				@Override
				public void run()
				{
					if(!isConnected())
					{
						return;
					}
					
					connection.shutdown();
					connection = null;
				}
			});
		}
	}
	
	/**
	 * Immediately drop the connection, regardless of any
	 * pending outbound bytes. Actual behavior depends on
	 * the socket linger settings.
	 */
	public void disconnectImmediately()
	{
		isDisconnecting.set(true);
		if(selector.isNetworkThread())
		{
			if(!isConnected())
			{
				return;
			}
			
			connection.dropConnection();
			connection = null;
		}
		else
		{
			selector.scheduleTask(new Runnable()
			{
				@Override
				public void run()
				{
					if(!isConnected())
					{
						return;
					}
					
					connection.dropConnection();
					connection = null;
				}
			});
		}
	}
	
	/**
	 * Returns true when the connection is open.<br>
	 * <br>
	 * <b>WARNING:</b> Only call this on the same thread this object was created in! Use {@link #execute(Runnable)} in case of doubt.<br>
	 */
	public boolean isConnected()
	{
		if(isDisconnecting.get())
		{
			return false;
		}
		return ((connection != null) && !connection.isDisconnected());
	}
	
	/**
	 * Returns true when disconnect() or disconnectImmediately() has been called.<br>
	 */
	public boolean isDisconnecting()
	{
		return isDisconnecting.get();
	}
	
	
	/**
	 * Returns the PyroNet object of this wrapper.
	 */
	public PyroClient pyro()
	{
		return connection;
	}
	
	/**
	 * Returns the selector.
	 */
	public PyroSelector selector()
	{
		return selector;
	}
	
	
	/**
	 * This function will execute the given runnable on the thread this object was created in.
	 */
	public void execute(Runnable runnable)
	{
		if(selector.isNetworkThread())
		{
			runnable.run();
		}
		else
		{
			selector.scheduleTask(runnable);
		}
	}
	
	
	@Override
	public String toString()
	{
		if(connection != null)
		{
			return connection.toString();
		}
		return super.toString();
	}
}
