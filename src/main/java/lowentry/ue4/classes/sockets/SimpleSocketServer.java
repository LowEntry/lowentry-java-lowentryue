package lowentry.ue4.classes.sockets;


import lowentry.ue4.classes.internal.CachedTime;
import lowentry.ue4.library.LowEntry;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroSelector;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroServer;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.events.PyroServerListener;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLEngineResult.HandshakeStatus;
import java.io.PrintStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;


public class SimpleSocketServer implements Iterable<SimpleSocketClient>
{
	public static boolean     IS_DEBUGGING          = false;
	public static PrintStream DEBUGGING_PRINTSTREAM = System.out;
	
	
	private static final int NEW_CONNECTIONS_QUEUE_SIZE = 500;
	
	
	protected final PyroServer                     server;
	protected final Collection<SimpleSocketClient> clients = new LinkedHashSet<>();
	
	protected final int serverPort;
	
	protected final SimpleSocketServerListener socketListener;
	
	protected       long                                        lastHandshakingClientHandlerValidation = CachedTime.millisSinceStart();
	protected final Collection<SimpleSocketServerClientHandler> handshakingClientHandlers              = new LinkedHashSet<>();
	protected final Collection<SimpleSocketServerClientHandler> handshakingSslClientHandlers           = new LinkedHashSet<>();
	
	protected final ByteBuffer      sslDataBuffer       = ByteBuffer.allocateDirect(PyroSelector.BUFFER_SIZE * 4);
	protected final ByteBuffer[]    sslDataBufferArray  = new ByteBuffer[]{sslDataBuffer};
	protected final ByteBuffer      sslEmptyBuffer      = ByteBuffer.wrap(new byte[0]);
	protected final ByteBuffer[]    sslEmptyBufferArray = new ByteBuffer[]{sslEmptyBuffer};
	protected final ExecutorService sslTaskThreadPool   = Executors.newCachedThreadPool();
	
	protected String[]   sslSupportedProtocols = null;
	protected String     sslServerDomain       = null;
	protected SSLContext sslContext            = null;
	
	
	/**
	 * Causes debug messages to be printed.<br>
	 * <br>
	 * Only call this function if you have not yet created any SocketServers, and only call this function on the same thread you will create your SocketServers in, otherwise you might run into threading problems.
	 */
	public static void setDebuggingEnabled()
	{
		SimpleSocketServer.IS_DEBUGGING = true;
	}
	
	/**
	 * Causes debug messages to be printed to the given PrintStream.<br>
	 * <br>
	 * Only call this function if you have not yet created any SocketServers, and only call this function on the same thread you will create your SocketServers in, otherwise you might run into threading problems.
	 */
	public static void setDebuggingEnabled(final PrintStream printstream)
	{
		SimpleSocketServer.IS_DEBUGGING = true;
		SimpleSocketServer.DEBUGGING_PRINTSTREAM = printstream;
	}
	
	
	public SimpleSocketServer(final boolean acceptExternalConnections, final int port, final SimpleSocketServerListener listener) throws Exception
	{
		this.serverPort = port;
		
		this.socketListener = listener;
		PyroSelector selector = new PyroSelector();
		this.server = selector.listen(acceptExternalConnections, port, NEW_CONNECTIONS_QUEUE_SIZE, createServerListener());
	}
	
	
	protected PyroServerListener createServerListener()
	{
		return client ->
		{
			SimpleSocketServer socketServer = SimpleSocketServer.this;
			SimpleSocketClient socketClient = new SimpleSocketClient(socketServer, client);
			SimpleSocketServerClientHandler clientHandler = new SimpleSocketServerClientHandler(socketListener, socketServer, socketClient);
			client.setListener(clientHandler);
			clientHandler.connectedClient(client);
		};
	}
	
	
	/**
	 * Executes pending tasks.<br>
	 * <br>
	 * <b>WARNING:</b> Only call this on the same thread this object was created in! Use {@link #execute(Runnable)} in case of doubt.<br>
	 */
	public void listen()
	{
		listen(100);
	}
	
	/**
	 * Executes pending tasks.<br>
	 * <br>
	 * <b>WARNING:</b> Only call this on the same thread this object was created in! Use {@link #execute(Runnable)} in case of doubt.<br>
	 */
	public void listen(final long eventTimeout)
	{
		server.selector().checkThread();
		
		if(eventTimeout <= 10) // too small for CachedTime.millisSinceStart()
		{
			pyroListen(eventTimeout);
			handleHandshakingTimeouts();
			handleSslHandshaking();
			return;
		}
		
		long startTime = CachedTime.millisSinceStart();
		pyroListen(eventTimeout);
		long lastTime = CachedTime.millisSinceStart();
		long timeSpend = (lastTime - startTime);
		while(timeSpend < (eventTimeout - 10))
		{
			pyroListen(eventTimeout - timeSpend);
			long newTime = CachedTime.millisSinceStart();
			if(newTime != lastTime)
			{
				lastTime = newTime;
				timeSpend = (lastTime - startTime);
			}
		}
		
		handleHandshakingTimeouts();
		handleSslHandshaking();
	}
	
	private void pyroListen(final long eventTimeout)
	{
		for(long i = 1; i <= eventTimeout; i++)
		{
			try
			{
				server.selector().select(1);
			}
			catch(Exception e)
			{
				if(SimpleSocketServer.IS_DEBUGGING)
				{
					SimpleSocketServer.DEBUGGING_PRINTSTREAM.println("[DEBUG] Server listen caused an exception:");
					SimpleSocketServer.DEBUGGING_PRINTSTREAM.println(LowEntry.getStackTrace(e));
				}
			}
		}
	}
	
	
	/**
	 * Takes care of clients that won't handshake.
	 */
	protected void handleHandshakingTimeouts()
	{
		long time = CachedTime.millisSinceStart();
		if((time - lastHandshakingClientHandlerValidation) < 5000) // 5 seconds
		{
			return;
		}
		lastHandshakingClientHandlerValidation = time;
		
		for(Iterator<SimpleSocketServerClientHandler> iterator = handshakingClientHandlers.iterator(); iterator.hasNext(); )
		{
			SimpleSocketServerClientHandler clientHandler = iterator.next();
			if((time - clientHandler.handshakingStartTime) < 15000) // 15 seconds
			{
				// this is the oldest clientHandler
				// if this didn't timeout, the others didn't either
				return;
			}
			if(SimpleSocketServer.IS_DEBUGGING)
			{
				byte[] handshake = (clientHandler.handshakingPacket == null) ? null : clientHandler.handshakingPacket.toByteArray();
				SimpleSocketServer.DEBUGGING_PRINTSTREAM.println("[DEBUG] Client was disconnected because the handshake took too long, maximum time for a handshake is 15 seconds" + ((handshake == null) ? "" : ", handshake so far was: " + LowEntry.bytesToHex(handshake) + " => " + LowEntry.bytesToStringLatin1(handshake).replaceAll("[\\p{C}]", "?")));
			}
			iterator.remove();
			clientHandler.disconnect();
		}
	}
	
	/**
	 * Takes care of the SSL handshaking with clients.
	 */
	protected void handleSslHandshaking()
	{
		for(Iterator<SimpleSocketServerClientHandler> iterator = handshakingSslClientHandlers.iterator(); iterator.hasNext(); )
		{
			SimpleSocketServerClientHandler clientHandler = iterator.next();
			try
			{
				SSLEngine sslEngine = clientHandler.socketClient.sslEngine;
				boolean repeat = true;
				while(repeat)
				{
					repeat = false;
					HandshakeStatus handshakeStatus = sslEngine.getHandshakeStatus();
					if((handshakeStatus == HandshakeStatus.FINISHED) || (handshakeStatus == HandshakeStatus.NOT_HANDSHAKING))
					{
						iterator.remove();
						continue;
					}
					if(handshakeStatus == HandshakeStatus.NEED_TASK)
					{
						Runnable task;
						while((task = sslEngine.getDelegatedTask()) != null)
						{
							sslTaskThreadPool.execute(task);
						}
						continue;
					}
					if(handshakeStatus == HandshakeStatus.NEED_WRAP)
					{
						if(!clientHandler.socketClient.sendBytesCode(null))
						{
							throw new RuntimeException("the client failed to send SSL data");
						}
						repeat = true;
					}
				}
			}
			catch(Exception e)
			{
				if(SimpleSocketServer.IS_DEBUGGING)
				{
					SimpleSocketServer.DEBUGGING_PRINTSTREAM.println("[DEBUG] SSL handshaking with a client caused an exception:");
					SimpleSocketServer.DEBUGGING_PRINTSTREAM.println(LowEntry.getStackTrace(e));
				}
				iterator.remove();
				clientHandler.disconnect();
			}
		}
	}
	
	
	/**
	 * Closes the server socket. This will only prevent new connections from being made, the existing connections will stay open.
	 */
	public void close()
	{
		if(server.selector().isNetworkThread())
		{
			try
			{
				server.close();
			}
			catch(Exception e)
			{
			}
			
			try
			{
				sslTaskThreadPool.shutdown();
			}
			catch(Exception e)
			{
			}
		}
		else
		{
			server.selector().scheduleTask(() ->
			{
				try
				{
					server.close();
				}
				catch(Exception e)
				{
				}
				
				try
				{
					sslTaskThreadPool.shutdown();
				}
				catch(Exception e)
				{
				}
			});
		}
	}
	
	/**
	 * Closes the server socket. Calls {@link SimpleSocketClient#disconnect()} on every open connection.
	 */
	public void terminate()
	{
		if(server.selector().isNetworkThread())
		{
			try
			{
				server.close();
			}
			catch(Exception e)
			{
			}
			
			for(SimpleSocketClient client : this)
			{
				client.disconnect();
			}
			
			try
			{
				sslTaskThreadPool.shutdownNow();
			}
			catch(Exception e)
			{
			}
		}
		else
		{
			server.selector().scheduleTask(() ->
			{
				try
				{
					server.close();
				}
				catch(Exception e)
				{
				}
				
				for(SimpleSocketClient client : SimpleSocketServer.this)
				{
					client.disconnect();
				}
				
				try
				{
					sslTaskThreadPool.shutdownNow();
				}
				catch(Exception e)
				{
				}
			});
		}
	}
	
	/**
	 * Closes the server socket. Calls {@link SimpleSocketClient#disconnectImmediately()} on every open connection.
	 */
	public void terminateImmediately()
	{
		if(server.selector().isNetworkThread())
		{
			try
			{
				server.close();
			}
			catch(Exception e)
			{
			}
			
			for(SimpleSocketClient client : this)
			{
				client.disconnectImmediately();
			}
			
			try
			{
				sslTaskThreadPool.shutdownNow();
			}
			catch(Exception e)
			{
			}
		}
		else
		{
			server.selector().scheduleTask(() ->
			{
				try
				{
					server.close();
				}
				catch(Exception e)
				{
				}
				
				for(SimpleSocketClient client : SimpleSocketServer.this)
				{
					client.disconnectImmediately();
				}
				
				try
				{
					sslTaskThreadPool.shutdownNow();
				}
				catch(Exception e)
				{
				}
			});
		}
	}
	
	
	/**
	 * Returns an iterator to access all connected clients of this server.
	 */
	@Override
	public Iterator<SimpleSocketClient> iterator()
	{
		List<SimpleSocketClient> copy;
		synchronized(clients)
		{
			copy = new ArrayList<>(clients);
		}
		return copy.iterator();
	}
	
	/**
	 * Performs the given action for each element of the {@code Iterable} until
	 * all elements have been processed or the action throws an exception.
	 * Unless otherwise specified by the implementing class, actions are
	 * performed in the order of iteration (if an iteration order is
	 * specified). Exceptions thrown by the action are relayed to the caller.
	 */
	public void forEachClient(final Consumer<SimpleSocketClient> action)
	{
		forEach(action);
	}
	
	/**
	 * Returns the amount of connected clients.
	 */
	public int getClientCount()
	{
		synchronized(clients)
		{
			return clients.size();
		}
	}
	
	
	/**
	 * Returns the PyroNet object of this wrapper.
	 */
	public PyroServer pyro()
	{
		return server;
	}
	
	/**
	 * Returns the selector.
	 */
	public PyroSelector selector()
	{
		return server.selector();
	}
	
	
	/**
	 * This function will execute the given runnable on the thread this object was created in.
	 */
	public void execute(final Runnable runnable)
	{
		if(server.selector().isNetworkThread())
		{
			runnable.run();
		}
		else
		{
			server.selector().scheduleTask(runnable);
		}
	}
	
	
	/**
	 * Creates a SSL Engine, throws an exception on failure.<br>
	 * <br>
	 * <b>WARNING:</b> Only call this on the same thread this object was created in! Use {@link #execute(Runnable)} in case of doubt.<br>
	 */
	public SSLEngine createSslEngine()
	{
		server.selector().checkThread();
		if(sslContext == null)
		{
			throw new RuntimeException("can't create a secure connection, since no SSL certificates were given");
		}
		SSLEngine sslEngine = sslContext.createSSLEngine(sslServerDomain, serverPort);
		sslEngine.setEnabledProtocols(sslSupportedProtocols);
		sslEngine.setUseClientMode(false);
		return sslEngine;
	}
	
	/**
	 * Returns the supported protocols for SSL, can return NULL.<br>
	 * <br>
	 * <b>WARNING:</b> Only call this on the same thread this object was created in! Use {@link #execute(Runnable)} in case of doubt.<br>
	 */
	public String[] getSslSupportedProtocols()
	{
		server.selector().checkThread();
		return sslSupportedProtocols;
	}
	
	/**
	 * Returns the server domain needed for SSL, can return NULL.<br>
	 * <br>
	 * <b>WARNING:</b> Only call this on the same thread this object was created in! Use {@link #execute(Runnable)} in case of doubt.<br>
	 */
	public String getSslServerDomain()
	{
		server.selector().checkThread();
		return sslServerDomain;
	}
	
	/**
	 * Returns the SSL Context, can return NULL.<br>
	 * <br>
	 * <b>WARNING:</b> Only call this on the same thread this object was created in! Use {@link #execute(Runnable)} in case of doubt.<br>
	 */
	public SSLContext getSslContext()
	{
		server.selector().checkThread();
		return sslContext;
	}
	
	/**
	 * Sets the given SSL Context.
	 *
	 * @param sslSupportedProtocols example: ["TLSv1.1", "TLSv1.2", "TLSv1.3"]
	 * @param sslServerDomain       example: "backend.lowentry.com"
	 * @param sslContext            example: SslPemLoader.load(-supported_protocols-, -certificates_pem_data-)
	 */
	public void setSslContext(String[] sslSupportedProtocols, String sslServerDomain, SSLContext sslContext)
	{
		if(server.selector().isNetworkThread())
		{
			this.sslSupportedProtocols = sslSupportedProtocols;
			this.sslServerDomain = sslServerDomain;
			this.sslContext = sslContext;
		}
		else
		{
			server.selector().scheduleTask(() ->
			{
				this.sslSupportedProtocols = sslSupportedProtocols;
				this.sslServerDomain = sslServerDomain;
				this.sslContext = sslContext;
			});
		}
	}
	
	/**
	 * Clears the set SSL Context.
	 */
	public void clearSslContext()
	{
		setSslContext(null, null, null);
	}
	
	
	/**
	 * Returns the port this server listens to.
	 */
	public int getPort()
	{
		return serverPort;
	}
	
	
	@Override
	public String toString()
	{
		return getClass().getSimpleName() + "[" + server + "]";
	}
}
