package lowentry.ue4.classes.http;


import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;

import lowentry.ue4.classes.internal.CachedTime;


public class HttpClient
{
	public static final long				TIMEOUT_SECONDS			= 30;
	public static final long				TIMEOUT_NANOS			= TIMEOUT_SECONDS * 1000000000;
	
	
	protected final HttpServer				server;
	protected final Socket					client;
	
	protected final BufferedInputStream		input;
	protected final BufferedOutputStream	output;
	
	protected final long					creationTime			= CachedTime.nanoTime();
	
	
	protected ByteArrayOutputStream			handshakingPacket		= new ByteArrayOutputStream();
	protected byte							handshakingPacketStage	= 0;
	
	
	public HttpClient(HttpServer server, Socket client) throws Exception
	{
		this.server = server;
		this.client = client;
		
		input = new BufferedInputStream(client.getInputStream());
		output = new BufferedOutputStream(client.getOutputStream());
	}
	
	
	/**
	 * Executes pending tasks.<br>
	 * <br>
	 * <b>WARNING:</b> Only call this on the same thread this object was created in!<br>
	 */
	protected void listen(long time) throws Exception
	{
		if((time - creationTime) >= TIMEOUT_NANOS)
		{
			disconnect();
			return;
		}
		
		ByteBuffer buffer = server.networkBuffer;
		
		{// receive bytes >>
			buffer.clear();
			int size = input.read(buffer.array(), 0, Math.max(input.available(), buffer.remaining()));
			if(size <= 0)
			{
				if(size < 0)
				{
					disconnect();
				}
				return;
			}
			buffer.limit(size);
		}// receive bytes <<
		
		// TODO_NOW: read buffer content (read byte for byte to get handshaking packet, then keep reading to receive content size)
	}
	
	
	/**
	 * Sends the given bytes.
	 */
	public void send(byte[] bytes)
	{
		if((bytes == null) || (bytes.length <= 0))
		{
			return;
		}
		
		try
		{
			output.write(bytes);
		}
		catch(Exception e)
		{
		}
		
		try
		{
			output.flush();
		}
		catch(Exception e)
		{
		}
	}
	
	
	/**
	 * Returns the local socket address (host and port).
	 */
	public InetSocketAddress getLocalAddress()
	{
		return (InetSocketAddress) client.getLocalSocketAddress();
	}
	
	/**
	 * Returns the remote socket address (host and port).
	 */
	public InetSocketAddress getRemoteAddress()
	{
		return (InetSocketAddress) client.getRemoteSocketAddress();
	}
	
	/**
	 * Returns the IP.
	 */
	public InetAddress getIp()
	{
		return client.getInetAddress();
	}
	
	
	/**
	 * Disconnects the client.
	 */
	public void disconnect()
	{
		internal_disconnect();
		server.internal_removeClient(this);
	}
	
	/**
	 * Returns true if the client is still connected.
	 */
	public boolean isConnected()
	{
		return (client.isConnected() && !client.isClosed());
	}
	
	
	/**
	 * Disconnects the client (without removing the client from the server client list).
	 */
	protected void internal_disconnect()
	{
		try
		{
			output.flush();
		}
		catch(Exception e)
		{
		}
		
		try
		{
			client.close();
		}
		catch(Exception e)
		{
		}
	}
	
	
	@Override
	public String toString()
	{
		return getClass().getSimpleName() + "[" + getAddressText() + "]";
	}
	
	private final String getAddressText()
	{
		if(!isConnected())
		{
			return "closed";
		}
		
		InetSocketAddress sockaddr = this.getRemoteAddress();
		if(sockaddr == null)
		{
			return "connecting";
		}
		InetAddress inetaddr = sockaddr.getAddress();
		return inetaddr.getHostAddress() + "@" + sockaddr.getPort();
	}
}
