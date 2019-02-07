package lowentry.ue4.classes.sockets.simplification;


import java.util.Iterator;
import java.util.function.Consumer;

import lowentry.ue4.classes.sockets.SimpleSocketClient;
import lowentry.ue4.classes.sockets.SimpleSocketServer;
import lowentry.ue4.classes.sockets.SimpleSocketServerListener;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroSelector;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroServer;


public abstract class SimpleSocketServerMainListener implements SimpleSocketServerListener, Iterable<SimpleSocketClient>
{
	private SimpleSocketServer server;
	private boolean            shouldRestart = false;
	private boolean            shouldStop    = false;
	
	
	// -------------------------------- //
	
	
	@Override
	public final void clientConnected(SimpleSocketServer server, SimpleSocketClient client)
	{
		try
		{
			clientConnected(client);
		}
		catch(Exception e)
		{
			client.disconnect();
			clientErrored(e);
		}
	}
	
	@Override
	public final void clientDisconnected(SimpleSocketServer server, SimpleSocketClient client)
	{
		try
		{
			clientDisconnected(client);
		}
		catch(Exception e)
		{
			clientErrored(e);
		}
	}
	
	@Override
	public final boolean startReceivingPacket(SimpleSocketServer server, SimpleSocketClient client, int bytes)
	{
		try
		{
			return startReceivingPacket(client, bytes);
		}
		catch(Exception e)
		{
			client.disconnect();
			clientErrored(e);
			return false;
		}
	}
	
	@Override
	public final void receivedPacket(SimpleSocketServer server, SimpleSocketClient client, byte[] bytes)
	{
		try
		{
			receivedPacket(client, bytes);
		}
		catch(Exception e)
		{
			client.disconnect();
			clientErrored(e);
		}
	}
	
	
	public abstract void hasStarted();
	public abstract void beforeGracefulShutdown();
	public abstract long getMaxTimeMsForGracefulShutdown();
	public abstract void hasStopped();
	public abstract void serverErrored(Exception e);
	public abstract void clientErrored(Exception e);
	
	public abstract void clientConnected(SimpleSocketClient client);
	public abstract void clientDisconnected(SimpleSocketClient client);
	
	public abstract long getTimeMsBeforeNextTick();
	public abstract void tick();
	
	public abstract boolean startReceivingPacket(SimpleSocketClient client, int bytes);
	public abstract void receivedPacket(SimpleSocketClient client, byte[] bytes);
	
	
	// -------------------------------- //
	
	
	public final void setServer(SimpleSocketServer server)
	{
		this.server = server;
		this.shouldRestart = false;
	}
	
	
	public final void restart()
	{
		shouldRestart = true;
	}
	
	public final void stop()
	{
		shouldStop = true;
	}
	
	
	public boolean getShouldRestart()
	{
		return shouldRestart;
	}
	
	public boolean getShouldStop()
	{
		return shouldStop;
	}
	
	
	// -------------------------------- //
	
	
	/**
	 * Returns an iterator to access all connected clients of this server.
	 */
	@Override
	public Iterator<SimpleSocketClient> iterator()
	{
		return server.iterator();
	}
	
	/**
	 * Performs the given action for each element of the {@code Iterable} until
	 * all elements have been processed or the action throws an exception.
	 * Unless otherwise specified by the implementing class, actions are
	 * performed in the order of iteration (if an iteration order is
	 * specified). Exceptions thrown by the action are relayed to the caller.
	 */
	public void forEachClient(Consumer<SimpleSocketClient> action)
	{
		server.forEach(action);
	}
	
	/**
	 * Returns the amount of connected clients.
	 */
	public int getClientCount()
	{
		return server.getClientCount();
	}
	
	
	/**
	 * Returns the PyroNet object of this wrapper.
	 */
	public PyroServer pyro()
	{
		return server.pyro();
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
		server.execute(runnable);
	}
	
	
	/**
	 * Returns the port this server listens to.
	 */
	public int getPort()
	{
		return server.getPort();
	}
	
	
	@Override
	public String toString()
	{
		return getClass().getSimpleName() + "[" + server + "]";
	}
}
