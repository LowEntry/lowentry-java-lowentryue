package lowentry.ue4.classes.sockets;


import java.util.HashMap;


public class LatentResponse
{
	protected final HashMap<Integer,LatentResponse>	latentResponses;
	protected final SocketClient					socketClient;
	protected final int								functionCallId;
	
	protected final Object							synchronizer	= new Object();
	
	protected boolean								canceled		= false;
	protected boolean								done			= false;
	
	protected volatile Runnable						onCanceled		= null;
	
	
	public LatentResponse(HashMap<Integer,LatentResponse> latentResponses, SocketClient socketClient, int functionCallId)
	{
		this.latentResponses = latentResponses;
		this.socketClient = socketClient;
		this.functionCallId = functionCallId;
		
		addToHashMap();
	}
	
	
	protected void addToHashMap()
	{
		synchronized(latentResponses)
		{
			latentResponses.put(functionCallId, this);
		}
	}
	
	protected void removeFromHashMap()
	{
		synchronized(latentResponses)
		{
			latentResponses.remove(functionCallId);
		}
	}
	
	
	/**
	 * Cancels the latent function call.
	 */
	public void cancel()
	{
		boolean changed = false;
		synchronized(synchronizer)
		{
			if(!done && !canceled)
			{
				canceled = true;
				changed = true;
			}
		}
		if(changed)
		{
			removeFromHashMap();
			try
			{
				Runnable code = onCanceled;
				if(code != null)
				{
					socketClient.execute(code);
				}
			}
			catch(Throwable e)
			{
				e.printStackTrace();
			}
			socketClient.sendLatentFunctionCallCancel(functionCallId);
		}
	}
	
	/**
	 * Sends a return packet.
	 */
	public void done(byte[] bytes)
	{
		boolean changed = false;
		synchronized(synchronizer)
		{
			if(!done && !canceled)
			{
				done = true;
				changed = true;
			}
		}
		if(changed)
		{
			removeFromHashMap();
			socketClient.sendLatentFunctionCallResponse(functionCallId, bytes);
		}
	}
	
	
	/**
	 * Cancels the latent function call.
	 */
	protected void canceledByClient()
	{
		boolean changed = false;
		synchronized(synchronizer)
		{
			if(!done && !canceled)
			{
				canceled = true;
				changed = true;
			}
		}
		if(changed)
		{
			try
			{
				Runnable code = onCanceled;
				if(code != null)
				{
					socketClient.execute(code);
				}
			}
			catch(Throwable e)
			{
				e.printStackTrace();
			}
		}
	}
	
	/**
	 * Cancels the latent function call.
	 */
	protected void canceledByDisconnecting()
	{
		boolean changed = false;
		synchronized(synchronizer)
		{
			if(!done && !canceled)
			{
				canceled = true;
				changed = true;
			}
		}
		if(changed)
		{
			try
			{
				Runnable code = onCanceled;
				if(code != null)
				{
					socketClient.execute(code);
				}
			}
			catch(Throwable e)
			{
				e.printStackTrace();
			}
		}
	}
	
	
	/**
	 * Returns true if a cancel packet has been sent, or if a cancel packet has been received.
	 */
	public boolean isCanceled()
	{
		synchronized(synchronizer)
		{
			return canceled;
		}
	}
	
	/**
	 * Returns true if a return packet has been sent.
	 */
	public boolean isDone()
	{
		synchronized(synchronizer)
		{
			return done;
		}
	}
	
	
	/**
	 * Execute the given Runnable when the latent function call is canceled.
	 */
	public void setOnCanceled(Runnable code)
	{
		this.onCanceled = code;
	}
}
