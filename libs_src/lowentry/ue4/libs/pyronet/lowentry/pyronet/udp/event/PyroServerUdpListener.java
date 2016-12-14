package lowentry.ue4.libs.pyronet.lowentry.pyronet.udp.event;


import java.net.SocketAddress;
import java.nio.ByteBuffer;


public interface PyroServerUdpListener
{
	public void receivedDataUdp(SocketAddress client, ByteBuffer data);
}
