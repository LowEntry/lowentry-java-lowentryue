package lowentry.ue4.classes.sockets;


public interface SocketConnectionListener
{
	/**
	 * This function is called when the connection is opened.
	 */
	void connected(final SocketConnection connection);
	
	/**
	 * This function is called after the connection is closed.
	 */
	void disconnected(final SocketConnection connection);
	
	
	/**
	 * This function is called when you have received an unreliable (UDP) message packet.<br>
	 * <br>
	 * This function can every only be called if the UDP port has been given to the connection (otherwise the connection won't listen to UDP packets).<br>
	 */
	void receivedUnreliableMessage(final SocketConnection connection, final byte[] bytes);
	
	/**
	 * This function is called when you have received a message packet.
	 */
	void receivedMessage(final SocketConnection connection, final byte[] bytes);
}
