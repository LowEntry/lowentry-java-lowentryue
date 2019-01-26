package lowentry.ue4.classes.sockets;


public interface SimpleSocketServerListener
{
	/**
	 * This function is called when a client connects.<br>
	 * <br>
	 * Note: The client is connected at this point, but the client hasn't been added to the client list yet.<br>
	 * <br>
	 * This means that code like this:<br>
	 * <code>for(SimpleSocketClient c : server)</code><br>
	 * will not return this client yet until after this function.
	 */
	void clientConnected(final SimpleSocketServer server, final SimpleSocketClient client);
	
	/**
	 * This function is called after a client disconnects.<br>
	 * <br>
	 * Note: At this point, the client has already been removed from the client list.<br>
	 * <br>
	 * This means that code like this:<br>
	 * <code>for(SimpleSocketClient c : server)</code><br>
	 * will not return this client anymore.
	 */
	void clientDisconnected(final SimpleSocketServer server, final SimpleSocketClient client);
	
	
	/**
	 * This function is called when you start receiving a packet.<br>
	 * Return true to start receiving the packet, return false to disconnect the client.
	 */
	boolean startReceivingPacket(final SimpleSocketServer server, final SimpleSocketClient client, final int bytes);
	
	/**
	 * This function is called when you have received a message packet.
	 */
	void receivedPacket(final SimpleSocketServer server, final SimpleSocketClient client, final byte[] bytes);
}
