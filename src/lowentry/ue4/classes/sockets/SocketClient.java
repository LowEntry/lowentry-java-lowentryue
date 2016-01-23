package lowentry.ue4.classes.sockets;


import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;

import lowentry.ue4.library.LowEntry;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroClient;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroException;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroSelector;


public class SocketClient
{
	protected final SocketServer	server;
	protected final PyroClient		client;
	
	protected volatile Object		attachment;
	
	protected boolean				isDisconnecting	= false;
	
	
	public SocketClient(SocketServer server, PyroClient client)
	{
		this.server = server;
		this.client = client;
	}
	
	
	/**
	 * Attach any object to a client, for example to store session information.<br>
	 * Only one object can be attached at a time!
	 */
	public void setAttachment(Object attachment)
	{
		this.attachment = attachment;
	}
	
	/**
	 * Returns the previously attached object, or <code>null</code> if none is set.<br>
	 * Call this function like this:<br>
	 * <br>
	 * <code>YourClass object = client.getAttachment();</code><br>
	 * <br>
	 * This will automatically take the type that the compiler thinks it has to be.<br>
	 * To control the type manually, call this function like this:<br>
	 * <br>
	 * <code>YourClass object = client.&lt;YourClass&gt;getAttachment();</code>
	 */
	@SuppressWarnings("unchecked")
	public <T> T getAttachment()
	{
		return (T) attachment;
	}
	
	/**
	 * Returns true if the client has an attachment.
	 */
	public boolean hasAttachment()
	{
		return (attachment != null);
	}
	
	
	/**
	 * Returns the local socket address (host and port).
	 */
	public InetSocketAddress getLocalAddress()
	{
		return client.getLocalAddress();
	}
	
	/**
	 * Returns the remote socket address (host and port).
	 */
	public InetSocketAddress getRemoteAddress()
	{
		return client.getRemoteAddress();
	}
	
	
	/**
	 * Returns the IP, or null if it failed somehow.
	 */
	public InetAddress getIp()
	{
		InetSocketAddress address = getRemoteAddress();
		if(address != null)
		{
			return address.getAddress();
		}
		return null;
	}
	
	
	/**
	 * Will enqueue the bytes to send them.
	 */
	public void sendMessage(final byte[]... bytes)
	{
		sendMessage(LowEntry.mergeBytes(bytes));
	}
	/**
	 * Will enqueue the bytes to send them.
	 */
	public void sendMessage(final byte[] bytes)
	{
		if(client.selector().isNetworkThread())
		{
			sendMessageCode(bytes);
		}
		else
		{
			client.selector().scheduleTask(new Runnable()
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
		metaBytes.put(SocketMessageType.MESSAGE);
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
			client.write(metaBytes);
			if(bytes != null)
			{
				client.write(ByteBuffer.wrap(bytes));
			}
		}
		catch(PyroException e)
		{
		}
	}
	
	/**
	 * Will enqueue the bytes to send them.
	 */
	protected void sendFunctionCallResponse(final int functionCallId, final byte[] bytes)
	{
		if(client.selector().isNetworkThread())
		{
			sendFunctionCallResponseCode(functionCallId, bytes);
		}
		else
		{
			client.selector().scheduleTask(new Runnable()
			{
				@Override
				public void run()
				{
					sendFunctionCallResponseCode(functionCallId, bytes);
				}
			});
		}
	}
	protected void sendFunctionCallResponseCode(final int functionCallId, final byte[] bytes)
	{
		if(!isConnected())
		{
			return;
		}
		
		ByteBuffer metaBytes = ByteBuffer.allocate(9); // 1 + 4 + 4
		metaBytes.put(SocketMessageType.FUNCTION_CALL_RESPONSE);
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
			client.write(metaBytes);
			if(bytes != null)
			{
				client.write(ByteBuffer.wrap(bytes));
			}
		}
		catch(PyroException e)
		{
		}
	}
	
	/**
	 * Will enqueue the bytes to send them.
	 */
	protected void sendLatentFunctionCallResponse(final int functionCallId, final byte[] bytes)
	{
		if(client.selector().isNetworkThread())
		{
			sendLatentFunctionCallResponseCode(functionCallId, bytes);
		}
		else
		{
			client.selector().scheduleTask(new Runnable()
			{
				@Override
				public void run()
				{
					sendLatentFunctionCallResponseCode(functionCallId, bytes);
				}
			});
		}
	}
	protected void sendLatentFunctionCallResponseCode(final int functionCallId, final byte[] bytes)
	{
		if(!isConnected())
		{
			return;
		}
		
		ByteBuffer metaBytes = ByteBuffer.allocate(9); // 1 + 4 + 4
		metaBytes.put(SocketMessageType.LATENT_FUNCTION_CALL_RESPONSE);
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
			client.write(metaBytes);
			if(bytes != null)
			{
				client.write(ByteBuffer.wrap(bytes));
			}
		}
		catch(PyroException e)
		{
		}
	}
	
	/**
	 * Will enqueue the bytes to send them.
	 */
	protected void sendLatentFunctionCallCancel(final int functionCallId)
	{
		if(client.selector().isNetworkThread())
		{
			sendLatentFunctionCallCancelCode(functionCallId);
		}
		else
		{
			client.selector().scheduleTask(new Runnable()
			{
				@Override
				public void run()
				{
					sendLatentFunctionCallCancelCode(functionCallId);
				}
			});
		}
	}
	protected void sendLatentFunctionCallCancelCode(final int functionCallId)
	{
		if(!isConnected())
		{
			return;
		}
		
		ByteBuffer metaBytes = ByteBuffer.allocate(5); // 1 + 4
		metaBytes.put(SocketMessageType.LATENT_FUNCTION_CALL_CANCELED);
		metaBytes.putInt(functionCallId);
		metaBytes.flip();
		
		try
		{
			client.write(metaBytes);
		}
		catch(PyroException e)
		{
		}
	}
	
	/**
	 * Will enqueue the bytes to send them.
	 */
	protected void sendConnectionValidationResponse(final int functionCallId)
	{
		if(client.selector().isNetworkThread())
		{
			sendConnectionValidationResponseCode(functionCallId);
		}
		else
		{
			client.selector().scheduleTask(new Runnable()
			{
				@Override
				public void run()
				{
					sendConnectionValidationResponseCode(functionCallId);
				}
			});
		}
	}
	protected void sendConnectionValidationResponseCode(final int functionCallId)
	{
		if(!isConnected())
		{
			return;
		}
		
		ByteBuffer metaBytes = ByteBuffer.allocate(5); // 1 + 4
		metaBytes.put(SocketMessageType.CONNECTION_VALIDATION_RESPONSE);
		metaBytes.putInt(functionCallId);
		metaBytes.flip();
		
		try
		{
			client.write(metaBytes);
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
		if(client.selector().isNetworkThread())
		{
			if(isDisconnecting)
			{
				return;
			}
			isDisconnecting = true;
			
			client.shutdown();
		}
		else
		{
			client.selector().scheduleTask(new Runnable()
			{
				@Override
				public void run()
				{
					if(isDisconnecting)
					{
						return;
					}
					isDisconnecting = true;
					
					client.shutdown();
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
		if(client.selector().isNetworkThread())
		{
			if(isDisconnecting)
			{
				return;
			}
			isDisconnecting = true;
			
			client.dropConnection();
		}
		else
		{
			client.selector().scheduleTask(new Runnable()
			{
				@Override
				public void run()
				{
					if(isDisconnecting)
					{
						return;
					}
					isDisconnecting = true;
					
					client.dropConnection();
				}
			});
		}
	}
	
	/**
	 * Returns true when the client is connected.<br>
	 * <br>
	 * <b>WARNING:</b> Only call this on the same thread this object was created in! Use {@link #execute(Runnable)} in case of doubt.<br>
	 */
	public boolean isConnected()
	{
		client.selector().checkThread();
		return (!isDisconnecting && !client.isDisconnected());
	}
	
	
	/**
	 * Returns the PyroNet object of this wrapper.
	 */
	public PyroClient pyro()
	{
		return client;
	}
	
	/**
	 * Returns the server this client is connected to.
	 */
	public SocketServer server()
	{
		return server;
	}
	
	/**
	 * Returns the selector.
	 */
	public PyroSelector selector()
	{
		return client.selector();
	}
	
	
	/**
	 * This function will execute the given runnable on the thread this object was created in.
	 */
	public void execute(Runnable runnable)
	{
		if(client.selector().isNetworkThread())
		{
			runnable.run();
		}
		else
		{
			client.selector().scheduleTask(runnable);
		}
	}
	
	/**
	 * Returns true if this is the thread this object was created in.
	 */
	public boolean isNetworkThread()
	{
		return client.selector().isNetworkThread();
	}
	
	
	@Override
	public String toString()
	{
		return client.toString();
	}
}
