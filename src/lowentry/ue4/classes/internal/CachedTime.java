package lowentry.ue4.classes.internal;


public class CachedTime
{
	private final static Thread		thread;
	
	private static final long		START_TIME_NANOS	= System.nanoTime();
	
	private static volatile long	currentTimeMillis	= System.currentTimeMillis();
	private static volatile long	nanoTime			= System.nanoTime();
	private static volatile long	millisSinceStart	= 0;
	
	
	static
	{
		thread = new Thread(new Runnable()
		{
			@Override
			public void run()
			{
				while(true)
				{
					currentTimeMillis = System.currentTimeMillis();
					nanoTime = System.nanoTime();
					millisSinceStart = (nanoTime - START_TIME_NANOS) / 1000000L;
					try
					{
						Thread.sleep(10);
					}
					catch(InterruptedException e)
					{
					}
				}
			}
		}, "Cached-Time-Updater-Thread");
		
		thread.setPriority(Thread.MAX_PRIORITY);
		thread.setDaemon(true);
		thread.start();
	}
	
	
	/**
	 * Returns a cached System.currentTimeMillis() value.<br>
	 * <br>
	 * The cached value updates after every Thread.sleep(10).<br>
	 */
	public static long currentTimeMillis()
	{
		return currentTimeMillis;
	}
	
	/**
	 * Returns a cached System.nanoTime() value.<br>
	 * <br>
	 * The cached value updates after every Thread.sleep(10).<br>
	 */
	public static long nanoTime()
	{
		return nanoTime;
	}
	
	/**
	 * Returns the amount of milliseconds that have elapsed since the beginning of this application.<br>
	 * <br>
	 * This value is cached and updates after every Thread.sleep(10).
	 */
	public static long millisSinceStart()
	{
		return millisSinceStart;
	}
}
