package lowentry.ue4.classes.sockets;


public class SocketMessageType
{
	public static final byte	MESSAGE							= 1;
	public static final byte	FUNCTION_CALL					= 2;
	public static final byte	FUNCTION_CALL_RESPONSE			= 3;
	public static final byte	LATENT_FUNCTION_CALL			= 4;
	public static final byte	LATENT_FUNCTION_CALL_RESPONSE	= 5;
	public static final byte	LATENT_FUNCTION_CALL_CANCELED	= 6;
	public static final byte	CONNECTION_VALIDATION			= 7;
	public static final byte	CONNECTION_VALIDATION_RESPONSE	= 8;
	public static final byte	UNRELIABLE_MESSAGE				= 9;
	public static final byte	SIMULATED_UNRELIABLE_MESSAGE	= 10;
}
