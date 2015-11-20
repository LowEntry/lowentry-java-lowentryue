package lowentry.pyronet.jawnae.pyronet.events;


import lowentry.pyronet.jawnae.pyronet.PyroClient;


public interface PyroServerListener
{
	/**
	 * Note: invoked from the PyroSelector-thread that created this PyroClient
	 */
	public void acceptedClient(PyroClient client);
}
