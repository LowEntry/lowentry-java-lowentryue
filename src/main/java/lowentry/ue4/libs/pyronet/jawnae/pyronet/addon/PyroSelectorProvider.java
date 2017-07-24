package lowentry.ue4.libs.pyronet.jawnae.pyronet.addon;


import java.nio.channels.SocketChannel;

import lowentry.ue4.libs.pyronet.jawnae.pyronet.PyroSelector;


public interface PyroSelectorProvider
{
	public PyroSelector provideFor(SocketChannel channel);
}
