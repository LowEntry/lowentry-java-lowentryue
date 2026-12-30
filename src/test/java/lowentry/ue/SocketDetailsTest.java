package lowentry.ue;


import lowentry.ue.classes.internal.FastByteArrayOutputStream;
import lowentry.ue.classes.sockets.LatentFunctionCall;
import lowentry.ue.classes.sockets.LatentResponse;
import lowentry.ue.classes.sockets.SimpleSocketClient;
import lowentry.ue.classes.sockets.SimpleSocketConnection;
import lowentry.ue.classes.sockets.SimpleSocketConnectionListener;
import lowentry.ue.classes.sockets.SimpleSocketServer;
import lowentry.ue.classes.sockets.SimpleSocketServerListener;
import lowentry.ue.classes.sockets.SocketClient;
import lowentry.ue.classes.sockets.SocketConnection;
import lowentry.ue.classes.sockets.SocketFunctions;
import lowentry.ue.classes.sockets.SocketServer;
import lowentry.ue.classes.sockets.ThreadedAsyncSimpleSocketConnection;
import lowentry.ue.classes.sockets.ThreadedAsyncSocketConnection;
import lowentry.ue.classes.sockets.ThreadedSimpleSocketConnection;
import lowentry.ue.classes.sockets.ThreadedSocketConnection;
import lowentry.ue.classes.utility.DynamicByteBuffer;
import lowentry.ue.library.LowEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;


/** What can go wrong with connections: calls that are canceled, too late or not answered, damaged data, and data that arrives in parts */
@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class SocketDetailsTest
{
	/** Answers everything, and keeps the latent function calls open */
	static class Server extends SocketTest.Server
	{
		final List<LatentResponse> open = Collections.synchronizedList(new ArrayList<>());
		volatile int canceled = 0;
		volatile int validations = 0;
		volatile int refuseLargerThan = Integer.MAX_VALUE;
		volatile int events = 0;
		
		@Override
		public void receivedConnectionValidation(SocketServer server, SocketClient client) { validations++; }
		@Override
		public boolean startReceivingUnreliableMessage(SocketServer server, SocketClient client, int bytes) { return (bytes <= refuseLargerThan); }
		@Override
		public boolean startReceivingMessage(SocketServer server, SocketClient client, int bytes) { return (bytes <= refuseLargerThan); }
		@Override
		public boolean startReceivingFunctionCall(SocketServer server, SocketClient client, int bytes) { return (bytes <= refuseLargerThan); }
		@Override
		public boolean startReceivingLatentFunctionCall(SocketServer server, SocketClient client, int bytes) { return (bytes <= refuseLargerThan); }
		@Override
		public void receivedMessage(SocketServer server, SocketClient client, byte[] bytes)
		{
			events++;
			super.receivedMessage(server, client, bytes);
		}
		@Override
		public void receivedLatentFunctionCall(SocketServer server, SocketClient client, byte[] bytes, LatentResponse response)
		{
			response.setOnCanceled(() -> canceled++);
			open.add(response);
		}
	}
	
	/** A server in its own thread, because connecting waits for the server */
	static class Running implements AutoCloseable
	{
		final int port;
		final int portUdp;
		final Server listener = new Server();
		volatile SocketServer server;
		volatile boolean paused = false;
		private volatile boolean stopped = false;
		private final Thread thread;
		
		Running(boolean udp) throws Exception
		{
			port = SocketTest.freePort();
			portUdp = (udp ? SocketTest.freePortUdp() : 0);
			CountDownLatch started = new CountDownLatch(1);
			thread = new Thread(() ->
			{
				try
				{
					server = new SocketServer("127.0.0.1", port, portUdp, listener);
					started.countDown();
					while(!stopped)
					{
						if(paused)
						{
							Thread.sleep(1);
						}
						else
						{
							server.listen(1);
						}
					}
					server.terminateImmediately();
					server.listen(1);
				}
				catch(Exception e)
				{
					e.printStackTrace();
				}
			});
			thread.setDaemon(true);
			thread.start();
			assertTrue(started.await(10, TimeUnit.SECONDS));
		}
		
		SocketConnection connect(SocketTest.Client client)
		{
			SocketConnection connection = new SocketConnection("127.0.0.1", port, portUdp, client);
			assertTrue(connection.connect());
			assertEquals(1, client.connected);
			return connection;
		}
		
		@Override
		public void close() throws Exception
		{
			stopped = true;
			thread.join();
		}
	}
	
	/** Counts what happens with a function call, only one of these things may happen, once */
	static class Call implements SocketConnection.FunctionCallListener, SocketConnection.LatentFunctionCallListener
	{
		final List<String> events = new ArrayList<>();
		byte[] response;
		
		public void receivedResponse(SocketConnection connection, byte[] bytes)
		{
			events.add("response");
			response = bytes;
		}
		public void canceled(SocketConnection connection) { events.add("canceled"); }
		public void failed(SocketConnection connection) { events.add("failed"); }
	}
	
	static void listenFor(SocketConnection connection, long milliseconds)
	{
		long end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(milliseconds);
		while(System.nanoTime() < end)
		{
			connection.listen(5);
		}
	}
	
	
	/** These have nothing after the size, so nothing more arrives after it */
	@Test
	void emptyData() throws Exception
	{
		try(Running running = new Running(false))
		{
			SocketTest.Client client = new SocketTest.Client();
			SocketConnection connection = running.connect(client);
			Call call = new Call();
			connection.sendFunctionCall(null, call);
			SocketTest.until("empty function call", () -> connection.listen(1), () -> !call.events.isEmpty());
			assertEquals(List.of("response"), call.events);
			assertEquals(0, call.response.length);
			
			connection.sendMessage(new byte[0]);
			SocketTest.until("empty message", () -> connection.listen(1), () -> !client.messages.isEmpty());
			assertEquals(0, client.messages.get(0).length);
			
			Call latent = new Call();
			connection.sendLatentFunctionCall(null, latent);
			SocketTest.until("empty latent function call", () -> connection.listen(1), () -> !running.listener.open.isEmpty());
			running.listener.open.get(0).done(null);
			SocketTest.until("empty latent function call response", () -> connection.listen(1), () -> !latent.events.isEmpty());
			assertEquals(List.of("response"), latent.events);
			assertEquals(0, latent.response.length);
			connection.disconnect();
		}
	}
	
	@Test
	void canceledByTheClient() throws Exception
	{
		try(Running running = new Running(false))
		{
			SocketConnection connection = running.connect(new SocketTest.Client());
			Call call = new Call();
			LatentFunctionCall latent = connection.sendLatentFunctionCall(1, new byte[]{1}, call);
			assertFalse(latent.isCanceled() || latent.isDone() || latent.isFailed());
			SocketTest.until("latent function call", () -> connection.listen(1), () -> !running.listener.open.isEmpty());
			latent.cancel();
			latent.cancel();
			SocketTest.until("canceled at the server", () -> connection.listen(1), () -> (running.listener.canceled > 0));
			assertTrue(latent.isCanceled() && !latent.isDone() && !latent.isFailed());
			LatentResponse response = running.listener.open.get(0);
			assertTrue(response.isCanceled() && !response.isDone());
			response.done(new byte[]{1});
			// longer than the timeout of the call
			listenFor(connection, 2500);
			connection.disconnect();
			listenFor(connection, 50);
			assertEquals(List.of("canceled"), call.events);
			assertEquals(1, running.listener.canceled);
		}
	}
	
	@Test
	void canceledByTheServer() throws Exception
	{
		try(Running running = new Running(false))
		{
			SocketConnection connection = running.connect(new SocketTest.Client());
			Call call = new Call();
			LatentFunctionCall latent = connection.sendLatentFunctionCall(new byte[]{1}, call);
			SocketTest.until("latent function call", () -> connection.listen(1), () -> !running.listener.open.isEmpty());
			running.listener.open.get(0).cancel();
			running.listener.open.get(0).cancel();
			running.listener.open.get(0).done(new byte[]{1});
			SocketTest.until("canceled", () -> connection.listen(1), () -> !call.events.isEmpty());
			assertTrue(latent.isCanceled() && !latent.isDone() && !latent.isFailed());
			latent.cancel();
			connection.disconnect();
			listenFor(connection, 50);
			assertEquals(List.of("canceled"), call.events);
			assertEquals(1, running.listener.canceled);
		}
	}
	
	@Test
	void answeredTooLateOrNever() throws Exception
	{
		try(Running running = new Running(false))
		{
			SocketTest.Client client = new SocketTest.Client();
			SocketConnection connection = running.connect(client);
			running.paused = true;
			Call call = new Call();
			Call latentCall = new Call();
			Call patient = new Call();
			connection.sendFunctionCall(0.2f, new byte[]{1, 2}, call);
			LatentFunctionCall latent = connection.sendLatentFunctionCall(0.2f, new byte[]{1}, latentCall);
			connection.sendFunctionCall(new byte[]{3, 4}, patient);
			SocketTest.until("too late", () -> connection.listen(1), () -> (!call.events.isEmpty() && !latentCall.events.isEmpty()));
			assertTrue(latent.isFailed() && !latent.isCanceled() && !latent.isDone());
			assertEquals(List.of(), patient.events);
			running.paused = false;
			SocketTest.until("the other one is still answered", () -> connection.listen(1), () -> !patient.events.isEmpty());
			assertArrayEquals(new byte[]{4, 3}, patient.response);
			
			// everything that is still open fails when the connection is gone, at both sides
			Call open = new Call();
			LatentFunctionCall openLatent = connection.sendLatentFunctionCall(new byte[]{1}, open);
			SocketTest.until("latent function calls", () -> connection.listen(1), () -> (running.listener.open.size() == 2));
			connection.disconnect();
			connection.disconnect();
			SocketTest.until("disconnected", () -> connection.listen(1), () -> (running.listener.disconnected > 0));
			assertEquals(1, client.disconnected);
			assertFalse(connection.isConnected());
			assertTrue(openLatent.isFailed());
			assertEquals(2, running.listener.canceled);
			assertEquals(List.of("failed"), open.events);
			assertEquals(List.of("failed"), call.events);
			assertEquals(List.of("failed"), latentCall.events);
			assertEquals(List.of("response"), patient.events);
			
			// not connected
			Call no = new Call();
			Call noLatent = new Call();
			connection.sendFunctionCall(new byte[]{1}, no);
			assertTrue(connection.sendLatentFunctionCall(0.2f, new byte[]{1}, noLatent).isFailed());
			connection.sendFunctionCall(new byte[]{1}, null);
			connection.sendLatentFunctionCall(new byte[]{1}, null);
			connection.sendMessage(new byte[]{1});
			connection.sendUnreliableMessage(new byte[]{1});
			assertEquals("closed", connection.getAddressText());
			assertNull(connection.getLocalAddress());
			
			// and connecting again
			assertTrue(connection.connect());
			assertEquals(2, client.connected);
			listenFor(connection, 1500);
			assertEquals(List.of("failed"), no.events);
			assertEquals(List.of("failed"), noLatent.events);
			Call again = new Call();
			connection.sendFunctionCall(new byte[]{5, 6}, again);
			SocketTest.until("function call after connecting again", () -> connection.listen(1), () -> !again.events.isEmpty());
			assertArrayEquals(new byte[]{6, 5}, again.response);
			connection.disconnectImmediately();
			SocketTest.until("disconnected again", () -> connection.listen(1), () -> (client.disconnected == 2));
		}
	}
	
	/** The number of a function call is 1 byte up to 127, and 4 bytes after that */
	@Test
	void manyFunctionCalls() throws Exception
	{
		try(Running running = new Running(true))
		{
			SocketTest.Client client = new SocketTest.Client();
			SocketConnection connection = running.connect(client);
			List<Call> calls = new ArrayList<>();
			List<Call> latentCalls = new ArrayList<>();
			for(int i = 0; i < 300; i++)
			{
				calls.add(new Call());
				latentCalls.add(new Call());
				connection.sendFunctionCall(BytesTest.noise(i, i), calls.get(i));
				connection.sendLatentFunctionCall(BytesTest.noise(i, i), latentCalls.get(i));
			}
			SocketTest.until("function calls", () -> connection.listen(1), () -> ((running.listener.open.size() == 300) && calls.stream().noneMatch(c -> c.events.isEmpty())));
			for(int i = 299; i >= 0; i--)
			{
				assertArrayEquals(SocketTest.reversed(BytesTest.noise(i, i)), calls.get(i).response);
				if((i % 3) == 0)
				{
					running.listener.open.get(i).cancel();
				}
				else
				{
					running.listener.open.get(i).done(new byte[]{(byte) i, 5});
				}
			}
			SocketTest.until("latent function calls", () -> connection.listen(1), () -> latentCalls.stream().noneMatch(c -> c.events.isEmpty()));
			for(int i = 0; i < 300; i++)
			{
				assertEquals(List.of(((i % 3) == 0) ? "canceled" : "response"), latentCalls.get(i).events);
				assertArrayEquals(((i % 3) == 0) ? null : new byte[]{(byte) i, 5}, latentCalls.get(i).response);
			}
			
			// every way to send
			connection.sendMessage(new byte[]{1}, new byte[]{2, 3});
			connection.sendMessage((byte[]) null);
			SocketTest.until("messages", () -> connection.listen(1), () -> (client.messages.size() == 2));
			assertArrayEquals(new byte[]{1, 2, 3}, client.messages.get(0));
			SocketTest.until("unreliable messages", () ->
			{
				connection.sendUnreliableMessage(new byte[]{1}, new byte[]{2});
				connection.sendUnreliableMessage(ByteBuffer.wrap(new byte[]{9, 1, 2, 9}, 1, 2));
				connection.sendUnreliableMessage((byte[]) null);
				connection.sendUnreliableMessage((ByteBuffer) null);
				connection.listen(20);
			}, () -> (client.unreliableMessages.size() >= 8));
			for(byte[] message : client.unreliableMessages)
			{
				assertTrue((message.length == 0) || Arrays.equals(new byte[]{1, 2}, message));
			}
			
			// from another thread
			Call fromThread = new Call();
			Thread thread = new Thread(() ->
			{
				assertFalse(connection.isNetworkThread());
				connection.sendFunctionCall(new byte[]{1, 2}, fromThread);
				connection.sendMessage(new byte[]{7});
				connection.sendUnreliableMessage(new byte[]{1, 2});
				connection.sendUnreliableMessage(ByteBuffer.wrap(new byte[]{1, 2}));
				connection.execute(() -> client.messages.add(null));
				connection.sendLatentFunctionCall(new byte[]{1}, new Call()).cancel();
			});
			thread.start();
			thread.join();
			SocketTest.until("from another thread", () -> connection.listen(1), () -> (!fromThread.events.isEmpty() && (client.messages.size() == 4)));
			assertArrayEquals(new byte[]{2, 1}, fromThread.response);
			
			// what is known about the connection
			assertTrue(connection.isNetworkThread() && connection.isConnected());
			assertEquals(running.port, connection.getRemoteAddress().getPort());
			assertTrue((connection.getLocalAddress().getPort() > 0) && (connection.getLocalPortUdp() > 0));
			assertTrue(connection.toString().startsWith("SocketConnection["));
			assertFalse(connection.hasAttachment());
			connection.setAttachment("attached");
			assertTrue(connection.hasAttachment());
			assertEquals("attached", connection.getAttachment());
			SocketClient serverClient = running.listener.client;
			assertEquals("127.0.0.1", serverClient.getIpString());
			assertEquals(connection.getLocalAddress().getPort(), serverClient.getRemoteAddress().getPort());
			assertEquals(running.port, serverClient.getLocalAddress().getPort());
			assertFalse(serverClient.hasAttachment() || serverClient.isNetworkThread());
			serverClient.setAttachment(5);
			assertEquals((Integer) 5, serverClient.getAttachment());
			assertEquals(1, running.server.getClientCount());
			assertEquals(serverClient, running.server.iterator().next());
			assertTrue((running.server.getPortTcp() == running.port) && (running.server.getPortUdp() == running.portUdp) && (serverClient.server() == running.server));
			
			// the server sends from another thread than its own
			serverClient.sendMessage(new byte[]{8}, new byte[]{8});
			SocketTest.until("message of the server", () -> connection.listen(1), () -> (client.messages.size() == 5));
			assertArrayEquals(new byte[]{8, 8}, client.messages.get(4));
			running.server.terminate();
			SocketTest.until("the server stops", () -> connection.listen(1), () -> (client.disconnected == 1));
			assertFalse(new SocketConnection("127.0.0.1", running.port, new SocketTest.Client()).connect());
		}
	}
	
	
	private static final byte[] START = {13, 10, 13, 10, 0, 0, 0, 0, 0, 0, 0, 0};
	
	private static byte[] bytes(int... values)
	{
		byte[] result = new byte[values.length];
		for(int i = 0; i < values.length; i++)
		{
			result[i] = (byte) values[i];
		}
		return result;
	}
	
	/** Sends the bytes to a new server in parts of the given size, and returns what comes back until there is nothing for a while. Ends with "closed" when the server disconnects. */
	private static byte[] talk(Server listener, boolean udp, int partSize, byte[] data, int expected) throws Exception
	{
		int port = SocketTest.freePort();
		SocketServer server = (udp ? new SocketServer(false, port, SocketTest.freePortUdp(), listener) : new SocketServer(false, port, listener));
		ByteArrayOutputStream received = new ByteArrayOutputStream();
		try(Socket socket = new Socket(InetAddress.getLoopbackAddress(), port))
		{
			socket.setTcpNoDelay(true);
			InputStream in = socket.getInputStream();
			for(int i = 0, size; i < data.length; i += size)
			{
				size = ((i < 1000) ? partSize : Math.max(partSize, 1000)); // very small parts take a while
				try
				{
					socket.getOutputStream().write(data, i, Math.min(size, data.length - i));
				}
				catch(java.io.IOException e)
				{
					break; // the server disconnected already
				}
				server.listen(1);
				server.listen(1);
			}
			long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
			while(((expected < 0) ? (listener.disconnected == 0) : (received.size() < expected)) && (System.nanoTime() < end))
			{
				server.listen(1);
				while(in.available() > 0)
				{
					received.write(in.read());
				}
			}
			if(expected >= 0)
			{
				assertEquals(0, listener.disconnected);
			}
			return received.toByteArray();
		}
		finally
		{
			server.terminateImmediately();
			server.listen(1);
		}
	}
	
	/** Whatever the size of the parts in which it arrives */
	@Test
	void dataInParts() throws Exception
	{
		byte[] message = BytesTest.noise(200, 3);
		// 1 is a message, 2 a function call (3 its response), 4 a latent function call, 6 cancels one, 7 a connection validation (8 its response)
		byte[] data = LowEntry.mergeBytes(START, bytes(1, 2, 5, 6), bytes(1, 0), bytes(1, 0x80, 0, 0, 200), message, bytes(2, 0x80, 0, 1, 0, 3, 1, 2, 3), bytes(7, 9), bytes(4, 7, 1, 1), bytes(6, 7), bytes(1, 1, 9));
		byte[] expected = LowEntry.mergeBytes(bytes(1, 2, 5, 6), bytes(1, 0), bytes(1, 0x80, 0, 0, 200), message, bytes(3, 0x80, 0, 1, 0, 3, 3, 2, 1), bytes(8, 9), bytes(1, 1, 9));
		for(int partSize : new int[]{100000, 1, 2, 3, 5, 7})
		{
			Server listener = new Server();
			byte[] answer = talk(listener, false, partSize, data, expected.length);
			assertEquals(4, listener.events, "messages, in parts of " + partSize);
			assertEquals(1, listener.validations);
			assertEquals(1, listener.canceled);
			assertArrayEquals(expected, answer, "in parts of " + partSize);
		}
	}
	
	@Test
	void damagedDataDisconnects() throws Exception
	{
		Consumer<Server> nothing = (listener) -> {};
		Object[][] cases = {
				{"an unknown type", false, LowEntry.mergeBytes(START, bytes(99)), nothing},
				{"a type that only the server sends", false, LowEntry.mergeBytes(START, bytes(3)), nothing},
				{"4 bytes for a size below 128", false, LowEntry.mergeBytes(START, bytes(1, 0x80, 0, 0, 127)), nothing},
				{"a negative UDP port of the server", false, bytes(13, 10, 13, 10, 0xff, 0, 0, 0, 0, 0, 0, 0), nothing},
				{"a negative UDP port of the client", false, bytes(13, 10, 13, 10, 0, 0, 0, 0, 0xff, 0, 0, 0), nothing},
				{"UDP, while the server has no UDP", false, bytes(13, 10, 13, 10, 0, 0, 0, 5, 0, 0, 0, 5), nothing},
				{"a UDP port of the client, while the server has no UDP", false, bytes(13, 10, 13, 10, 0, 0, 0, 0, 0, 0, 0, 5), nothing},
				{"no UDP, while the server has UDP", true, START, nothing},
				{"no UDP port of the client, while the server has UDP", true, bytes(13, 10, 13, 10, 0, 0, 0, 5, 0, 0, 0, 0), nothing},
				{"data before the UDP handshake is done", true, bytes(13, 10, 13, 10, 0, 0, 0, 5, 0, 0, 0, 5, 1, 1, 1), nothing},
				{"a start that is too long", false, new byte[9000], nothing},
				{"an unreliable message without a WebSocket", false, LowEntry.mergeBytes(START, bytes(10, 1, 1)), nothing},
				{"an unreliable message, while the server has no UDP", false, LowEntry.mergeBytes(WEBSOCKET, frame(2, new byte[8]), frame(2, bytes(10, 1, 1))), nothing},
				{"a message that is refused", false, LowEntry.mergeBytes(START, bytes(1, 6)), (Consumer<Server>) (listener) -> listener.refuseLargerThan = 5},
				{"a function call that is refused", false, LowEntry.mergeBytes(START, bytes(2, 1, 6)), (Consumer<Server>) (listener) -> listener.refuseLargerThan = 5},
				{"a latent function call that is refused", false, LowEntry.mergeBytes(START, bytes(4, 1, 6)), (Consumer<Server>) (listener) -> listener.refuseLargerThan = 5},
				{"closing a WebSocket", false, LowEntry.mergeBytes(WEBSOCKET, bytes(0x88, 0)), nothing},
				{"a ping that is too long", false, LowEntry.mergeBytes(WEBSOCKET, bytes(0x89, 126, 0x23, 0x28), new byte[9000]), nothing},
		};
		for(Object[] test : cases)
		{
			Server listener = new Server();
			@SuppressWarnings("unchecked")
			Consumer<Server> prepare = (Consumer<Server>) test[3];
			prepare.accept(listener);
			talk(listener, (boolean) test[1], 100000, (byte[]) test[2], -1);
			assertEquals(1, listener.disconnected, test[0].toString());
			assertEquals(0, listener.events, test[0].toString());
		}
		// the largest that isn't refused
		Server listener = new Server();
		listener.refuseLargerThan = 5;
		assertArrayEquals(bytes(3, 1, 5, 5, 4, 3, 2, 1), talk(listener, false, 100000, LowEntry.mergeBytes(START, bytes(2, 1, 5, 1, 2, 3, 4, 5)), 8));
	}
	

	private static final byte[] WEBSOCKET = LowEntry.stringToBytesLatin1("GET / HTTP/1.1\r\nHost: x\r\nUpgrade: websocket\r\nSec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\nSec-WebSocket-Version: 13\r\n\r\n");
	
	private static byte[] frame(int opcode, byte[] data)
	{
		byte[] mask = {11, -22, 33, 44};
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.write(0x80 | opcode);
		if(data.length <= 125)
		{
			out.write(0x80 | data.length);
		}
		else if(data.length <= 65535)
		{
			out.writeBytes(bytes(0x80 | 126, data.length >> 8, data.length));
		}
		else
		{
			out.writeBytes(bytes(0x80 | 127, 0, 0, 0, 0, data.length >> 24, data.length >> 16, data.length >> 8, data.length));
		}
		out.writeBytes(mask);
		for(int i = 0; i < data.length; i++)
		{
			out.write(data[i] ^ mask[i % 4]);
		}
		return out.toByteArray();
	}
	
	/** The way the plugin connects in a web browser: everything in WebSocket packets, and without UDP */
	@Test
	void webSocket() throws Exception
	{
		byte[] message = BytesTest.noise(70000, 7);
		for(boolean udp : new boolean[]{false, true})
		{
			byte[] ports = (udp ? bytes(0, 0, 0, 5, 0, 0, 0, 0) : new byte[8]);
			byte[] data = LowEntry.mergeBytes(WEBSOCKET, frame(2, ports), frame(9, bytes(1, 2, 3)), frame(2, bytes(1, 2, 5, 6)), frame(10, bytes(9, 9)), frame(2, bytes(1)), frame(0, bytes(0)), frame(2, LowEntry.mergeBytes(bytes(1, 0x80, 1, 0x11, 0x70), message)), frame(2, bytes(2, 5, 2, 1, 2, 7, 9)), frame(2, bytes(4, 7, 0, 6, 7)), frame(2, LowEntry.mergeBytes(bytes(1, 0x80, 0, 0, 200), BytesTest.noise(200, 1))));
			byte[] expected = LowEntry.mergeBytes(bytes(0x8a, 3, 1, 2, 3), bytes(0x82, 4, 1, 2, 5, 6), bytes(0x82, 2, 1, 0), bytes(0x82, 127, 0, 0, 0, 0, 0, 1, 0x11, 0x75, 1, 0x80, 1, 0x11, 0x70), message, bytes(0x82, 5, 3, 5, 2, 2, 1), bytes(0x82, 2, 8, 9), bytes(0x82, 126, 0, 205, 1, 0x80, 0, 0, 200), BytesTest.noise(200, 1));
			if(udp)
			{
				data = LowEntry.mergeBytes(data, frame(2, bytes(10, 2, 8, 9)));
				expected = LowEntry.mergeBytes(expected, bytes(0x82, 4, 10, 2, 8, 9));
			}
			expected = LowEntry.mergeBytes(LowEntry.stringToBytesLatin1("HTTP/1.1 101 Switching Protocols\r\nUpgrade: Websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: s3pPLMBiTxaQ9kYGzzhZRbK+xOo=\r\n\r\n"), expected);
			for(int partSize : new int[]{100000, 1000, 7})
			{
				Server listener = new Server();
				assertArrayEquals(expected, talk(listener, udp, partSize, data, expected.length), "in parts of " + partSize);
				assertEquals(4, listener.events);
				assertEquals(1, listener.validations);
				assertEquals(1, listener.canceled);
			}
		}
	}
	
	
	@Test
	void latentFunctionCallsOverWebSocket() throws Exception
	{
		byte[] big = BytesTest.noise(200, 4);
		Server listener = new Server()
		{
			@Override
			public void receivedLatentFunctionCall(SocketServer server, SocketClient client, byte[] bytes, LatentResponse response)
			{
				if(bytes.length <= 0)
				{
					response.cancel();
				}
				else
				{
					response.done(bytes);
				}
			}
		};
		byte[] data = LowEntry.mergeBytes(WEBSOCKET, frame(2, new byte[8]), frame(2, bytes(4, 7, 2, 1, 2)), frame(2, bytes(4, 8, 0)), frame(2, LowEntry.mergeBytes(bytes(4, 0x80, 0, 1, 0, 0x80, 0, 0, 200), big)));
		byte[] expected = LowEntry.mergeBytes(bytes(0x82, 5, 5, 7, 2, 1, 2), bytes(0x82, 2, 6, 8), bytes(0x82, 126, 0, 209, 5, 0x80, 0, 1, 0, 0x80, 0, 0, 200), big);
		byte[] answer = talk(listener, false, 100000, data, 129 + expected.length);
		assertArrayEquals(expected, Arrays.copyOfRange(answer, 129, answer.length));
	}
	
	/** Listening takes as long as was asked, and handles what arrives in the meantime */
	@Test
	void listeningForLonger() throws Exception
	{
		try(Running running = new Running(true))
		{
			SocketTest.Client client = new SocketTest.Client();
			SocketConnection connection = running.connect(client);
			for(int time : new int[]{50, 450})
			{
				connection.sendMessage(new byte[]{1});
				long start = System.nanoTime();
				connection.listen(time);
				long took = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
				assertTrue((took >= (time - 40)) && (took < (time + 1000)), "asked " + time + " ms, took " + took + " ms");
			}
			assertEquals(2, client.messages.size());
			connection.disconnect();
			connection.listen(5);
		}
	}
	
	
	static class Simple implements SimpleSocketServerListener, SimpleSocketConnectionListener
	{
		final List<byte[]> atServer = Collections.synchronizedList(new ArrayList<>());
		final List<byte[]> atClient = Collections.synchronizedList(new ArrayList<>());
		volatile int connected = 0;
		volatile int disconnected = 0;
		volatile int clientConnected = 0;
		volatile int clientDisconnected = 0;
		volatile int refuseLargerThan = Integer.MAX_VALUE;
		volatile SimpleSocketClient client;
		
		public void clientConnected(SimpleSocketServer server, SimpleSocketClient newClient)
		{
			clientConnected++;
			client = newClient;
			// before the handshake is done, so it has to wait
			newClient.sendPacket(new byte[]{42});
		}
		public void clientDisconnected(SimpleSocketServer server, SimpleSocketClient client) { clientDisconnected++; }
		public boolean canReceivePacket(SimpleSocketServer server, SimpleSocketClient client, int bytes) { return (bytes <= refuseLargerThan); }
		public void receivedPacket(SimpleSocketServer server, SimpleSocketClient client, byte[] bytes)
		{
			atServer.add(bytes);
			client.sendPacket(bytes);
		}
		public void connected(SimpleSocketConnection connection) { connected++; }
		public void disconnected(SimpleSocketConnection connection) { disconnected++; }
		public void receivedPacket(SimpleSocketConnection connection, byte[] bytes) { atClient.add(bytes); }
	}
	
	/** Runs a simple server in another thread while the code runs */
	private static void withSimpleServer(Simple simple, SimpleTest code) throws Exception
	{
		int port = SocketTest.freePort();
		CountDownLatch started = new CountDownLatch(1);
		boolean[] stopped = {false};
		SimpleSocketServer[] server = {null};
		Thread thread = new Thread(() ->
		{
			try
			{
				server[0] = new SimpleSocketServer(false, port, simple);
				started.countDown();
				while(!stopped[0])
				{
					server[0].listen(1);
					Thread.onSpinWait();
				}
				server[0].terminateImmediately();
				server[0].listen(1);
			}
			catch(Exception e)
			{
				e.printStackTrace();
			}
		});
		thread.setDaemon(true);
		thread.start();
		assertTrue(started.await(10, TimeUnit.SECONDS));
		try
		{
			code.run(server[0], port);
		}
		finally
		{
			server[0].execute(() -> stopped[0] = true);
			thread.join(10000);
		}
	}
	
	interface SimpleTest
	{
		void run(SimpleSocketServer server, int port) throws Exception;
	}
	
	@Test
	void simpleConnection() throws Exception
	{
		Simple simple = new Simple();
		withSimpleServer(simple, (server, port) ->
		{
			SimpleSocketConnection connection = new SimpleSocketConnection("127.0.0.1", port, simple);
			assertFalse(connection.isConnected());
			assertEquals("closed", connection.getAddressText());
			connection.sendPacket(new byte[]{1});
			assertTrue(connection.connect());
			assertTrue(connection.isConnected());
			byte[] big = BytesTest.noise(1000000, 2);
			connection.sendPacket(new byte[]{1, 2});
			connection.sendPacket(new byte[]{3}, new byte[]{4});
			connection.sendPacket(big);
			Thread thread = new Thread(() -> connection.sendPacket(new byte[]{5}));
			thread.start();
			thread.join();
			SocketTest.until("packets", () -> connection.listen(1), () -> (simple.atClient.size() == 5));
			assertArrayEquals(new byte[]{42}, simple.atClient.get(0));
			assertArrayEquals(new byte[]{1, 2}, simple.atClient.get(1));
			assertArrayEquals(new byte[]{3, 4}, simple.atClient.get(2));
			assertArrayEquals(big, simple.atClient.get(3));
			assertArrayEquals(new byte[]{5}, simple.atClient.get(4));
			assertEquals(port, connection.getRemoteAddress().getPort());
			assertEquals(connection.getLocalAddress().getPort(), simple.client.getRemoteAddress().getPort());
			assertTrue(simple.client.getIpString().equals("127.0.0.1") && (server.getClientCount() == 1) && (server.iterator().next() == simple.client));
			connection.setAttachment(1);
			simple.client.setAttachment(2);
			assertTrue(connection.hasAttachment() && simple.client.hasAttachment());
			
			connection.disconnect();
			SocketTest.until("disconnected", () -> connection.listen(1), () -> ((simple.disconnected == 1) && (simple.clientDisconnected == 1)));
			assertFalse(connection.isConnected());
			assertTrue(connection.connect());
			SocketTest.until("connected again", () -> connection.listen(1), () -> (simple.clientConnected == 2));
			simple.client.disconnect();
			SocketTest.until("disconnected by the server", () -> connection.listen(1), () -> (simple.disconnected == 2));
			simple.refuseLargerThan = 5;
			assertTrue(connection.connect());
			connection.sendPacket(new byte[5]);
			connection.sendPacket(new byte[6]);
			SocketTest.until("refused", () -> connection.listen(1), () -> (simple.disconnected == 3));
			assertEquals(5, simple.atServer.size());
			assertEquals(3, simple.connected);
		});
	}
	
	/** The connections with a thread of their own connect again by themselves */
	@Test
	void threadedConnections() throws Exception
	{
		Simple simple = new Simple();
		withSimpleServer(simple, (server, port) ->
		{
			ThreadedSimpleSocketConnection connection = new ThreadedSimpleSocketConnection("127.0.0.1", port, simple);
			connection.start();
			assertTrue(connection.isConnected() && connection.isRunning());
			connection.sendPacket(new byte[]{1, 2});
			SocketTest.until("threaded packets", connection::executePendingTasks, () -> (simple.atClient.size() == 2));
			assertArrayEquals(new byte[]{1, 2}, simple.atClient.get(1));
			simple.client.disconnect();
			SocketTest.until("connected again", connection::executePendingTasks, () -> ((simple.connected == 2) && (simple.disconnected == 1)));
			connection.stop();
			connection.executePendingTasks();
			assertFalse(connection.isConnected() || connection.isRunning());
			assertEquals(2, simple.disconnected);
			
			simple.atClient.clear();
			ThreadedAsyncSimpleSocketConnection async = new ThreadedAsyncSimpleSocketConnection("127.0.0.1", port, simple);
			async.start();
			async.sendPacket(new byte[]{3});
			SocketTest.until("async packets", Thread::onSpinWait, () -> (simple.atClient.size() == 2));
			assertArrayEquals(new byte[]{3}, simple.atClient.get(1));
			async.stop();
			assertFalse(async.isConnected());
			assertEquals(3, simple.disconnected);
		});
		
		try(Running running = new Running(false))
		{
			SocketTest.Client client = new SocketTest.Client();
			ThreadedSocketConnection connection = new ThreadedSocketConnection("127.0.0.1", running.port, client);
			Call no = new Call();
			Call noLatent = new Call();
			connection.sendFunctionCall(new byte[]{1}, no);
			assertTrue(connection.sendLatentFunctionCall(new byte[]{1}, noLatent).isFailed());
			connection.executePendingTasks();
			assertEquals(List.of("failed"), no.events);
			assertEquals(List.of("failed"), noLatent.events);
			connection.start();
			connection.sendMessage(new byte[]{1, 2});
			Call call = new Call();
			Call canceled = new Call();
			connection.sendFunctionCall(new byte[]{1, 2}, call);
			LatentFunctionCall latent = connection.sendLatentFunctionCall(new byte[]{1}, canceled);
			SocketTest.until("latent function call", connection::executePendingTasks, () -> !running.listener.open.isEmpty());
			latent.cancel();
			SocketTest.until("threaded", connection::executePendingTasks, () -> ((client.messages.size() == 1) && !call.events.isEmpty() && !canceled.events.isEmpty()));
			assertArrayEquals(new byte[]{2, 1}, call.response);
			Call open = new Call();
			connection.sendLatentFunctionCall(new byte[]{1}, open);
			SocketTest.until("another latent function call", connection::executePendingTasks, () -> (running.listener.open.size() == 2));
			connection.stop();
			connection.executePendingTasks();
			assertEquals(List.of("canceled"), canceled.events);
			assertEquals(List.of("failed"), open.events);
			assertTrue((client.connected == 1) && (client.disconnected == 1));
			SocketTest.until("the server notices it", () -> LowEntry.sleep(1), () -> (running.listener.disconnected == 1));
			
			SocketTest.Client asyncClient = new SocketTest.Client();
			ThreadedAsyncSocketConnection async = new ThreadedAsyncSocketConnection("127.0.0.1", running.port, asyncClient);
			async.start();
			async.sendMessage(new byte[]{5});
			SocketTest.until("async message", () -> LowEntry.sleep(1), () -> (asyncClient.messages.size() == 1));
			async.stop();
			assertTrue((asyncClient.connected == 1) && (asyncClient.disconnected == 1));
		}
	}
	
	
	@Test
	void sizes()
	{
		for(int value : new int[]{0, 1, 125, 126, 127, 128, 255, 256, 65535, 65536, 0x01020304, Integer.MAX_VALUE})
		{
			byte[] expected = ((value <= 127) ? bytes(value) : bytes((value >> 24) | 0x80, value >> 16, value >> 8, value));
			assertEquals(expected.length, SocketFunctions.uintByteCount(value));
			ByteBuffer buffer = ByteBuffer.allocate(expected.length);
			SocketFunctions.putUint(buffer, value);
			assertArrayEquals(expected, buffer.array());
			byte[] array = new byte[expected.length + 1];
			SocketFunctions.putUint(array, 1, value);
			assertArrayEquals(expected, Arrays.copyOfRange(array, 1, array.length));
			
			expected = ((value <= 125) ? bytes(value) : ((value <= 65535) ? bytes(126, value >> 8, value) : bytes(127, 0, 0, 0, 0, value >> 24, value >> 16, value >> 8, value)));
			assertEquals(expected.length, SocketFunctions.websocketSizeByteCount(value));
			buffer = ByteBuffer.allocate(expected.length);
			SocketFunctions.putWebsocketSizeBytes(buffer, value);
			assertArrayEquals(expected, buffer.array());
			array = new byte[expected.length + 1];
			SocketFunctions.putWebsocketSizeBytes(array, 1, value);
			assertArrayEquals(expected, Arrays.copyOfRange(array, 1, array.length));
		}
	}
	
	/** Does random things with it, and the same with an ordinary list */
	@Test
	void dynamicByteBuffer() throws Exception
	{
		for(int seed = 0; seed < 200; seed++)
		{
			Random random = new Random(seed);
			DynamicByteBuffer buffer = ((seed == 0) ? new DynamicByteBuffer() : new DynamicByteBuffer(random.nextInt(40)));
			byte[] expected = {};
			for(int i = 0; i < 200; i++)
			{
				byte[] bytes = BytesTest.noise(random.nextInt(30), i);
				switch(random.nextInt(7))
				{
					case 0 ->
					{
						buffer.put(i);
						expected = LowEntry.mergeBytes(expected, bytes(i));
					}
					case 1 ->
					{
						buffer.put(bytes);
						expected = LowEntry.mergeBytes(expected, bytes);
					}
					case 2 ->
					{
						int offset = random.nextInt(bytes.length + 1);
						int length = random.nextInt(bytes.length - offset + 1);
						buffer.put(bytes, offset, length);
						expected = LowEntry.mergeBytes(expected, Arrays.copyOfRange(bytes, offset, offset + length));
					}
					case 3 ->
					{
						ByteBuffer part = (random.nextBoolean() ? ByteBuffer.wrap(bytes) : ByteBuffer.allocateDirect(bytes.length).put(bytes).flip());
						part.position(random.nextInt(bytes.length + 1));
						expected = LowEntry.mergeBytes(expected, Arrays.copyOfRange(bytes, part.position(), bytes.length));
						buffer.put(part);
						assertFalse(part.hasRemaining());
					}
					case 4, 5 ->
					{
						int length = random.nextInt(expected.length + 1);
						buffer.erase(length);
						expected = Arrays.copyOfRange(expected, length, expected.length);
					}
					default ->
					{
						int offset = random.nextInt(expected.length + 1);
						int length = random.nextInt(expected.length - offset + 1);
						buffer.erase(offset, length);
						expected = LowEntry.mergeBytes(Arrays.copyOf(expected, offset), Arrays.copyOfRange(expected, offset + length, expected.length));
					}
				}
				assertArrayEquals(expected, buffer.toByteArray());
				assertEquals(expected.length, buffer.remaining());
				assertEquals(expected.length > 0, buffer.hasRemaining());
				assertEquals(expected.length, buffer.toByteBuffer().remaining());
			}
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			buffer.writeToStream(out);
			assertArrayEquals(expected, out.toByteArray());
			assertThrows(IndexOutOfBoundsException.class, () -> buffer.erase(buffer.remaining() + 1));
			assertThrows(IndexOutOfBoundsException.class, () -> buffer.erase(0, -1));
			buffer.reset();
			assertFalse(buffer.hasRemaining());
		}
		assertThrows(IllegalArgumentException.class, () -> new DynamicByteBuffer(-1));
	}
	
	@Test
	void fastByteArrayOutputStream() throws Exception
	{
		for(int seed = 0; seed < 50; seed++)
		{
			Random random = new Random(seed);
			FastByteArrayOutputStream fast = ((seed == 0) ? new FastByteArrayOutputStream() : new FastByteArrayOutputStream(random.nextInt(40)));
			ByteArrayOutputStream expected = new ByteArrayOutputStream();
			for(int i = 0; i < 100; i++)
			{
				byte[] bytes = BytesTest.noise(random.nextInt(30), i);
				int offset = random.nextInt(bytes.length + 1);
				int length = random.nextInt(bytes.length - offset + 1);
				if(random.nextBoolean())
				{
					fast.write((byte) i);
					fast.write(bytes);
					fast.write(bytes, offset, length);
				}
				else
				{
					fast.ensureAdditionalCapacity(1 + bytes.length + length);
					fast.writeUnsafe((byte) i);
					fast.writeUnsafe(bytes);
					fast.writeUnsafe(bytes, offset, length);
				}
				expected.write(i);
				expected.write(bytes);
				expected.write(bytes, offset, length);
				assertArrayEquals(expected.toByteArray(), fast.toByteArray());
				assertEquals(expected.size(), fast.size());
			}
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			fast.writeTo(out);
			assertArrayEquals(expected.toByteArray(), out.toByteArray());
			expected.write(5);
			assertArrayEquals(expected.toByteArray(), fast.toByteArray((byte) 5));
			fast.reset();
			assertEquals(0, fast.size());
		}
		assertNotNull(new FastByteArrayOutputStream(0).toByteArray());
		assertThrows(IllegalArgumentException.class, () -> new FastByteArrayOutputStream(-1));
		for(int[] wrong : new int[][]{{-1, 1}, {6, 0}, {0, -1}, {3, 3}})
		{
			assertThrows(IndexOutOfBoundsException.class, () -> new FastByteArrayOutputStream().write(new byte[5], wrong[0], wrong[1]));
			assertThrows(IndexOutOfBoundsException.class, () -> new FastByteArrayOutputStream().writeUnsafe(new byte[5], wrong[0], wrong[1]));
		}
	}
}
