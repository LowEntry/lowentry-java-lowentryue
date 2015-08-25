package lowentry.ue4.classes;


import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

import jawnae.pyronet.PyroClient;
import jawnae.pyronet.PyroSelector;
import jawnae.pyronet.PyroServer;
import jawnae.pyronet.events.PyroServerListener;


public class SocketServer implements Iterable<SocketClient>
{
	protected static enum ReceivingStage
	{
		RECEIVE_TYPE, RECEIVE_FUNCTION_CALL_ID, RECEIVE_PACKET_SIZE, RECEIVE_PACKET
	};
	
	
	protected final PyroServer				server;
	protected final List<SocketClient>		clients	= new ArrayList<SocketClient>();
	
	protected final SocketServerListener	socketListener;
	
	protected final AtomicLong				time	= new AtomicLong(System.nanoTime() / 1000000);
	
	
	public SocketServer(int port, SocketServerListener listener) throws Throwable
	{
		this.socketListener = listener;
		PyroSelector selector = new PyroSelector();
		server = selector.listen(port);
		setupListeners();
	}
	
	public SocketServer(String host, int port, SocketServerListener listener) throws Throwable
	{
		this.socketListener = listener;
		PyroSelector selector = new PyroSelector();
		server = selector.listen(new InetSocketAddress(host, port));
		setupListeners();
	}
	
	public SocketServer(InetSocketAddress end, SocketServerListener listener) throws Throwable
	{
		this.socketListener = listener;
		PyroSelector selector = new PyroSelector();
		server = selector.listen(end);
		setupListeners();
	}
	
	public SocketServer(InetSocketAddress end, int backlog, SocketServerListener listener) throws Throwable
	{
		this.socketListener = listener;
		PyroSelector selector = new PyroSelector();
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
					client.setKeepAlive(true);
					client.setLinger(false, 0);
				}
				catch(Throwable e)
				{
				}
				
				SocketServer socketServer = SocketServer.this;
				SocketClient socketClient = new SocketClient(socketServer, client);
				SocketServerClientHandler clientHandler = new SocketServerClientHandler(socketListener, socketServer, socketClient);
				client.addListener(clientHandler);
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
		updateTime();
		try
		{
			server.selector().select(eventTimeout);
		}
		catch(Throwable e)
		{
		}
	}
	
	
	/**
	 * Updates the time() value.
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
			
			for(PyroClient client : server)
			{
				client.shutdown();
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
					
					for(PyroClient client : server)
					{
						client.shutdown();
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
			
			for(PyroClient client : server)
			{
				client.dropConnection();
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
					
					for(PyroClient client : server)
					{
						client.dropConnection();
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
