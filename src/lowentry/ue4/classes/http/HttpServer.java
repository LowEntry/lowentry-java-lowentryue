package lowentry.ue4.classes.http;


import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import javax.net.ServerSocketFactory;
import javax.net.ssl.SSLServerSocketFactory;

import lowentry.ue4.classes.internal.CachedTime;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroException;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroSelector;


public class HttpServer
{
	private static final int			NEW_CONNECTIONS_QUEUE_SIZE	= 500;
	
	
	protected final Thread				networkThread;
	
	protected final boolean				secure;
	protected final HttpServerListener	listener;
	
	protected final ServerSocket		server;
	protected final List<HttpClient>	clients						= new LinkedList<HttpClient>();
	protected final List<HttpClient>	removeClients				= new ArrayList<HttpClient>();
	
	protected final ByteBuffer			networkBuffer				= ByteBuffer.allocate(PyroSelector.BUFFER_SIZE);
	
	protected volatile boolean			run							= true;
	
	
	public static void main(String args[]) throws Throwable
	{
		HttpServer server = new HttpServer(false, "localhost", 7783, new HttpServerListener()
		{
			@Override
			public void clientConnected(HttpServer server, HttpClient client)
			{
				System.out.println(Thread.currentThread() + " " + client.getIp() + " clientConnected");
			}
			
			@Override
			public void clientDisconnected(HttpServer server, HttpClient client)
			{
				System.out.println(Thread.currentThread() + " " + client.getIp() + " clientDisconnected");
			}
			
			@Override
			public void receivedRequest(HttpServer server, HttpClient client, HttpRequest request, HttpResponse response)
			{
				System.out.println(Thread.currentThread() + " " + client.getIp() + " receivedRequest");
			}
		});
		
		System.out.println("Listening: " + server);
		
		while(true)
		{
			server.listen();
		}
	}
	
	
	public HttpServer(boolean secure, int port, HttpServerListener listener) throws Throwable
	{
		this.networkThread = Thread.currentThread();
		this.secure = secure;
		this.listener = listener;
		this.server = initialize(secure, new InetSocketAddress(InetAddress.getLocalHost(), port));
	}
	
	public HttpServer(boolean secure, String host, int port, HttpServerListener listener) throws Throwable
	{
		this.networkThread = Thread.currentThread();
		this.secure = secure;
		this.listener = listener;
		this.server = initialize(secure, new InetSocketAddress(host, port));
	}
	
	public HttpServer(boolean secure, InetSocketAddress end, HttpServerListener listener) throws Throwable
	{
		this.networkThread = Thread.currentThread();
		this.secure = secure;
		this.listener = listener;
		this.server = initialize(secure, end);
	}
	
	
	protected ServerSocket initialize(boolean secure, InetSocketAddress end) throws Throwable
	{
		if(secure)
		{
			System.setProperty("javax.net.ssl.keyStore", "server.ks");
			System.setProperty("javax.net.ssl.keyStorePassword", "JsEkey@4");
		}
		
		ServerSocketFactory serverSocketFactory = (secure ? SSLServerSocketFactory.getDefault() : ServerSocketFactory.getDefault());
		ServerSocket server = serverSocketFactory.createServerSocket(end.getPort(), NEW_CONNECTIONS_QUEUE_SIZE, end.getAddress());
		server.setSoTimeout(100);
		return server;
	}
	
	
	public final boolean isNetworkThread()
	{
		return (networkThread == Thread.currentThread());
	}
	
	public final Thread networkThread()
	{
		return networkThread;
	}
	
	public final void checkThread()
	{
		if(!isNetworkThread())
		{
			throw new PyroException("call from outside the network-thread, you must schedule tasks");
		}
	}
	
	
	/**
	 * Executes pending tasks.<br>
	 * <br>
	 * <b>WARNING:</b> Only call this on the same thread this object was created in!<br>
	 */
	public void listen()
	{
		checkThread();
		
		
		if(run)
		{
			{// tick clients >>
				long time = CachedTime.nanoTime();
				for(HttpClient client : clients)
				{
					try
					{
						client.listen(time);
					}
					catch(Exception e)
					{
						client.disconnect();
					}
				}
			}// tick clients <<
			
			{// remove disconnected clients >>
				HttpClient[] removeClientsArray = null;
				synchronized(removeClients)
				{
					if(removeClients.size() > 0)
					{
						removeClientsArray = removeClients.toArray(new HttpClient[removeClients.size()]);
						removeClients.clear();
					}
				}
				if(removeClientsArray != null)
				{
					for(HttpClient client : removeClientsArray)
					{
						clients.remove(client);
					}
					for(HttpClient client : removeClientsArray)
					{
						listenerClientDisconnected(client);
					}
				}
			}// remove disconnected clients <<
			
			{// accept new clients >>
				try
				{
					Socket s = server.accept();
					HttpClient client = new HttpClient(this, s);
					clients.add(client);
					listenerClientConnected(client);
				}
				catch(Exception e)
				{
				}
			}// accept new clients <<
		}
		
		
		if(!run && !server.isClosed())
		{
			{// disconnect clients >>
				for(HttpClient client : clients)
				{
					client.internal_disconnect();
				}
				for(HttpClient client : clients)
				{
					listenerClientDisconnected(client);
				}
				clients.clear();
				removeClients.clear();
			}// disconnect clients <<
			
			{// close server >>
				try
				{
					server.close();
				}
				catch(Exception e)
				{
				}
			}// close server <<
		}
	}
	
	
	protected void listenerClientConnected(HttpClient client)
	{
		// TODO_NOW: put in correct thread
		listener.clientConnected(this, client);
	}
	
	protected void listenerClientDisconnected(HttpClient client)
	{
		// TODO_NOW: put in correct thread
		listener.clientDisconnected(this, client);
	}
	
	protected void listenerReceivedRequest(HttpClient client, HttpRequest request, HttpResponse response)
	{
		// TODO_NOW: put in correct thread
		listener.receivedRequest(this, client, request, response);
		if(client.isConnected())
		{
			client.send(response.toBytes());
		}
	}
	
	
	protected void internal_removeClient(HttpClient client)
	{
		synchronized(removeClients)
		{
			removeClients.add(client);
		}
	}
	
	
	/**
	 * Stops the server.
	 */
	public void terminate()
	{
		run = false;
	}
	
	
	@Override
	public String toString()
	{
		return getClass().getSimpleName() + "[" + server.getClass().getName() + "[/" + server.getInetAddress().getHostAddress() + ":" + server.getLocalPort() + "]]";
	}
}
