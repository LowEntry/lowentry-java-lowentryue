package pyronet.jawnae.pyronet.events;


import pyronet.jawnae.pyronet.PyroClient;


public interface PyroServerListener
{
	/**
	 * Note: invoked from the PyroSelector-thread that created this PyroClient
	 */
	public void acceptedClient(PyroClient client);
}
