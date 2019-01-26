package lowentry.ue4.classes.sockets;


public interface ThreadedAsyncSocketConnectionListener
{
	/**
	 * This function is called when the connection is opened.
	 */
	void connected(final ThreadedAsyncSocketConnection threadedConnection, final SocketConnection connection);
	
	/**
	 * This function is called after the connection is closed.
	 */
	void disconnected(final ThreadedAsyncSocketConnection threadedConnection, final SocketConnection connection);
	
	
	/**
	 * This function is called when you have received an unreliable (UDP) message packet.<br>
	 * <br>
	 * This function can every only be called if the UDP port has been given to the connection (otherwise the connection won't listen to UDP packets).<br>
	 */
	void receivedUnreliableMessage(final ThreadedAsyncSocketConnection threadedConnection, final SocketConnection connection, final byte[] bytes);
	
	/**
	 * This function is called when you have received a message packet.
	 */
	void receivedMessage(final ThreadedAsyncSocketConnection threadedConnection, final SocketConnection connection, final byte[] bytes);
}
