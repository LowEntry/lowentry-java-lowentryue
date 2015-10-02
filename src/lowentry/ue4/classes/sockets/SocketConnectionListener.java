package lowentry.ue4.classes.sockets;


public interface SocketConnectionListener
{
	/**
	 * This function is called when the connection is opened.
	 */
	public void connected(final SocketConnection connection);
	
	/**
	 * This function is called after the connection is closed.
	 */
	public void disconnected(final SocketConnection connection);
	
	
	/**
	 * This function is called when you have received a message packet.
	 */
	public void receivedMessage(final SocketConnection connection, final byte[] bytes);
}
