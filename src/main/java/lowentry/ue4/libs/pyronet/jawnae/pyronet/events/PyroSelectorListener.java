package lowentry.ue4.libs.pyronet.jawnae.pyronet.events;


import java.io.IOException;

import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroClient;
import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroServer;


public interface PyroSelectorListener
{
	public void executingTask(Runnable task);
	
	public void taskCrashed(Runnable task, Throwable cause);
	
	//
	
	public void selectedKeys(int count);
	
	public void selectFailure(IOException cause);
	
	//
	
	public void serverSelected(PyroServer server);
	
	public void clientSelected(PyroClient client, int readyOps);
	
	//
	
	public void serverBindFailed(IOException cause);
	
	public void clientBindFailed(IOException cause);
}
