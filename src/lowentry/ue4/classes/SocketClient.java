package lowentry.ue4.classes;


import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.SocketOptions;
import java.nio.ByteBuffer;

import jawnae.pyronet.PyroClient;
import jawnae.pyronet.PyroException;


public class SocketClient
{
	protected final SocketServer	server;
	protected final PyroClient		client;
	
	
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
		client.attach(attachment);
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
	public <T> T getAttachment()
	{
		return client.<T>attachment();
	}
	
	
	/**
	 * Returns the local socket address (host and port).
	 */
	public InetSocketAddress getLocalAddress()
	{
		return client.getLocalAddress();
	}
	
	/**
	 * Returns the remove socket address (host and port).
	 */
	public InetSocketAddress getRemoteAddress()
	{
		return client.getRemoteAddress();
	}

	
	/**
	 * Will enqueue the bytes to send them.
	 */
	public void sendMessage(final byte[] bytes)
	{
		client.selector().scheduleTask(new Runnable()
		{
			@Override
			public void run()
			{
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
		});
	}
	
	/**
	 * Will enqueue the bytes to send them.
	 */
	protected void sendFunctionCallResponse(final int functionCallId, final byte[] bytes)
	{
		client.selector().scheduleTask(new Runnable()
		{
			@Override
			public void run()
			{
				ByteBuffer metaBytes = ByteBuffer.allocate(9); // 1 + 4 + 4
				metaBytes.put((byte) 3);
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
		});
	}
	
	
	/**
	 * Gracefully shuts down the connection. The connection
	 * is closed after the last outbound bytes are sent.
	 * Enqueuing new bytes after shutdown will not do anything.
	 */
	public void disconnect()
	{
		client.selector().scheduleTask(new Runnable()
		{
			@Override
			public void run()
			{
				client.shutdown();
			}
		});
	}
	
	/**
	 * Immediately drop the connection, regardless of any
	 * pending outbound bytes. Actual behavior depends on
	 * the socket linger settings.
	 */
	public void disconnectImmediately()
	{
		client.selector().scheduleTask(new Runnable()
		{
			@Override
			public void run()
			{
				client.dropConnection();
			}
		});
	}
	
	
	/**
	 * Enable/disable {@link SocketOptions#SO_KEEPALIVE SO_KEEPALIVE}.
	 */
	public void setKeepAlive(final boolean enabled)
	{
		client.selector().scheduleTask(new Runnable()
		{
			@Override
			public void run()
			{
				try
				{
					client.setKeepAlive(enabled);
				}
				catch(IOException e)
				{
				}
			}
		});
	}
	
	/**
	 * Enable/disable {@link SocketOptions#SO_LINGER SO_LINGER} with the
	 * specified linger time in seconds. The maximum timeout value is platform
	 * specific.
	 *
	 * The setting only affects socket close.
	 */
	public void setLinger(final boolean enabled, final int seconds)
	{
		client.selector().scheduleTask(new Runnable()
		{
			@Override
			public void run()
			{
				try
				{
					client.setLinger(enabled, seconds);
				}
				catch(IOException e)
				{
				}
			}
		});
	}
	
	
	public PyroClient getPyroClient()
	{
		return client;
	}
	
	public SocketServer getSocketServer()
	{
		return server;
	}
	
	
	@Override
	public int hashCode()
	{
		return client.hashCode();
	}
	
	@Override
	public String toString()
	{
		return client.toString();
	}
}
