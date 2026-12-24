package lowentry.ue.libs.pyronet.jawnae.pyronet.events;


import lowentry.ue.libs.pyronet.jawnae.pyronet.PyroClient;


public interface PyroServerListener
{
	/**
	 * Note: invoked from the PyroSelector-thread that created this PyroClient
	 */
	void acceptedClient(PyroClient client);
}
