package lowentry.ue4.classes.sockets.simplification;


import lowentry.ue4.classes.internal.FilePath;
import lowentry.ue4.classes.internal.SslPemLoader;
import lowentry.ue4.classes.sockets.SimpleSocketServer;
import lowentry.ue4.library.LowEntry;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroException;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;


public final class SimpleSocketServerMain
{
	private final static long MAX_TICK_TIME                        = 100;
	private final static long TIME_BETWEEN_FILE_CHECKS             = 1000;
	private final static long TIME_BETWEEN_CERTIFICATE_FILE_CHECKS = 30000;
	
	private volatile SimpleSocketServer serverVolatile = null;
	private volatile boolean            shouldExit     = false; // forcefully stops the server, doesn't run shutdown events
	private volatile boolean            shouldStop     = false; // gracefully stops the server
	
	private volatile CachedFile                         configSslCacheVolatile             = null;
	private volatile ConcurrentHashMap<File,CachedFile> configSslCertificatesCacheVolatile = null;
	
	
	private SimpleSocketServerMain()
	{
	}
	
	
	private static class CachedFile
	{
		private long   timestamp;
		private int    contentLength;
		private byte[] contentHash;
		
		public CachedFile(long timestamp, String content)
		{
			this.timestamp = timestamp;
			this.contentLength = content.length();
			this.contentHash = LowEntry.md5(LowEntry.stringToBytesUtf8(content));
		}
		
		public boolean hasUpdated(final File file)
		{
			synchronized(this)
			{
				try
				{
					if(!file.exists())
					{
						throw new RuntimeException("file doesn't exist: " + file.getAbsolutePath());
					}
					long timestamp = file.lastModified();
					if(this.timestamp != timestamp)
					{
						String content = Files.readString(file.toPath());
						if((this.contentLength == content.length()) && LowEntry.areBytesEqual(this.contentHash, LowEntry.md5(LowEntry.stringToBytesUtf8(content))))
						{
							this.timestamp = timestamp;
						}
						else
						{
							return true;
						}
					}
				}
				catch(Exception e)
				{
					// files doesn't exist?
					return true;
				}
			}
			return false;
		}
	}
	
	
	public static void run(final SimpleSocketServerMainListener listener, final int port) throws Throwable
	{
		SimpleSocketServerMain instance = new SimpleSocketServerMain();
		try
		{
			instance._run(listener, port);
		}
		finally
		{
			if(SimpleSocketServer.IS_DEBUGGING)
			{
				SimpleSocketServer.DEBUGGING_PRINTSTREAM.println("[DEBUG] Shutting down...");
			}
			
			final Thread thread = new Thread(() ->
			{
				// force-quit after 30 seconds
				LowEntry.sleep(30000);
				System.exit(0);
			}, "main-forceful-shutdown-timer");
			thread.setDaemon(true);
			thread.start();
			
			try
			{
				final SimpleSocketServer server = instance.serverVolatile;
				instance.serverVolatile = null;
				if(server != null)
				{
					server.terminateImmediately();
				}
			}
			catch(Exception e)
			{
			}
		}
	}
	
	
	private void _run(final SimpleSocketServerMainListener listener, final int port) throws Throwable
	{
		if(!listener.isNetworkThread())
		{
			throw new PyroException("the listener was not created in the same thread as the thread that called SimpleSocketServerMain.run()");
		}
		
		final File FILE_STATUS_IS_RUNNING = FilePath.getAsFile(listener.getClass(), "_STATUS__IS_RUNNING_");
		final File FILE_ACTION_SHUTDOWN = FilePath.getAsFile(listener.getClass(), "_ACTION__SHUTDOWN_");
		
		final File FILE_CONFIG_SSL = FilePath.getAsFile(listener.getClass(), "config-ssl.yaml");
		
		try
		{
			FILE_STATUS_IS_RUNNING.deleteOnExit();
			FILE_ACTION_SHUTDOWN.deleteOnExit();
			
			if(FILE_STATUS_IS_RUNNING.exists())
			{
				FILE_STATUS_IS_RUNNING.delete();
				LowEntry.sleep(TIME_BETWEEN_FILE_CHECKS * 2);
			}
			
			FILE_STATUS_IS_RUNNING.createNewFile();
			FILE_ACTION_SHUTDOWN.createNewFile();
			
			Files.writeString(FILE_STATUS_IS_RUNNING.toPath(), ProcessHandle.current().pid() + "");
			
			runThread("main-file-checker", () ->
			{
				LowEntry.sleep(TIME_BETWEEN_FILE_CHECKS);
				if(!FILE_STATUS_IS_RUNNING.exists())
				{
					shouldExit = true;
					shouldStop = true;
				}
				else if(!FILE_ACTION_SHUTDOWN.exists())
				{
					shouldStop = true;
				}
			});
			
			runThread("main-certificate-checker", () ->
			{
				LowEntry.sleep(TIME_BETWEEN_CERTIFICATE_FILE_CHECKS);
				updateCertificateData(listener, FILE_CONFIG_SSL, false);
			});
			
			while(!shouldStop)
			{
				try
				{
					try
					{
						{
							final SimpleSocketServer server = serverVolatile;
							serverVolatile = null;
							if(server != null)
							{
								try
								{
									server.terminateImmediately();
								}
								catch(Exception e)
								{
								}
							}
						}
						
						if(shouldExit)
						{
							return;
						}
						
						final SimpleSocketServer server = new SimpleSocketServer(true, port, listener);
						serverVolatile = server;
						updateCertificateData(listener, FILE_CONFIG_SSL, true);
						listener.setServer(server);
						listener.executePendingTasks();
						listener.hasStarted();
						
						if(shouldExit)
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
									shouldStop = true;
								}
								if(shouldStop || listener.getShouldRestart())
								{
									if(shouldExit)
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
								if(shouldExit)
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
									shouldStop = true;
								}
								if(shouldStop || listener.getShouldRestart())
								{
									if(shouldExit)
									{
										return;
									}
									listener.beforeGracefulShutdown();
									server.close();
									break;
								}
							}
						}
						
						if(shouldExit)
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
								if(shouldExit)
								{
									return;
								}
								timeMsBeforeNextFileCheck += TIME_BETWEEN_FILE_CHECKS;
							}
							
							if(timeMsBeforeNextTick <= 10)
							{
								if(shouldExit)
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
								
								if(shouldExit)
								{
									return;
								}
							}
							
							if(timeMsForGracefulShutdown <= 0)
							{
								if(shouldExit)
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
						if(shouldExit)
						{
							return;
						}
						listener.serverErrored(e);
					}
					
					if(shouldExit)
					{
						return;
					}
					{
						final SimpleSocketServer server = serverVolatile;
						serverVolatile = null;
						if(server != null)
						{
							try
							{
								server.terminateImmediately();
							}
							catch(Exception e)
							{
							}
						}
					}
					
					if(shouldExit)
					{
						return;
					}
					listener.executePendingTasks();
					
					if(shouldExit)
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
					
					if(shouldExit)
					{
						return;
					}
					listener.executePendingTasks();
					
					for(int i = 1; i <= 10; i++)
					{
						if(shouldExit)
						{
							return;
						}
						LowEntry.sleep(100);
						System.gc();
					}
					
					if(shouldExit)
					{
						return;
					}
					listener.executePendingTasks();
				}
				catch(Exception e)
				{
					System.err.println("[ERROR] Errored outside of the server try-catch block:");
					System.err.println(LowEntry.getStackTrace(e));
				}
			}
			
			if(shouldExit)
			{
				return;
			}
			listener.executePendingTasks();
		}
		catch(Throwable e)
		{
			System.err.println("[ERROR] FATAL ERROR:");
			System.err.println(LowEntry.getStackTrace(e));
			throw e;
		}
		finally
		{
			shouldExit = true;
			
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
	
	
	private void runThread(final String name, final Runnable runnable)
	{
		final Thread thread = new Thread(() ->
		{
			while(!shouldExit)
			{
				try
				{
					runnable.run();
				}
				catch(Throwable e)
				{
					shouldExit = true;
					shouldStop = true;
					System.err.println("[ERROR] Failed in a worker thread:");
					System.err.println(LowEntry.getStackTrace(e));
					return;
				}
			}
		}, name);
		thread.setDaemon(true);
		thread.start();
	}
	
	private void updateCertificateData(final SimpleSocketServerMainListener listener, final File FILE_CONFIG_SSL, boolean force)
	{
		try
		{
			CachedFile configSslCache = configSslCacheVolatile;
			ConcurrentHashMap<File,CachedFile> configSslCertificatesCache = configSslCertificatesCacheVolatile;
			
			if(force)
			{
				configSslCache = null;
				configSslCertificatesCache = null;
			}
			
			if((configSslCache != null) && (configSslCertificatesCache != null))
			{
				if(configSslCache.hasUpdated(FILE_CONFIG_SSL))
				{
					configSslCache = null;
					configSslCertificatesCache = null;
				}
			}
			
			if((configSslCache != null) && (configSslCertificatesCache != null))
			{
				for(Entry<File,CachedFile> certificate : configSslCertificatesCache.entrySet())
				{
					if(certificate.getValue().hasUpdated(certificate.getKey()))
					{
						configSslCache = null;
						configSslCertificatesCache = null;
						break;
					}
				}
			}
			
			if((configSslCache == null) || (configSslCertificatesCache == null))
			{
				SimpleSocketServerConfigSslYaml configSsl = null;
				long configSslTimestamp = 0;
				String configSslContent = "";
				try
				{
					if(FILE_CONFIG_SSL.exists())
					{
						configSslTimestamp = FILE_CONFIG_SSL.lastModified();
						configSslContent = Files.readString(FILE_CONFIG_SSL.toPath());
						configSsl = LowEntry.parseYamlStringIntoObject(configSslContent, SimpleSocketServerConfigSslYaml.class);
					}
				}
				catch(Exception e)
				{
					System.err.println("[ERROR] Failed to load config-ssl.yaml:");
					System.err.println(LowEntry.getStackTrace(e));
				}
				if(configSsl == null)
				{
					configSsl = SimpleSocketServerConfigSslYaml.getDefault();
					if(!FILE_CONFIG_SSL.exists())
					{
						Files.writeString(FILE_CONFIG_SSL.toPath(), LowEntry.toYamlString(configSsl));
					}
					configSslTimestamp = FILE_CONFIG_SSL.lastModified();
					configSslContent = Files.readString(FILE_CONFIG_SSL.toPath());
				}
				configSslCache = new CachedFile(configSslTimestamp, configSslContent);
				
				configSslCertificatesCache = new ConcurrentHashMap<>();
				String certificateData = "";
				if(configSsl.enabled)
				{
					StringBuilder certificateDataBuilder = new StringBuilder();
					for(String certificate : configSsl.certificates)
					{
						File file = FilePath.getAsFile(listener.getClass(), certificate);
						long timestamp = file.lastModified();
						String content = Files.readString(file.toPath());
						configSslCertificatesCache.put(file, new CachedFile(timestamp, content));
						certificateDataBuilder.append(content);
					}
					certificateData = certificateDataBuilder.toString();
				}
				
				final SimpleSocketServer server = serverVolatile;
				if(server != null)
				{
					if(!configSsl.enabled)
					{
						server.clearSslContext();
					}
					else
					{
						if(SimpleSocketServer.IS_DEBUGGING)
						{
							SimpleSocketServer.DEBUGGING_PRINTSTREAM.println("[DEBUG] (Re)loading the certificate configuration and the certificate files");
						}
						String[] supportedProtocols = (((configSsl.supportedProtocols != null) && !configSsl.supportedProtocols.trim().isEmpty()) ? Arrays.stream(configSsl.supportedProtocols.split(",")).map(String::trim).toArray(String[]::new) : SslPemLoader.STANDARD_SUPPORTED_PROTOCOLS);
						server.setSslContext(supportedProtocols, configSsl.domain, SslPemLoader.load(supportedProtocols, certificateData));
					}
				}
				
				configSslCacheVolatile = configSslCache;
				configSslCertificatesCacheVolatile = configSslCertificatesCache;
			}
		}
		catch(Exception e)
		{
			System.err.println("[ERROR] Failed to load the certificate data:");
			System.err.println(LowEntry.getStackTrace(e));
		}
	}
}
