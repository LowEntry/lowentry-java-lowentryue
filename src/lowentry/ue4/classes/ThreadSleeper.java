package lowentry.ue4.classes;


/**
 * Makes it easier to sleep and wakeup threads.<br>
 * <br>
 * PS: Everything in this class is thread-safe.
 */
public class ThreadSleeper
{
	public final Object	object	= new Object();
	
	
	/**
	 * Sleeps until wakeup has been called.
	 */
	public void sleep()
	{
		synchronized(object)
		{
			try
			{
				object.wait();
			}
			catch(Throwable e)
			{
			}
		}
	}
	
	/**
	 * Sleeps for the given ms, or until wakeup has been called.
	 */
	public void sleep(long ms)
	{
		synchronized(object)
		{
			try
			{
				object.wait(ms);
			}
			catch(Throwable e)
			{
			}
		}
	}
	
	/**
	 * Sleeps for the given ms and nanos, or until wakeup has been called.
	 */
	public void sleep(long ms, int nanos)
	{
		synchronized(object)
		{
			try
			{
				object.wait(ms, nanos);
			}
			catch(Throwable e)
			{
			}
		}
	}
	
	
	/**
	 * Wakes up every sleep.
	 */
	public void wakeup()
	{
		synchronized(object)
		{
			try
			{
				object.notifyAll();
			}
			catch(Throwable e)
			{
			}
		}
	}
	
	/**
	 * Wakes up a single sleep.
	 */
	public void wakeupOnlyOne()
	{
		synchronized(object)
		{
			try
			{
				object.notify();
			}
			catch(Throwable e)
			{
			}
		}
	}
}
