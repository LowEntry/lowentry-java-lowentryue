package lowentry.ue4.classes.sockets;


import lowentry.ue4.library.LowEntry;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroClient;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroException;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroSelector;

import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLEngineResult;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collection;


public class SimpleSocketClient
{
	protected final SimpleSocketServer server;
	protected final PyroClient         client;
	
	protected volatile Object attachment;
	
	protected boolean isDisconnecting = false;
	
	protected boolean            isHandshakeCompleted           = false;
	protected boolean            isWebsocket                    = false;
	protected Collection<byte[]> bufferedPacketsDuringHandshake = null;
	
	protected SSLEngine sslEngine = null;
	
	protected final int hashCode;
	
	
	public SimpleSocketClient(final SimpleSocketServer server, final PyroClient client)
	{
		this.server = server;
		this.client = client;
		this.hashCode = super.hashCode();
	}
	
	
	/**
	 * Attach any object to a client, for example to store session information.<br>
	 * Only one object can be attached at a time!
	 */
	public void setAttachment(final Object attachment)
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
	 * Returns the local socket address (host and port), can return null.
	 */
	public InetSocketAddress getLocalAddress()
	{
		return client.getLocalAddress();
	}
	
	/**
	 * Returns the remote socket address (host and port), can return null.
	 */
	public InetSocketAddress getRemoteAddress()
	{
		return client.getRemoteAddress();
	}
	
	/**
	 * Returns the IP, can return null.
	 */
	public InetAddress getIp()
	{
		return client.getInetAddress();
	}
	
	/**
	 * Returns the IP as a String, can return null.
	 */
	public String getIpString()
	{
		InetAddress ip = getIp();
		if(ip == null)
		{
			return null;
		}
		return ip.getHostAddress();
	}
	
	
	/**
	 * Returns the SSL Engine, can return NULL.<br>
	 * <br>
	 * <b>WARNING:</b> Only call this on the same thread this object was created in! Use {@link #execute(Runnable)} in case of doubt.<br>
	 */
	public SSLEngine getSslEngine()
	{
		client.selector().checkThread();
		return sslEngine;
	}
	
	/**
	 * Sets the given SSL Engine.
	 */
	public void setSslEngine(SSLEngine sslEngine)
	{
		if(client.selector().isNetworkThread())
		{
			this.sslEngine = sslEngine;
		}
		else
		{
			client.selector().scheduleTask(() -> this.sslEngine = sslEngine);
		}
	}
	
	
	/**
	 * Will set flags and send pending data.
	 */
	protected void onHandshakeCompleted(final boolean isWebsocket)
	{
		if(this.isHandshakeCompleted)
		{
			return;
		}
		
		this.isHandshakeCompleted = true;
		this.isWebsocket = isWebsocket;
		
		if(bufferedPacketsDuringHandshake != null)
		{
			for(byte[] packet : bufferedPacketsDuringHandshake)
			{
				sendPacket(packet);
			}
			bufferedPacketsDuringHandshake = null;
		}
	}
	
	/**
	 * Returns true if a handshaking message has been received and has been responded to.
	 */
	protected boolean isHandshakeCompleted()
	{
		return isHandshakeCompleted;
	}
	
	/**
	 * Returns true if this client uses a websocket.<br>
	 * <br>
	 * NOTE: only works after handshaking has completed.
	 */
	public boolean isWebsocket()
	{
		return isWebsocket;
	}
	
	
	/**
	 * Will enqueue the bytes to send them.
	 */
	public void sendPacket(final byte[]... bytes)
	{
		sendPacket(LowEntry.mergeBytes(bytes));
	}
	/**
	 * Will enqueue the bytes to send them.
	 */
	public void sendPacket(final byte[] bytes)
	{
		final byte[] b = ((bytes == null) ? new byte[0] : bytes);
		if(client.selector().isNetworkThread())
		{
			sendPacketCode(b);
		}
		else
		{
			client.selector().scheduleTask(() -> sendPacketCode(b));
		}
	}
	protected void sendPacketCode(final byte[] bytes)
	{
		if(!isConnected())
		{
			return;
		}
		
		if(!isHandshakeCompleted())
		{
			if(bufferedPacketsDuringHandshake == null)
			{
				bufferedPacketsDuringHandshake = new ArrayList<>();
			}
			bufferedPacketsDuringHandshake.add(bytes);
			return;
		}
		
		byte[] buffer;
		if(isWebsocket())
		{
			buffer = new byte[1 + SocketFunctions.websocketSizeByteCount(bytes.length)];
			buffer[0] = (byte) (-128 | 2); // FIN + BINARY DATA
			SocketFunctions.putWebsocketSizeBytes(buffer, 1, bytes.length);
		}
		else
		{
			buffer = LowEntry.integerToBytes(bytes.length);
		}
		
		sendBytes(LowEntry.mergeBytes(buffer, bytes));
	}
	
	
	/**
	 * Will encrypt the bytes (if needed) and enqueue the bytes and send them.
	 */
	protected void sendBytes(final byte[] bytes)
	{
		final byte[] b = ((bytes == null) ? new byte[0] : bytes);
		if(b.length > 0)
		{
			if(client.selector().isNetworkThread())
			{
				sendBytesCode(b);
			}
			else
			{
				client.selector().scheduleTask(() -> sendBytesCode(b));
			}
		}
	}
	protected boolean sendBytesCode(final byte[] bytes)
	{
		if(sslEngine != null)
		{
			try
			{
				server.sslDataBuffer.clear();
				SSLEngineResult result;
				if(bytes == null)
				{
					result = sslEngine.wrap(server.sslEmptyBufferArray, 0, 1, server.sslDataBuffer);
				}
				else
				{
					result = sslEngine.wrap(ByteBuffer.wrap(bytes), server.sslDataBuffer);
				}
				server.sslDataBuffer.flip();
				switch(result.getStatus())
				{
					case OK:
					case CLOSED:
						if(server.sslDataBuffer.hasRemaining())
						{
							byte[] b = new byte[server.sslDataBuffer.remaining()];
							server.sslDataBuffer.get(b);
							server.sslDataBuffer.clear();
							sendRawBytes(b);
						}
						break;
					case BUFFER_OVERFLOW:
						throw new RuntimeException("SSL Engine buffer overflow");
					case BUFFER_UNDERFLOW:
						throw new RuntimeException("SSL Engine buffer underflow");
					default:
						throw new IllegalStateException("Invalid SSL status: " + result.getStatus());
				}
			}
			catch(Exception e)
			{
				if(SimpleSocketServer.IS_DEBUGGING)
				{
					SimpleSocketServer.DEBUGGING_PRINTSTREAM.println("[DEBUG] SSL data transmission with a client caused an exception:");
					SimpleSocketServer.DEBUGGING_PRINTSTREAM.println(LowEntry.getStackTrace(e));
				}
				disconnectImmediately();
				return false;
			}
		}
		else
		{
			if(bytes != null)
			{
				sendRawBytes(bytes);
			}
		}
		return true;
	}
	
	
	/**
	 * Will enqueue the bytes and send them.
	 */
	protected void sendRawBytes(final byte[] bytes)
	{
		final byte[] b = ((bytes == null) ? new byte[0] : bytes);
		if(b.length > 0)
		{
			if(client.selector().isNetworkThread())
			{
				sendRawBytesCode(b);
			}
			else
			{
				client.selector().scheduleTask(() -> sendRawBytesCode(b));
			}
		}
	}
	protected void sendRawBytesCode(final byte[] bytes)
	{
		if(!isConnected())
		{
			return;
		}
		
		try
		{
			client.write(ByteBuffer.wrap(bytes));
		}
		catch(PyroException e)
		{
			if(SimpleSocketServer.IS_DEBUGGING)
			{
				SimpleSocketServer.DEBUGGING_PRINTSTREAM.println("[DEBUG] Can't send bytes to a client:");
				SimpleSocketServer.DEBUGGING_PRINTSTREAM.println(LowEntry.getStackTrace(e));
			}
		}
	}
	
	
	/**
	 * Gracefully shuts down the connection. The connection is closed after the last outbound bytes are sent. Enqueuing new bytes after shutdown will not do anything.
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
			
			sendCloseMessage();
			client.shutdown();
		}
		else
		{
			client.selector().scheduleTask(() ->
			{
				if(isDisconnecting)
				{
					return;
				}
				isDisconnecting = true;
				
				sendCloseMessage();
				client.shutdown();
			});
		}
	}
	
	/**
	 * Immediately drop the connection, regardless of any pending outbound bytes. Actual behavior depends on the socket linger settings.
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
			client.selector().scheduleTask(() ->
			{
				if(isDisconnecting)
				{
					return;
				}
				isDisconnecting = true;
				
				client.dropConnection();
			});
		}
	}
	
	/**
	 * Sends a close message to the client.<br>
	 * <br>
	 * This is required to do so when closing the clients connection.
	 */
	protected void sendCloseMessage()
	{
		if(!isHandshakeCompleted())
		{
			return;
		}
		
		if(isWebsocket())
		{
			try
			{
				client.write(ByteBuffer.wrap(new byte[]{-128 | 8})); // FIN + CLOSE
			}
			catch(PyroException e)
			{
				if(SocketServer.IS_DEBUGGING)
				{
					SocketServer.DEBUGGING_PRINTSTREAM.println("[DEBUG] Can't send FIN + CLOSE to a client (websocket):");
					SocketServer.DEBUGGING_PRINTSTREAM.println(LowEntry.getStackTrace(e));
				}
			}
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
	public SimpleSocketServer server()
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
	public void execute(final Runnable runnable)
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
		return getClass().getSimpleName() + "[" + client + "]";
	}
	
	@Override
	public int hashCode()
	{
		return hashCode;
	}
	@Override
	public boolean equals(Object o)
	{
		return (this == o);
	}
}
