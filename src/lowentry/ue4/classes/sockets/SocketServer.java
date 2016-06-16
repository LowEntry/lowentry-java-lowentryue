package lowentry.ue4.classes.sockets;


import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Consumer;

import lowentry.ue4.classes.internal.CachedTime;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroClient;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroSelector;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroServer;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.events.PyroServerListener;


public class SocketServer implements Iterable<SocketClient>
{
	private static final int									NEW_CONNECTIONS_QUEUE_SIZE				= 500;
	
	
	protected final PyroServer									server;
	protected final List<SocketClient>							clients									= new ArrayList<SocketClient>();
	
	protected final SocketServerListener						socketListener;
	
	protected long												lastHandshakingClientHandlerValidation	= CachedTime.nanoTime();
	protected final LinkedHashSet<SocketServerClientHandler>	handshakingClientHandlers				= new LinkedHashSet<SocketServerClientHandler>();
	
	protected final ByteBuffer									clientDataBuffer						= ByteBuffer.allocateDirect(PyroSelector.BUFFER_SIZE);
	
	
	public SocketServer(int port, SocketServerListener listener) throws Throwable
	{
		this.socketListener = listener;
		PyroSelector selector = new PyroSelector();
		server = selector.listen(port, NEW_CONNECTIONS_QUEUE_SIZE);
		setupListeners();
	}
	
	public SocketServer(String host, int port, SocketServerListener listener) throws Throwable
	{
		this.socketListener = listener;
		PyroSelector selector = new PyroSelector();
		server = selector.listen(new InetSocketAddress(host, port), NEW_CONNECTIONS_QUEUE_SIZE);
		setupListeners();
	}
	
	public SocketServer(InetSocketAddress end, SocketServerListener listener) throws Throwable
	{
		this.socketListener = listener;
		PyroSelector selector = new PyroSelector();
		server = selector.listen(end, NEW_CONNECTIONS_QUEUE_SIZE);
		setupListeners();
	}
	
	
	protected void setupListeners()
	{
		server.setListener(new PyroServerListener()
		{
			@Override
			public void acceptedClient(final PyroClient client)
			{
				try
				{
					client.setKeepAlive(true);
					client.setLinger(false, 0);
				}
				catch(Throwable e)
				{
				}
				
				SocketServer socketServer = SocketServer.this;
				SocketClient socketClient = new SocketClient(socketServer, client);
				SocketServerClientHandler clientHandler = new SocketServerClientHandler(socketListener, socketServer, socketClient);
				client.setListener(clientHandler);
				clientHandler.connectedClient(client);
			}
		});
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
	public void listen(long eventTimeout)
	{
		server.selector().checkThread();
		
		if(eventTimeout <= 20) // too small for CachedTime.nanoTime()
		{
			pyroListen(eventTimeout);
			handleHandshakingTimeouts();
			return;
		}
		
		long startTime = CachedTime.nanoTime();
		pyroListen(eventTimeout);
		long timeSpend = (CachedTime.nanoTime() - startTime) / 1000000L;
		while(timeSpend < eventTimeout)
		{
			pyroListen(eventTimeout - timeSpend);
			timeSpend = (CachedTime.nanoTime() - startTime) / 1000000L;
		}
		
		handleHandshakingTimeouts();
	}
	private void pyroListen(long eventTimeout)
	{
		try
		{
			server.selector().select(eventTimeout);
		}
		catch(Throwable e)
		{
		}
	}
	
	
	/**
	 * Takes care of clients that won't handshake.
	 */
	protected void handleHandshakingTimeouts()
	{
		long time = CachedTime.nanoTime();
		if((time - lastHandshakingClientHandlerValidation) < 5000000000L) // 5 seconds
		{
			return;
		}
		lastHandshakingClientHandlerValidation = time;
		
		for(Iterator<SocketServerClientHandler> iterator = handshakingClientHandlers.iterator(); iterator.hasNext();)
		{
			SocketServerClientHandler clientHandler = iterator.next();
			if((time - clientHandler.handshakingStartTime) < 15000000000L) // 15 seconds
			{
				// this is the oldest clientHandler
				// if this didn't timeout, the others didn't either
				return;
			}
			iterator.remove();
			clientHandler.disconnect();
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
			catch(IOException e)
			{
			}
		}
		else
		{
			server.selector().scheduleTask(new Runnable()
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
	}
	
	/**
	 * Closes the server socket. Calls {@link SocketClient#disconnect()} on every open connection.
	 */
	public void terminate()
	{
		if(server.selector().isNetworkThread())
		{
			try
			{
				server.close();
			}
			catch(IOException e)
			{
			}
			
			for(SocketClient client : this)
			{
				client.disconnect();
			}
		}
		else
		{
			server.selector().scheduleTask(new Runnable()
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
					
					for(SocketClient client : SocketServer.this)
					{
						client.disconnect();
					}
				}
			});
		}
	}
	
	/**
	 * Closes the server socket. Calls {@link SocketClient#disconnectImmediately()} on every open connection.
	 */
	public void terminateImmediately()
	{
		if(server.selector().isNetworkThread())
		{
			try
			{
				server.close();
			}
			catch(IOException e)
			{
			}
			
			for(SocketClient client : this)
			{
				client.disconnectImmediately();
			}
		}
		else
		{
			server.selector().scheduleTask(new Runnable()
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
					
					for(SocketClient client : SocketServer.this)
					{
						client.disconnectImmediately();
					}
				}
			});
		}
	}
	
	
	/**
	 * Returns an iterator to access all connected clients of this server.
	 */
	@Override
	public Iterator<SocketClient> iterator()
	{
		List<SocketClient> copy = new ArrayList<SocketClient>();
		synchronized(clients)
		{
			copy.addAll(clients);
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
	public void forEachClient(Consumer<SocketClient> action)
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
	public void execute(Runnable runnable)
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
	
	
	@Override
	public String toString()
	{
		return server.toString();
	}
}
