package lowentry.ue4.classes.sockets.simplification;


import java.io.File;
import java.io.FileWriter;
import java.util.concurrent.atomic.AtomicBoolean;

import lowentry.ue4.classes.internal.FilePath;
import lowentry.ue4.classes.sockets.SimpleSocketServer;
import lowentry.ue4.library.LowEntry;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroException;


public abstract class SimpleSocketServerMain
{
	private final static long MAX_TICK_TIME            = 100;
	private final static long TIME_BETWEEN_FILE_CHECKS = 1000;
	
	
	public static void run(final SimpleSocketServerMainListener listener, final int port) throws Throwable
	{
		if(!listener.isNetworkThread())
		{
			throw new PyroException("the listener was not created in the same thread as the thread that called SimpleSocketServerMain.run()");
		}
		
		final File FILE_STATUS_IS_RUNNING = FilePath.getAsFile(listener.getClass(), "_STATUS__IS_RUNNING_");
		final File FILE_ACTION_SHUTDOWN = FilePath.getAsFile(listener.getClass(), "_ACTION__SHUTDOWN_");
		
		try
		{
			FILE_STATUS_IS_RUNNING.deleteOnExit();
			FILE_ACTION_SHUTDOWN.deleteOnExit();
			
			FILE_STATUS_IS_RUNNING.createNewFile();
			FILE_ACTION_SHUTDOWN.createNewFile();
			
			try(FileWriter writer = new FileWriter(FILE_STATUS_IS_RUNNING, false))
			{
				writer.write(ProcessHandle.current().pid() + "");
			}
			
			final AtomicBoolean FILE_STATUS_IS_RUNNING_EXISTS = new AtomicBoolean(true);
			final AtomicBoolean FILE_ACTION_SHUTDOWN_EXISTS = new AtomicBoolean(true);
			final Thread FILE_CHECKING_THREAD = new Thread(new Runnable()
			{
				@Override
				public void run()
				{
					while(true)
					{
						try
						{
							try
							{
								FILE_STATUS_IS_RUNNING_EXISTS.set(FILE_STATUS_IS_RUNNING.exists());
							}
							catch(Exception e)
							{
							}
							
							try
							{
								FILE_ACTION_SHUTDOWN_EXISTS.set(FILE_ACTION_SHUTDOWN.exists());
							}
							catch(Exception e)
							{
							}
							
							LowEntry.sleep(TIME_BETWEEN_FILE_CHECKS);
						}
						catch(Throwable e)
						{
							FILE_STATUS_IS_RUNNING_EXISTS.set(false);
							FILE_ACTION_SHUTDOWN_EXISTS.set(false);
							throw e;
						}
					}
				}
			});
			FILE_CHECKING_THREAD.setDaemon(true);
			FILE_CHECKING_THREAD.start();
			
			SimpleSocketServer server = null;
			boolean shutdown = false;
			while(!shutdown)
			{
				try
				{
					try
					{
						if(server != null)
						{
							try
							{
								server.terminateImmediately();
								server = null;
							}
							catch(Exception e)
							{
							}
						}
						
						server = new SimpleSocketServer(true, port, listener);
						listener.setServer(server);
						listener.executePendingTasks();
						listener.hasStarted();
						
						long time = LowEntry.millis();
						long timeMsBeforeNextTick = listener.getTimeMsBeforeNextTick();
						long timeMsBeforeNextFileCheck = TIME_BETWEEN_FILE_CHECKS;
						while(true)
						{
							server.listen(Math.min(timeMsBeforeNextTick, MAX_TICK_TIME));
							listener.executePendingTasks();
							
							long time2 = LowEntry.millis();
							timeMsBeforeNextTick -= (time2 - time);
							timeMsBeforeNextFileCheck -= (time2 - time);
							time = time2;
							
							if(timeMsBeforeNextTick <= 10)
							{
								try
								{
									listener.tick();
								}
								catch(Exception e)
								{
									listener.serverErrored(e);
								}
								timeMsBeforeNextTick += listener.getTimeMsBeforeNextTick();
							}
							
							if(timeMsBeforeNextFileCheck <= 10)
							{
								try
								{
									if(!FILE_STATUS_IS_RUNNING_EXISTS.get())
									{
										return;
									}
								}
								catch(Exception e)
								{
								}
								try
								{
									shutdown |= !FILE_ACTION_SHUTDOWN_EXISTS.get();
								}
								catch(Exception e)
								{
								}
								shutdown |= listener.getShouldStop();
								if(shutdown || listener.getShouldRestart())
								{
									listener.beforeGracefulShutdown();
									server.close();
									break;
								}
								timeMsBeforeNextFileCheck += TIME_BETWEEN_FILE_CHECKS;
							}
						}
						
						time = LowEntry.millis();
						timeMsBeforeNextTick = listener.getTimeMsBeforeNextTick();
						long timeMsForGracefulShutdown = listener.getMaxTimeMsForGracefulShutdown();
						while(server.getClientCount() > 0)
						{
							server.listen(Math.min(timeMsBeforeNextTick, MAX_TICK_TIME));
							listener.executePendingTasks();
							
							long time2 = LowEntry.millis();
							timeMsBeforeNextTick -= (time2 - time);
							timeMsForGracefulShutdown -= (time2 - time);
							time = time2;
							
							if(timeMsBeforeNextTick <= 10)
							{
								try
								{
									listener.tick();
								}
								catch(Exception e)
								{
									listener.serverErrored(e);
								}
								timeMsBeforeNextTick += listener.getTimeMsBeforeNextTick();
							}
							
							if(timeMsForGracefulShutdown <= 0)
							{
								server.terminateImmediately();
								break;
							}
						}
					}
					catch(Exception e)
					{
						listener.serverErrored(e);
					}
					
					if(server != null)
					{
						try
						{
							server.terminateImmediately();
							server = null;
						}
						catch(Exception e)
						{
						}
					}
					
					listener.executePendingTasks();
					
					try
					{
						listener.hasStopped();
					}
					catch(Exception e)
					{
						listener.serverErrored(e);
					}
					
					listener.executePendingTasks();
					
					for(int i = 1; i <= 10; i++)
					{
						LowEntry.sleep(100);
						System.gc();
					}
					
					listener.executePendingTasks();
				}
				catch(Exception e)
				{
					System.out.println("Errored outside of the server try-catch block:");
					System.out.println(LowEntry.getStackTrace(e));
				}
			}
			
			listener.executePendingTasks();
		}
		catch(Throwable e)
		{
			System.out.println("FATAL ERROR:");
			System.out.println(LowEntry.getStackTrace(e));
			throw e;
		}
		finally
		{
			try
			{
				FILE_STATUS_IS_RUNNING.delete();
			}
			catch(Exception e)
			{
			}
			
			try
			{
				FILE_ACTION_SHUTDOWN.delete();
			}
			catch(Exception e)
			{
			}
		}
	}
}
