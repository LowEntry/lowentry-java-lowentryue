package lowentry.pyronet.jawnae.pyronet.addon;


import java.nio.channels.SocketChannel;

import lowentry.pyronet.jawnae.pyronet.PyroSelector;


public interface PyroSelectorProvider
{
	public PyroSelector provideFor(SocketChannel channel);
}
