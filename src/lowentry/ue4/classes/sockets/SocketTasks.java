package lowentry.ue4.classes.sockets;


import lowentry.ue4.classes.sockets.SocketConnection.FunctionCallListener;
import lowentry.ue4.classes.sockets.SocketConnection.LatentFunctionCallListener;


public class SocketTasks
{
	public static class ConnectedSocketConnection implements Runnable
	{
		private SocketConnectionListener	listener;
		private SocketConnection			connection;
		
		public ConnectedSocketConnection(SocketConnectionListener listener, SocketConnection connection)
		{
			this.listener = listener;
			this.connection = connection;
		}
		
		@Override
		public void run()
		{
			listener.connected(connection);
		}
	}
	
	public static class DisconnectedSocketConnection implements Runnable
	{
		private SocketConnectionListener	listener;
		private SocketConnection			connection;
		
		public DisconnectedSocketConnection(SocketConnectionListener listener, SocketConnection connection)
		{
			this.listener = listener;
			this.connection = connection;
		}
		
		@Override
		public void run()
		{
			listener.disconnected(connection);
		}
	}
	
	public static class ReceivedUnreliableMessageSocketConnection implements Runnable
	{
		private SocketConnectionListener	listener;
		private SocketConnection			connection;
		private byte[]						bytes;
		
		public ReceivedUnreliableMessageSocketConnection(SocketConnectionListener listener, SocketConnection connection, byte[] bytes)
		{
			this.listener = listener;
			this.connection = connection;
			this.bytes = bytes;
		}
		
		@Override
		public void run()
		{
			listener.receivedUnreliableMessage(connection, bytes);
		}
	}
	
	public static class ReceivedMessageSocketConnection implements Runnable
	{
		private SocketConnectionListener	listener;
		private SocketConnection			connection;
		private byte[]						bytes;
		
		public ReceivedMessageSocketConnection(SocketConnectionListener listener, SocketConnection connection, byte[] bytes)
		{
			this.listener = listener;
			this.connection = connection;
			this.bytes = bytes;
		}
		
		@Override
		public void run()
		{
			listener.receivedMessage(connection, bytes);
		}
	}
	
	
	public static class FailedFunctionCallListener implements Runnable
	{
		private FunctionCallListener	listener;
		private SocketConnection		connection;
		
		public FailedFunctionCallListener(FunctionCallListener listener, SocketConnection connection)
		{
			this.listener = listener;
			this.connection = connection;
		}
		
		@Override
		public void run()
		{
			listener.failed(connection);
		}
	}
	
	public static class ReceivedResponseFunctionCallListener implements Runnable
	{
		private FunctionCallListener	listener;
		private SocketConnection		connection;
		private byte[]					bytes;
		
		public ReceivedResponseFunctionCallListener(FunctionCallListener listener, SocketConnection connection, byte[] bytes)
		{
			this.listener = listener;
			this.connection = connection;
			this.bytes = bytes;
		}
		
		@Override
		public void run()
		{
			listener.receivedResponse(connection, bytes);
		}
	}
	
	
	public static class FailedLatentFunctionCallListener implements Runnable
	{
		private LatentFunctionCallListener	listener;
		private SocketConnection			connection;
		
		public FailedLatentFunctionCallListener(LatentFunctionCallListener listener, SocketConnection connection)
		{
			this.listener = listener;
			this.connection = connection;
		}
		
		@Override
		public void run()
		{
			listener.failed(connection);
		}
	}
	
	public static class CanceledLatentFunctionCallListener implements Runnable
	{
		private LatentFunctionCallListener	listener;
		private SocketConnection			connection;
		
		public CanceledLatentFunctionCallListener(LatentFunctionCallListener listener, SocketConnection connection)
		{
			this.listener = listener;
			this.connection = connection;
		}
		
		@Override
		public void run()
		{
			listener.canceled(connection);
		}
	}
	
	public static class ReceivedResponseLatentFunctionCallListener implements Runnable
	{
		private LatentFunctionCallListener	listener;
		private SocketConnection			connection;
		private byte[]						bytes;
		
		public ReceivedResponseLatentFunctionCallListener(LatentFunctionCallListener listener, SocketConnection connection, byte[] bytes)
		{
			this.listener = listener;
			this.connection = connection;
			this.bytes = bytes;
		}
		
		@Override
		public void run()
		{
			listener.receivedResponse(connection, bytes);
		}
	}
}
