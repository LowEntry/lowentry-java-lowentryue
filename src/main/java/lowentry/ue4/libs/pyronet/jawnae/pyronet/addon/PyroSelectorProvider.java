package lowentry.ue4.libs.pyronet.jawnae.pyronet.addon;


import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroSelector;

import java.nio.channels.SocketChannel;


public interface PyroSelectorProvider
{
	public PyroSelector provideFor(SocketChannel channel);
}
