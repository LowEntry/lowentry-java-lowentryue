package lowentry.pyronet.jawnae.pyronet.events;


import java.io.IOException;
import java.nio.ByteBuffer;

import lowentry.pyronet.jawnae.pyronet.PyroClient;


public interface PyroClientListener
{
	public void connectedClient(PyroClient client);
	
	public void unconnectableClient(PyroClient client);
	
	public void droppedClient(PyroClient client, IOException cause);
	
	public void disconnectedClient(PyroClient client);
	
	//
	
	public void receivedData(PyroClient client, ByteBuffer data);
	
	public void sentData(PyroClient client, int bytes);
}
