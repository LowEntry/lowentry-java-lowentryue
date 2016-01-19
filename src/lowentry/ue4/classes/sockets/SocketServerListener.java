package lowentry.ue4.classes.sockets;


public interface SocketServerListener
{
	/**
	 * This function is called when a client connects.<br>
	 * <br>
	 * Note: The client is connected at this point, but the client hasn't been added to the client list yet.<br>
	 * <br>
	 * This means that code like this:<br>
	 * <code>for(SocketClient c : server)</code><br>
	 * will not return this client yet until after this function.
	 */
	public void clientConnected(final SocketServer server, final SocketClient client);
	
	/**
	 * This function is called after a client disconnects.<br>
	 * <br>
	 * Note: At this point, the client has already been removed from the client list.<br>
	 * <br>
	 * This means that code like this:<br>
	 * <code>for(SocketClient c : server)</code><br>
	 * will not return this client anymore.
	 */
	public void clientDisconnected(final SocketServer server, final SocketClient client);
	
	
	/**
	 * This function is called after a connection validation has been received and responded to.
	 */
	public void receivedConnectionValidation(final SocketServer server, final SocketClient client);
	
	
	/**
	 * This function is called when you start receiving a message packet.<br>
	 * Return true to start receiving the packet, return false to disconnect the client.
	 */
	public boolean startReceivingMessage(final SocketServer server, final SocketClient client, final int bytes);
	
	/**
	 * This function is called when you have received a message packet.
	 */
	public void receivedMessage(final SocketServer server, final SocketClient client, final byte[] bytes);
	
	
	/**
	 * This function is called when you start receiving a function call packet.<br>
	 * Return true to start receiving the packet, return false to disconnect the client.
	 */
	public boolean startReceivingFunctionCall(final SocketServer server, final SocketClient client, final int bytes);
	
	/**
	 * This function is called when you have received a function call packet.
	 */
	public byte[] receivedFunctionCall(final SocketServer server, final SocketClient client, final byte[] bytes);
	
	
	/**
	 * This function is called when you start receiving a latent function call packet.<br>
	 * Return true to start receiving the packet, return false to disconnect the client.
	 */
	public boolean startReceivingLatentFunctionCall(final SocketServer server, final SocketClient client, final int bytes);
	
	/**
	 * This function is called when you have received a latent function call packet.
	 */
	public void receivedLatentFunctionCall(final SocketServer server, final SocketClient client, final byte[] bytes, final LatentResponse response);
}
