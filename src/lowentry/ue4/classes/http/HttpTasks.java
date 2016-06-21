package lowentry.ue4.classes.http;




public class HttpTasks
{
	public static class ClientConnectedHttpServer implements Runnable
	{
		private HttpServerListener	listener;
		private HttpServer			server;
		private HttpClient			client;
		
		public ClientConnectedHttpServer(HttpServerListener listener, HttpServer server, HttpClient client)
		{
			this.listener = listener;
			this.server = server;
			this.client = client;
		}
		
		@Override
		public void run()
		{
			listener.clientConnected(server, client);
		}
	}
	
	public static class ClientDisconnectedHttpServer implements Runnable
	{
		private HttpServerListener	listener;
		private HttpServer			server;
		private HttpClient			client;
		
		public ClientDisconnectedHttpServer(HttpServerListener listener, HttpServer server, HttpClient client)
		{
			this.listener = listener;
			this.server = server;
			this.client = client;
		}
		
		@Override
		public void run()
		{
			listener.clientDisconnected(server, client);
		}
	}
	
	public static class ReceivedRequestHttpServer implements Runnable
	{
		private HttpServerListener	listener;
		private HttpServer			server;
		private HttpClient			client;
		private HttpRequest			request;
		private HttpResponse		response;
		
		public ReceivedRequestHttpServer(HttpServerListener listener, HttpServer server, HttpClient client, HttpRequest request, HttpResponse response)
		{
			this.listener = listener;
			this.server = server;
			this.client = client;
			this.request = request;
			this.response = response;
		}
		
		@Override
		public void run()
		{
			listener.receivedRequest(server, client, request, response);
		}
	}
}
