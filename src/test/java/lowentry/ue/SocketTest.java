package lowentry.ue;


import lowentry.ue.classes.sockets.LatentResponse;
import lowentry.ue.classes.sockets.SimpleSocketClient;
import lowentry.ue.classes.sockets.SimpleSocketServer;
import lowentry.ue.classes.sockets.SimpleSocketServerListener;
import lowentry.ue.classes.sockets.SocketClient;
import lowentry.ue.classes.sockets.SocketConnection;
import lowentry.ue.classes.sockets.SocketConnectionListener;
import lowentry.ue.classes.sockets.SocketServer;
import lowentry.ue.classes.sockets.SocketServerListener;
import lowentry.ue.library.LowEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;


@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class SocketTest
{
	static int freePort() throws Exception
	{
		try(ServerSocket socket = new ServerSocket(0, 1, InetAddress.getLoopbackAddress()))
		{
			return socket.getLocalPort();
		}
	}
	
	static int freePortUdp() throws Exception
	{
		try(DatagramSocket socket = new DatagramSocket(0, InetAddress.getLoopbackAddress()))
		{
			return socket.getLocalPort();
		}
	}
	
	static void until(String what, Runnable step, BooleanSupplier done)
	{
		long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
		while(!done.getAsBoolean())
		{
			assertTrue(System.nanoTime() < end, "nothing happened for 15 seconds: " + what);
			step.run();
		}
	}
	
	static byte[] reversed(byte[] bytes)
	{
		byte[] result = new byte[bytes.length];
		for(int i = 0; i < bytes.length; i++)
		{
			result[i] = bytes[bytes.length - 1 - i];
		}
		return result;
	}
	
	
	static class Server implements SocketServerListener
	{
		volatile int connected = 0;
		volatile int disconnected = 0;
		volatile SocketClient client;
		
		public void clientConnected(SocketServer server, SocketClient newClient)
		{
			connected++;
			client = newClient;
		}
		public void clientDisconnected(SocketServer server, SocketClient client) { disconnected++; }
		public void receivedConnectionValidation(SocketServer server, SocketClient client) {}
		public boolean startReceivingUnreliableMessage(SocketServer server, SocketClient client, int bytes) { return true; }
		public void receivedUnreliableMessage(SocketServer server, SocketClient client, ByteBuffer bytes) { client.sendUnreliableMessage(LowEntry.getBytesFromByteBuffer(bytes)); }
		public boolean startReceivingMessage(SocketServer server, SocketClient client, int bytes) { return true; }
		public void receivedMessage(SocketServer server, SocketClient client, byte[] bytes) { client.sendMessage(bytes); }
		public boolean startReceivingFunctionCall(SocketServer server, SocketClient client, int bytes) { return true; }
		public byte[] receivedFunctionCall(SocketServer server, SocketClient client, byte[] bytes) { return reversed(bytes); }
		public boolean startReceivingLatentFunctionCall(SocketServer server, SocketClient client, int bytes) { return true; }
		public void receivedLatentFunctionCall(SocketServer server, SocketClient client, byte[] bytes, LatentResponse response) { response.done(reversed(bytes)); }
	}
	
	static class Client implements SocketConnectionListener
	{
		int connected = 0;
		int disconnected = 0;
		final List<byte[]> messages = new ArrayList<>();
		final List<byte[]> unreliableMessages = new ArrayList<>();
		final List<byte[]> responses = new ArrayList<>();
		
		public void connected(SocketConnection connection) { connected++; }
		public void disconnected(SocketConnection connection) { disconnected++; }
		public void receivedUnreliableMessage(SocketConnection connection, byte[] bytes) { unreliableMessages.add(bytes); }
		public void receivedMessage(SocketConnection connection, byte[] bytes) { messages.add(bytes); }
	}
	
	
	private void checkConnection(boolean udp) throws Exception
	{
		int port = freePort();
		int portUdp = (udp ? freePortUdp() : 0);
		AtomicBoolean stopped = new AtomicBoolean();
		Server serverListener = new Server();
		Client client = new Client();
		SocketConnection connection = (udp ? new SocketConnection("127.0.0.1", port, portUdp, client) : new SocketConnection("127.0.0.1", port, client));
		Runnable step = () -> connection.listen(1);
		
		// a server has to be created and used by the same thread, and connecting waits for the server
		CountDownLatch started = new CountDownLatch(1);
		Thread serverThread = new Thread(() ->
		{
			try
			{
				SocketServer server = (udp ? new SocketServer(false, port, portUdp, serverListener) : new SocketServer(false, port, serverListener));
				started.countDown();
				while(!stopped.get())
				{
					server.listen(1);
				}
			}
			catch(Exception e)
			{
				e.printStackTrace();
			}
		});
		serverThread.setDaemon(true);
		serverThread.start();
		assertTrue(started.await(10, TimeUnit.SECONDS));
		assertTrue(connection.connect());
		until("connecting", step, () -> (client.connected == 1));
		
		byte[] big = BytesTest.noise(3000000, 3);
		for(byte[] message : new byte[][]{new byte[0], {1}, BytesTest.noise(127, 1), BytesTest.noise(128, 1), big})
		{
			connection.sendMessage(message);
		}
		until("messages", step, () -> (client.messages.size() == 5));
		assertEquals(0, client.messages.get(0).length);
		assertEquals(128, client.messages.get(3).length);
		assertArrayEquals(big, client.messages.get(4));
		
		connection.sendFunctionCall(new byte[]{1, 2, 3}, new SocketConnection.FunctionCallListener()
		{
			public void receivedResponse(SocketConnection connection, byte[] bytes) { client.responses.add(bytes); }
			public void failed(SocketConnection connection) { client.responses.add(null); }
		});
		until("function call", step, () -> (client.responses.size() == 1));
		assertArrayEquals(new byte[]{3, 2, 1}, client.responses.get(0));
		connection.sendLatentFunctionCall(new byte[]{7, 8, 9}, new SocketConnection.LatentFunctionCallListener()
		{
			public void receivedResponse(SocketConnection connection, byte[] bytes) { client.responses.add(bytes); }
			public void canceled(SocketConnection connection) { client.responses.add(null); }
			public void failed(SocketConnection connection) { client.responses.add(null); }
		});
		until("latent function call", step, () -> (client.responses.size() == 2));
		assertArrayEquals(new byte[]{9, 8, 7}, client.responses.get(1));
		
		if(udp)
		{
			// can get lost, so it's sent more than once
			until("unreliable message", () ->
			{
				connection.sendUnreliableMessage(new byte[]{4, 5});
				connection.listen(20);
			}, () -> !client.unreliableMessages.isEmpty());
			assertArrayEquals(new byte[]{4, 5}, client.unreliableMessages.get(0));
		}
		
		serverListener.client.disconnect();
		until("the server disconnects", step, () -> (client.disconnected == 1) && (serverListener.disconnected == 1));
		assertFalse(connection.isConnected());
		assertEquals(1, serverListener.connected);
		stopped.set(true);
		serverThread.join();
	}
	
	@Test
	void connection() throws Exception
	{
		checkConnection(false);
	}
	
	@Test
	void connectionWithUdp() throws Exception
	{
		checkConnection(true);
	}
	
	@Test
	void noServer() throws Exception
	{
		SocketConnection connection = new SocketConnection("127.0.0.1", freePort(), new Client());
		assertFalse(connection.connect());
		assertFalse(connection.isConnected());
	}
	
	
	/** The way a web browser connects, with Java's own WebSocket (it sends large messages in parts of 16 KB) */
	@Test
	void webSocket() throws Exception
	{
		int port = freePort();
		List<byte[]> atServer = new ArrayList<>();
		List<byte[]> atClient = Collections.synchronizedList(new ArrayList<>());
		List<byte[]> pongs = Collections.synchronizedList(new ArrayList<>());
		SimpleSocketServer server = new SimpleSocketServer(false, port, new SimpleSocketServerListener()
		{
			public void clientConnected(SimpleSocketServer server, SimpleSocketClient client) {}
			public void clientDisconnected(SimpleSocketServer server, SimpleSocketClient client) {}
			public boolean canReceivePacket(SimpleSocketServer server, SimpleSocketClient client, int bytes) { return true; }
			public void receivedPacket(SimpleSocketServer server, SimpleSocketClient client, byte[] bytes)
			{
				atServer.add(bytes);
				client.sendPacket(bytes);
			}
		});
		var connecting = HttpClient.newHttpClient().newWebSocketBuilder().buildAsync(URI.create("ws://127.0.0.1:" + port + "/"), new WebSocket.Listener()
		{
			private final ByteBuffer parts = ByteBuffer.allocate(200000);
			
			public CompletionStage<?> onBinary(WebSocket socket, ByteBuffer data, boolean last)
			{
				parts.put(data);
				if(last)
				{
					byte[] bytes = new byte[parts.position()];
					parts.flip().get(bytes);
					parts.clear();
					atClient.add(bytes);
				}
				socket.request(1);
				return null;
			}
			
			public CompletionStage<?> onPong(WebSocket socket, ByteBuffer data)
			{
				byte[] bytes = new byte[data.remaining()];
				data.get(bytes);
				pongs.add(bytes);
				socket.request(1);
				return null;
			}
		});
		Runnable step = () -> server.listen(1);
		until("connecting", step, connecting::isDone);
		WebSocket socket = connecting.get();
		
		// all sent before the server gets to read any of them
		List<byte[]> messages = List.of(new byte[]{1, 2, 3}, new byte[]{4}, BytesTest.noise(100000, 5), new byte[]{5, 6}, BytesTest.noise(126, 1), new byte[0]);
		var sending = CompletableFuture.completedFuture(socket);
		for(byte[] message : messages)
		{
			sending = sending.thenCompose(s -> s.sendBinary(ByteBuffer.wrap(message), true));
		}
		// one message in two parts, with a ping in between
		sending = sending.thenCompose(s -> s.sendBinary(ByteBuffer.wrap(new byte[]{7, 8}), false)).thenCompose(s -> s.sendPing(ByteBuffer.wrap(new byte[]{42}))).thenCompose(s -> s.sendBinary(ByteBuffer.wrap(new byte[]{9}), true));
		Thread.sleep(200);
		until("packets", step, () -> (atClient.size() >= (messages.size() + 1)) && (pongs.size() >= 1));
		sending.join();
		for(int i = 0; i < messages.size(); i++)
		{
			assertArrayEquals(messages.get(i), atServer.get(i), "message " + i + " at the server");
			assertArrayEquals(messages.get(i), atClient.get(i), "message " + i + " back at the client");
		}
		assertArrayEquals(new byte[]{7, 8, 9}, atServer.get(messages.size()));
		assertEquals(messages.size() + 1, atServer.size());
		assertArrayEquals(new byte[]{42}, pongs.get(0));
		socket.abort();
	}
	
	/** An empty message is complete already, without anything else after it */
	@Test
	void webSocketEmptyMessage() throws Exception
	{
		int port = freePort();
		List<byte[]> atServer = new ArrayList<>();
		SimpleSocketServer server = new SimpleSocketServer(false, port, new SimpleSocketServerListener()
		{
			public void clientConnected(SimpleSocketServer server, SimpleSocketClient client) {}
			public void clientDisconnected(SimpleSocketServer server, SimpleSocketClient client) {}
			public boolean canReceivePacket(SimpleSocketServer server, SimpleSocketClient client, int bytes) { return true; }
			public void receivedPacket(SimpleSocketServer server, SimpleSocketClient client, byte[] bytes) { atServer.add(bytes); }
		});
		var connecting = HttpClient.newHttpClient().newWebSocketBuilder().buildAsync(URI.create("ws://127.0.0.1:" + port + "/"), new WebSocket.Listener() {});
		Runnable step = () -> server.listen(1);
		until("connecting", step, connecting::isDone);
		connecting.get().sendBinary(ByteBuffer.allocate(0), true);
		until("empty message", step, () -> (atServer.size() == 1));
		assertEquals(0, atServer.get(0).length);
		connecting.get().abort();
	}
	
	/** What the server gets without a WebSocket: 4 bytes with the size, and then the packet */
	@Test
	void simpleSocket() throws Exception
	{
		int port = freePort();
		List<byte[]> atServer = new ArrayList<>();
		SimpleSocketServer server = new SimpleSocketServer(false, port, new SimpleSocketServerListener()
		{
			public void clientConnected(SimpleSocketServer server, SimpleSocketClient client) {}
			public void clientDisconnected(SimpleSocketServer server, SimpleSocketClient client) {}
			public boolean canReceivePacket(SimpleSocketServer server, SimpleSocketClient client, int bytes) { return true; }
			public void receivedPacket(SimpleSocketServer server, SimpleSocketClient client, byte[] bytes) { atServer.add(bytes); }
		});
		Runnable step = () -> server.listen(1);
		try(Socket socket = new Socket(InetAddress.getLoopbackAddress(), port))
		{
			byte[] big = BytesTest.noise(50000, 6);
			socket.getOutputStream().write(LowEntry.mergeBytes(new byte[]{13, 10, 13, 10}, LowEntry.integerToBytes(2), new byte[]{1, 2}, LowEntry.integerToBytes(big.length), big));
			until("packets", step, () -> (atServer.size() == 2));
			assertArrayEquals(new byte[]{1, 2}, atServer.get(0));
			assertArrayEquals(big, atServer.get(1));
		}
	}
}
