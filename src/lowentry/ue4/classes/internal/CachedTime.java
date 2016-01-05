package lowentry.ue4.classes.internal;


public class CachedTime
{
	private final static Thread		thread;
	
	private static volatile long	currentTimeMillis	= System.currentTimeMillis();
	private static volatile long	nanoTime			= System.nanoTime();
	
	
	static
	{
		thread = new Thread(new Runnable()
		{
			@Override
			public void run()
			{
				{
					while(true)
					{
						currentTimeMillis = System.currentTimeMillis();
						nanoTime = System.nanoTime();
						try
						{
							Thread.sleep(10);
						}
						catch(InterruptedException e)
						{
						}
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
}
