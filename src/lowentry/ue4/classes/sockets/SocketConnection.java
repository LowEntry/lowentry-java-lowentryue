package lowentry.ue4.classes.sockets;


import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.Map.Entry;

import lowentry.ue4.classes.internal.CachedTime;
import lowentry.ue4.classes.sockets.SocketConnectionHandler.ConnectingStage;
import lowentry.ue4.classes.sockets.SocketTasks.CanceledLatentFunctionCallListener;
import lowentry.ue4.classes.sockets.SocketTasks.FailedFunctionCallListener;
import lowentry.ue4.classes.sockets.SocketTasks.FailedLatentFunctionCallListener;
import lowentry.ue4.classes.sockets.SocketTasks.ReceivedResponseFunctionCallListener;
import lowentry.ue4.classes.sockets.SocketTasks.ReceivedResponseLatentFunctionCallListener;
import lowentry.ue4.library.LowEntry;
import lowentry.ue4.libs.pyronet.craterstudio.util.concur.SimpleBlockingQueue;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroClient;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroException;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroSelector;


public class SocketConnection
{
	protected static class InternalFunctionCall
	{
		FunctionCallListener	listener;
		long					timeoutTime;
	};
	
	public static interface FunctionCallListener
	{
		public void receivedResponse(final SocketConnection connection, final byte[] bytes);
		public void failed(final SocketConnection connection);
	};
	
	
	protected static class InternalLatentFunctionCall
	{
		LatentFunctionCall			latentAction;
		LatentFunctionCallListener	listener;
		long						timeoutTime;
	};
	
	public static interface LatentFunctionCallListener
	{
		public void receivedResponse(final SocketConnection connection, final byte[] bytes);
		public void canceled(final SocketConnection connection);
		public void failed(final SocketConnection connection);
	};
	
	
	protected final PyroSelector								selector;
	protected final InetSocketAddress							address;
	protected final SocketConnectionListener					socketListener;
	
	protected final SimpleBlockingQueue<Runnable>				tasks;
	
	protected PyroClient										connection;
	protected volatile Object									attachment;
	protected boolean											isDisconnecting;
	
	protected int												nextFunctionCallId				= 0;
	protected final HashMap<Integer,InternalFunctionCall>		functionCalls					= new HashMap<Integer,InternalFunctionCall>();
	
	protected int												nextLatentFunctionCallId		= 0;
	protected final HashMap<Integer,InternalLatentFunctionCall>	latentFunctionCalls				= new HashMap<Integer,InternalLatentFunctionCall>();
	
	protected long												lastFunctionCallTimeoutCheck	= CachedTime.nanoTime();
	
	
	public SocketConnection(String host, int port, SocketConnectionListener listener)
	{
		this.socketListener = listener;
		this.tasks = null;
		selector = new PyroSelector();
		address = new InetSocketAddress(host, port);
	}
	
	public SocketConnection(InetSocketAddress end, SocketConnectionListener listener)
	{
		this.socketListener = listener;
		this.tasks = null;
		selector = new PyroSelector();
		address = end;
	}
	
	
	public SocketConnection(String host, int port, SocketConnectionListener listener, SimpleBlockingQueue<Runnable> tasks)
	{
		this.socketListener = listener;
		this.tasks = tasks;
		selector = new PyroSelector();
		address = new InetSocketAddress(host, port);
	}
	
	public SocketConnection(InetSocketAddress end, SocketConnectionListener listener, SimpleBlockingQueue<Runnable> tasks)
	{
		this.socketListener = listener;
		this.tasks = tasks;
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
		selector.checkThread();
		
		if(connection != null)
		{
			connection.shutdown();
			connection = null;
		}
		failAllFunctionCalls();
		
		try
		{
			isDisconnecting = false;
			
			connection = selector.connect(address);
			SocketConnectionHandler listener = setupListeners();
			if(listener == null)
			{
				return false;
			}
			
			while(listener.connectingStage == ConnectingStage.WAITING)
			{
				listen(1);
			}
			if((listener.connectingStage == ConnectingStage.UNCONNECTABLE) || connection.isDisconnected())
			{
				connection.shutdown();
				connection = null;
				return false;
			}
			
			connection.setKeepAlive(true);
			connection.setLinger(false, 0);
			
			connection.write(ByteBuffer.wrap(new byte[]{13, 10, 13, 10})); // \r\n\r\n
			
			if(isConnected())
			{
				listener.callConnected();
			}
		}
		catch(Throwable e)
		{
			connection.shutdown();
			connection = null;
			return false;
		}
		return true;
	}
	
	protected SocketConnectionHandler setupListeners()
	{
		if(connection == null)
		{
			return null;
		}
		SocketConnectionHandler handler = new SocketConnectionHandler(socketListener, this);
		connection.setListener(handler);
		return handler;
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
		selector.checkThread();
		
		if(eventTimeout <= 20) // too small for CachedTime.nanoTime()
		{
			pyroListen(eventTimeout);
			handleFunctionCallTimeouts();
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
		
		handleFunctionCallTimeouts();
	}
	private void pyroListen(long eventTimeout)
	{
		try
		{
			selector.select(eventTimeout);
		}
		catch(Throwable e)
		{
		}
	}
	
	
	protected void threadSafeFailedFunctionCall(FunctionCallListener listener)
	{
		if(tasks == null)
		{
			if(selector.isNetworkThread())
			{
				listener.failed(this);
			}
			else
			{
				selector.scheduleTask(new FailedFunctionCallListener(listener, this));
			}
		}
		else
		{
			tasks.put(new FailedFunctionCallListener(listener, this));
		}
	}
	protected void failedFunctionCall(FunctionCallListener listener)
	{
		if(tasks == null)
		{
			listener.failed(this);
		}
		else
		{
			tasks.put(new FailedFunctionCallListener(listener, this));
		}
	}
	protected void receivedResponseFunctionCall(FunctionCallListener listener, byte[] bytes)
	{
		if(tasks == null)
		{
			listener.receivedResponse(this, bytes);
		}
		else
		{
			tasks.put(new ReceivedResponseFunctionCallListener(listener, this, bytes));
		}
	}
	
	
	protected void threadSafeFailedLatentFunctionCall(LatentFunctionCallListener listener)
	{
		if(tasks == null)
		{
			if(selector.isNetworkThread())
			{
				listener.failed(this);
			}
			else
			{
				selector.scheduleTask(new FailedLatentFunctionCallListener(listener, this));
			}
		}
		else
		{
			tasks.put(new FailedLatentFunctionCallListener(listener, this));
		}
	}
	protected void threadSafeCanceledLatentFunctionCall(LatentFunctionCallListener listener)
	{
		if(tasks == null)
		{
			if(selector.isNetworkThread())
			{
				listener.canceled(this);
			}
			else
			{
				selector.scheduleTask(new CanceledLatentFunctionCallListener(listener, this));
			}
		}
		else
		{
			tasks.put(new CanceledLatentFunctionCallListener(listener, this));
		}
	}
	protected void failedLatentFunctionCall(LatentFunctionCallListener listener)
	{
		if(tasks == null)
		{
			listener.failed(this);
		}
		else
		{
			tasks.put(new FailedLatentFunctionCallListener(listener, this));
		}
	}
	protected void canceledLatentFunctionCall(LatentFunctionCallListener listener)
	{
		if(tasks == null)
		{
			listener.canceled(this);
		}
		else
		{
			tasks.put(new CanceledLatentFunctionCallListener(listener, this));
		}
	}
	protected void receivedResponseLatentFunctionCall(LatentFunctionCallListener listener, byte[] bytes)
	{
		if(tasks == null)
		{
			listener.receivedResponse(this, bytes);
		}
		else
		{
			tasks.put(new ReceivedResponseLatentFunctionCallListener(listener, this, bytes));
		}
	}
	
	
	/**
	 * Takes care of the timeout functionality of the function calls.
	 */
	protected void handleFunctionCallTimeouts()
	{
		long time = CachedTime.nanoTime();
		if((time - lastFunctionCallTimeoutCheck) < 1000000000L) // 1 second
		{
			return;
		}
		lastFunctionCallTimeoutCheck = time;
		
		
		{// function calls >>
			LinkedList<FunctionCallListener> functionCallListeners = new LinkedList<FunctionCallListener>();
			synchronized(functionCalls)
			{
				for(Iterator<Entry<Integer,InternalFunctionCall>> iterator = functionCalls.entrySet().iterator(); iterator.hasNext();)
				{
					Entry<Integer,InternalFunctionCall> entry = iterator.next();
					InternalFunctionCall functionCall = entry.getValue();
					if((time - functionCall.timeoutTime) >= 0)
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
				failedFunctionCall(listener);
			}
		}// function calls <<
		
		
		{// latent function calls >>
			LinkedList<InternalLatentFunctionCall> functionCallListeners = new LinkedList<InternalLatentFunctionCall>();
			synchronized(latentFunctionCalls)
			{
				for(Iterator<Entry<Integer,InternalLatentFunctionCall>> iterator = latentFunctionCalls.entrySet().iterator(); iterator.hasNext();)
				{
					Entry<Integer,InternalLatentFunctionCall> entry = iterator.next();
					InternalLatentFunctionCall functionCall = entry.getValue();
					if((time - functionCall.timeoutTime) >= 0)
					{
						iterator.remove();
						if(functionCall.listener != null)
						{
							functionCallListeners.add(functionCall);
						}
					}
				}
			}
			for(InternalLatentFunctionCall functionCall : functionCallListeners)
			{
				if(functionCall.latentAction != null)
				{
					functionCall.latentAction.canceledByTimeout();
				}
				if(functionCall.listener != null)
				{
					failedLatentFunctionCall(functionCall.listener);
				}
			}
		}// latent function calls <<
	}
	
	/**
	 * Fails all remaining function calls.
	 */
	public void failAllFunctionCalls()
	{
		{// function calls >>
			LinkedList<FunctionCallListener> functionCallListeners = new LinkedList<FunctionCallListener>();
			synchronized(functionCalls)
			{
				for(Iterator<Entry<Integer,InternalFunctionCall>> iterator = functionCalls.entrySet().iterator(); iterator.hasNext();)
				{
					Entry<Integer,InternalFunctionCall> entry = iterator.next();
					InternalFunctionCall functionCall = entry.getValue();
					if(functionCall.listener != null)
					{
						functionCallListeners.add(functionCall.listener);
					}
				}
				functionCalls.clear();
			}
			for(FunctionCallListener listener : functionCallListeners)
			{
				failedFunctionCall(listener);
			}
		}// function calls <<
		
		
		{// latent function calls >>
			LinkedList<InternalLatentFunctionCall> functionCallListeners = new LinkedList<InternalLatentFunctionCall>();
			synchronized(latentFunctionCalls)
			{
				for(Iterator<Entry<Integer,InternalLatentFunctionCall>> iterator = latentFunctionCalls.entrySet().iterator(); iterator.hasNext();)
				{
					Entry<Integer,InternalLatentFunctionCall> entry = iterator.next();
					InternalLatentFunctionCall functionCall = entry.getValue();
					if(functionCall.listener != null)
					{
						functionCallListeners.add(functionCall);
					}
				}
				latentFunctionCalls.clear();
			}
			for(InternalLatentFunctionCall functionCall : functionCallListeners)
			{
				if(functionCall.latentAction != null)
				{
					functionCall.latentAction.canceledByDisconnecting();
				}
				if(functionCall.listener != null)
				{
					failedLatentFunctionCall(functionCall.listener);
				}
			}
		}// latent function calls <<
	}
	
	
	/**
	 * Returns the next unused function call id.
	 */
	protected int reserveFunctionCallId(InternalFunctionCall functionCall)
	{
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
					int functionCallId = nextFunctionCallId;
					functionCalls.put(functionCallId, functionCall);
					return functionCallId;
				}
			}
		}
	}
	
	/**
	 * Returns the next unused latent function call id.
	 */
	protected int reserveLatentFunctionCallId(InternalLatentFunctionCall functionCall)
	{
		synchronized(latentFunctionCalls)
		{
			while(true)
			{
				if(nextLatentFunctionCallId >= Integer.MAX_VALUE)
				{
					nextLatentFunctionCallId = 0;
				}
				nextLatentFunctionCallId++;
				if(!latentFunctionCalls.containsKey(nextLatentFunctionCallId))
				{
					int functionCallId = nextLatentFunctionCallId;
					latentFunctionCalls.put(functionCallId, functionCall);
					return functionCallId;
				}
			}
		}
	}
	
	
	/**
	 * Attach any object to the connection, for example to store session information.<br>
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
		return (T) attachment;
	}
	
	/**
	 * Returns true if the connection has an attachment.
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
		if(connection == null)
		{
			return null;
		}
		return connection.getLocalAddress();
	}
	
	/**
	 * Returns the remote socket address (host and port), can return null.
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
	public void sendMessage(final byte[]... bytes)
	{
		sendMessage(LowEntry.mergeBytes(bytes));
	}
	/**
	 * Will enqueue the bytes to send them.
	 */
	public void sendMessage(final byte[] bytes)
	{
		final byte[] b = ((bytes == null) ? new byte[0] : bytes);
		if(selector.isNetworkThread())
		{
			sendMessageCode(b);
		}
		else
		{
			selector.scheduleTask(new Runnable()
			{
				@Override
				public void run()
				{
					sendMessageCode(b);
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
		
		ByteBuffer buffer = ByteBuffer.allocate(1 + SocketFunctions.uintByteCount(bytes.length));
		buffer.put(SocketMessageType.MESSAGE);
		SocketFunctions.putUint(buffer, bytes.length);
		buffer.flip();
		
		try
		{
			connection.write(buffer);
			if(bytes.length > 0)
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
		final byte[] b = ((bytes == null) ? new byte[0] : bytes);
		if(selector.isNetworkThread())
		{
			sendFunctionCallCode(b, timeout, functionCallListener);
		}
		else
		{
			selector.scheduleTask(new Runnable()
			{
				@Override
				public void run()
				{
					sendFunctionCallCode(b, timeout, functionCallListener);
				}
			});
		}
	}
	protected void sendFunctionCallCode(final byte[] bytes, final float timeout, final FunctionCallListener functionCallListener)
	{
		if(!isConnected())
		{
			threadSafeFailedFunctionCall(functionCallListener);
			return;
		}
		
		
		InternalFunctionCall functionCall = new InternalFunctionCall();
		functionCall.listener = functionCallListener;
		functionCall.timeoutTime = CachedTime.nanoTime() + (long) (timeout * 1000000000.0);
		
		int functionCallId = reserveFunctionCallId(functionCall);
		
		
		ByteBuffer buffer = ByteBuffer.allocate(1 + SocketFunctions.uintByteCount(functionCallId) + SocketFunctions.uintByteCount(bytes.length));
		buffer.put(SocketMessageType.FUNCTION_CALL);
		SocketFunctions.putUint(buffer, functionCallId);
		SocketFunctions.putUint(buffer, bytes.length);
		buffer.flip();
		
		try
		{
			connection.write(buffer);
			if(bytes.length > 0)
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
	public LatentFunctionCall sendLatentFunctionCall(final byte[] bytes, final LatentFunctionCallListener functionCallListener)
	{
		return sendLatentFunctionCall(30, bytes, functionCallListener);
	}
	
	/**
	 * Will enqueue the bytes to send them.<br>
	 * <br>
	 * Timeout is the timeout in seconds.
	 */
	public LatentFunctionCall sendLatentFunctionCall(final float timeout, final byte[] bytes, final LatentFunctionCallListener functionCallListener)
	{
		final LatentFunctionCall latentAction = new LatentFunctionCall(this);
		latentAction.listener = functionCallListener;
		
		InternalLatentFunctionCall functionCall = new InternalLatentFunctionCall();
		functionCall.latentAction = latentAction;
		functionCall.listener = functionCallListener;
		functionCall.timeoutTime = CachedTime.nanoTime() + (long) (timeout * 1000000000.0);
		
		latentAction.functionCallId = reserveLatentFunctionCallId(functionCall);
		
		{// send latent function call >>
			final byte[] b = ((bytes == null) ? new byte[0] : bytes);
			if(selector.isNetworkThread())
			{
				sendLatentFunctionCallCode(latentAction, b, timeout, functionCallListener);
			}
			else
			{
				selector.scheduleTask(new Runnable()
				{
					@Override
					public void run()
					{
						sendLatentFunctionCallCode(latentAction, b, timeout, functionCallListener);
					}
				});
			}
		}// send latent function call <<
		
		return latentAction;
	}
	protected void sendLatentFunctionCallCode(final LatentFunctionCall latentAction, final byte[] bytes, final float timeout, final LatentFunctionCallListener functionCallListener)
	{
		if(latentAction.isDone() || latentAction.isCanceled() || latentAction.isFailed())
		{
			return;
		}
		if(!isConnected())
		{
			threadSafeFailedLatentFunctionCall(functionCallListener);
			latentAction.canceledByDisconnecting();
			return;
		}
		
		ByteBuffer buffer = ByteBuffer.allocate(1 + SocketFunctions.uintByteCount(latentAction.functionCallId) + SocketFunctions.uintByteCount(bytes.length));
		buffer.put(SocketMessageType.LATENT_FUNCTION_CALL);
		SocketFunctions.putUint(buffer, latentAction.functionCallId);
		SocketFunctions.putUint(buffer, bytes.length);
		buffer.flip();
		
		try
		{
			connection.write(buffer);
			if(bytes.length > 0)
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
	protected void sendLatentFunctionCallCancel(final int functionCallId)
	{
		if(selector.isNetworkThread())
		{
			sendLatentFunctionCallCancelCode(functionCallId);
		}
		else
		{
			selector.scheduleTask(new Runnable()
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
		
		ByteBuffer buffer = ByteBuffer.allocate(1 + SocketFunctions.uintByteCount(functionCallId));
		buffer.put(SocketMessageType.LATENT_FUNCTION_CALL_CANCELED);
		SocketFunctions.putUint(buffer, functionCallId);
		buffer.flip();
		
		try
		{
			connection.write(buffer);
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
		if(selector.isNetworkThread())
		{
			if(isDisconnecting)
			{
				return;
			}
			isDisconnecting = true;
			
			selector.scheduleTask(new Runnable()
			{
				@Override
				public void run()
				{
					if(connection != null)
					{
						connection.shutdown();
						connection = null;
					}
				}
			});
		}
		else
		{
			selector.scheduleTask(new Runnable()
			{
				@Override
				public void run()
				{
					if(isDisconnecting)
					{
						return;
					}
					isDisconnecting = true;
					
					if(connection != null)
					{
						connection.shutdown();
						connection = null;
					}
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
		if(selector.isNetworkThread())
		{
			if(isDisconnecting)
			{
				return;
			}
			isDisconnecting = true;
			
			selector.scheduleTask(new Runnable()
			{
				@Override
				public void run()
				{
					if(connection != null)
					{
						connection.dropConnection();
						connection = null;
					}
				}
			});
		}
		else
		{
			selector.scheduleTask(new Runnable()
			{
				@Override
				public void run()
				{
					if(isDisconnecting)
					{
						return;
					}
					isDisconnecting = true;
					
					if(connection != null)
					{
						connection.dropConnection();
						connection = null;
					}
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
		selector.checkThread();
		return (!isDisconnecting && (connection != null) && !connection.isDisconnected());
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
	
	/**
	 * Returns true if this is the thread this object was created in.
	 */
	public boolean isNetworkThread()
	{
		return selector.isNetworkThread();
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
