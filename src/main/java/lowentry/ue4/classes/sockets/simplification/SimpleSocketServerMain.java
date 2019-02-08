package lowentry.ue4.classes.sockets.simplification;


import java.io.File;
import java.io.FileWriter;

import lowentry.ue4.classes.internal.FilePath;
import lowentry.ue4.classes.sockets.SimpleSocketServer;
import lowentry.ue4.library.LowEntry;


public abstract class SimpleSocketServerMain
{
	public static void run(final SimpleSocketServerMainListener listener, int port) throws Throwable
	{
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
						listener.hasStarted();
						
						long time = LowEntry.millis();
						long timeMsBeforeNextTick = listener.getTimeMsBeforeNextTick();
						while(true)
						{
							server.listen(Math.min(timeMsBeforeNextTick, 1000));
							
							long time2 = LowEntry.millis();
							timeMsBeforeNextTick -= (time2 - time);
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
							
							try
							{
								if(!FILE_STATUS_IS_RUNNING.exists())
								{
									return;
								}
							}
							catch(Exception e)
							{
							}
							try
							{
								shutdown |= !FILE_ACTION_SHUTDOWN.exists();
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
						}
						
						time = LowEntry.millis();
						timeMsBeforeNextTick = listener.getTimeMsBeforeNextTick();
						long timeMsForGracefulShutdown = listener.getMaxTimeMsForGracefulShutdown();
						while(server.getClientCount() > 0)
						{
							server.listen(Math.min(timeMsBeforeNextTick, 1000));
							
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
					
					try
					{
						listener.hasStopped();
					}
					catch(Exception e)
					{
						listener.serverErrored(e);
					}
					
					for(int i = 1; i <= 10; i++)
					{
						LowEntry.sleep(100);
						System.gc();
					}
				}
				catch(Exception e)
				{
					System.out.println("Errored outside of the server try-catch block:");
					System.out.println(LowEntry.getStackTrace(e));
				}
			}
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
