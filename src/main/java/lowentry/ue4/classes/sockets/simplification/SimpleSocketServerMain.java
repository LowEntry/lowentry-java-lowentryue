package lowentry.ue4.classes.sockets.simplification;


import lowentry.ue4.classes.internal.FilePath;
import lowentry.ue4.classes.sockets.SimpleSocketServer;
import lowentry.ue4.library.LowEntry;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroException;

import java.io.File;
import java.io.FileWriter;
import java.util.concurrent.atomic.AtomicBoolean;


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
			
			//noinspection ResultOfMethodCallIgnored
			FILE_STATUS_IS_RUNNING.createNewFile();
			//noinspection ResultOfMethodCallIgnored
			FILE_ACTION_SHUTDOWN.createNewFile();
			
			try(FileWriter writer = new FileWriter(FILE_STATUS_IS_RUNNING, false))
			{
				writer.write(ProcessHandle.current().pid() + "");
			}
			
			final AtomicBoolean EXIT = new AtomicBoolean(false);// forcefully stops the server, doesn't run shutdown events
			final AtomicBoolean STOP = new AtomicBoolean(false);// gracefully stops the server
			final Thread FILE_CHECKING_THREAD = new Thread(() ->
			{
				while(true)
				{
					try
					{
						try
						{
							if(!FILE_STATUS_IS_RUNNING.exists())
							{
								EXIT.set(true);
								STOP.set(true);
							}
						}
						catch(Exception e)
						{
						}
						
						try
						{
							if(!FILE_ACTION_SHUTDOWN.exists())
							{
								STOP.set(true);
							}
						}
						catch(Exception e)
						{
						}
						
						LowEntry.sleep(TIME_BETWEEN_FILE_CHECKS);
					}
					catch(Throwable e)
					{
						EXIT.set(true);
						STOP.set(true);
						throw e;
					}
				}
			});
			FILE_CHECKING_THREAD.setDaemon(true);
			FILE_CHECKING_THREAD.start();
			
			SimpleSocketServer server = null;
			while(!STOP.get())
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
						
						if(EXIT.get())
						{
							return;
						}
						
						server = new SimpleSocketServer(true, port, listener);
						listener.setServer(server);
						listener.executePendingTasks();
						listener.hasStarted();
						
						if(EXIT.get())
						{
							return;
						}
						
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
							
							if(timeMsBeforeNextFileCheck <= 10)
							{
								timeMsBeforeNextFileCheck += TIME_BETWEEN_FILE_CHECKS;
								
								if(listener.getShouldStop())
								{
									STOP.set(true);
								}
								if(STOP.get() || listener.getShouldRestart())
								{
									if(EXIT.get())
									{
										return;
									}
									listener.beforeGracefulShutdown();
									server.close();
									break;
								}
							}
							
							if(timeMsBeforeNextTick <= 10)
							{
								if(EXIT.get())
								{
									return;
								}
								
								try
								{
									listener.tick();
								}
								catch(Exception e)
								{
									listener.serverErrored(e);
								}
								timeMsBeforeNextTick += listener.getTimeMsBeforeNextTick();
								
								if(listener.getShouldStop())
								{
									STOP.set(true);
								}
								if(STOP.get() || listener.getShouldRestart())
								{
									if(EXIT.get())
									{
										return;
									}
									listener.beforeGracefulShutdown();
									server.close();
									break;
								}
							}
						}
						
						if(EXIT.get())
						{
							return;
						}
						
						time = LowEntry.millis();
						timeMsBeforeNextTick = listener.getTimeMsBeforeNextTick();
						timeMsBeforeNextFileCheck = TIME_BETWEEN_FILE_CHECKS;
						long timeMsForGracefulShutdown = listener.getMaxTimeMsForGracefulShutdown();
						while(server.getClientCount() > 0)
						{
							server.listen(Math.min(timeMsBeforeNextTick, MAX_TICK_TIME));
							listener.executePendingTasks();
							
							long time2 = LowEntry.millis();
							timeMsBeforeNextTick -= (time2 - time);
							timeMsBeforeNextFileCheck -= (time2 - time);
							timeMsForGracefulShutdown -= (time2 - time);
							time = time2;
							
							if(timeMsBeforeNextFileCheck <= 10)
							{
								if(EXIT.get())
								{
									return;
								}
								timeMsBeforeNextFileCheck += TIME_BETWEEN_FILE_CHECKS;
							}
							
							if(timeMsBeforeNextTick <= 10)
							{
								if(EXIT.get())
								{
									return;
								}
								
								try
								{
									listener.tick();
								}
								catch(Exception e)
								{
									listener.serverErrored(e);
								}
								timeMsBeforeNextTick += listener.getTimeMsBeforeNextTick();
								
								if(EXIT.get())
								{
									return;
								}
							}
							
							if(timeMsForGracefulShutdown <= 0)
							{
								if(EXIT.get())
								{
									return;
								}
								server.terminateImmediately();
								break;
							}
						}
					}
					catch(Exception e)
					{
						if(EXIT.get())
						{
							return;
						}
						listener.serverErrored(e);
					}
					
					if(EXIT.get())
					{
						return;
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
					
					if(EXIT.get())
					{
						return;
					}
					listener.executePendingTasks();
					
					if(EXIT.get())
					{
						return;
					}
					try
					{
						listener.hasStopped();
					}
					catch(Exception e)
					{
						listener.serverErrored(e);
					}
					
					if(EXIT.get())
					{
						return;
					}
					listener.executePendingTasks();
					
					for(int i = 1; i <= 10; i++)
					{
						if(EXIT.get())
						{
							return;
						}
						LowEntry.sleep(100);
						System.gc();
					}
					
					if(EXIT.get())
					{
						return;
					}
					listener.executePendingTasks();
				}
				catch(Exception e)
				{
					SimpleSocketServer.DEBUGGING_PRINTSTREAM.println("Errored outside of the server try-catch block:");
					SimpleSocketServer.DEBUGGING_PRINTSTREAM.println(LowEntry.getStackTrace(e));
				}
			}
			
			if(EXIT.get())
			{
				return;
			}
			listener.executePendingTasks();
		}
		catch(Throwable e)
		{
			SimpleSocketServer.DEBUGGING_PRINTSTREAM.println("FATAL ERROR:");
			SimpleSocketServer.DEBUGGING_PRINTSTREAM.println(LowEntry.getStackTrace(e));
			throw e;
		}
		finally
		{
			try
			{
				//noinspection ResultOfMethodCallIgnored
				FILE_STATUS_IS_RUNNING.delete();
			}
			catch(Exception e)
			{
			}
			
			try
			{
				//noinspection ResultOfMethodCallIgnored
				FILE_ACTION_SHUTDOWN.delete();
			}
			catch(Exception e)
			{
			}
		}
	}
}
