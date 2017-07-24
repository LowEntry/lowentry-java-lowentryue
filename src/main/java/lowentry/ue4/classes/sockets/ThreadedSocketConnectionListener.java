package lowentry.ue4.classes.sockets;


public interface ThreadedSocketConnectionListener
{
	/**
	 * This function is called when the connection is opened.
	 */
	public void connected(final ThreadedSocketConnection threadedConnection, final SocketConnection connection);
	
	/**
	 * This function is called after the connection is closed.
	 */
	public void disconnected(final ThreadedSocketConnection threadedConnection, final SocketConnection connection);
	
	
	/**
	 * This function is called when you have received an unreliable (UDP) message packet.<br>
	 * <br>
	 * This function can every only be called if the UDP port has been given to the connection (otherwise the connection won't listen to UDP packets).<br>
	 */
	public void receivedUnreliableMessage(final ThreadedSocketConnection threadedConnection, final SocketConnection connection, final byte[] bytes);
	
	/**
	 * This function is called when you have received a message packet.
	 */
	public void receivedMessage(final ThreadedSocketConnection threadedConnection, final SocketConnection connection, final byte[] bytes);
}
