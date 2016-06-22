package lowentry.ue4.classes.internal;


import java.util.Arrays;
import java.util.Random;

import lowentry.ue4.classes.AesKey;


/**
 * AES CBC implementation, with some modifications:<br>
 * <br>
 * - Added a random 4 byte IV at the start. This way encryptions using the same key and data won't return the same bytes.<br>
 * <br>
 * - The padding has been changed to random bytes, with the last 4 bits (that have a value of 0 to 15) containing the length of the padding. This way incorrect decryptions will return a random amount of bytes, instead of almost always returning a multiple of 16 minus 1. Besides that, this padding can't be analyzed anymore to detect a potential correct decryption.<br>
 * <br>
 * - Added an optional validation hash to determine the data was (probably) not modified.
 */
public class EncryptionAes
{
	private final static Random	RANDOM		= new Random();
	
	
	private static final int	IV_LENGTH	= 4;
	private static final int	HASH_LENGTH	= 2;
	
	private static final int[]	sbox		= new int[]{0x63, 0x7C, 0x77, 0x7B, 0xF2, 0x6B, 0x6F, 0xC5, 0x30, 0x01, 0x67, 0x2B, 0xFE, 0xD7, 0xAB, 0x76, 0xCA, 0x82, 0xC9, 0x7D, 0xFA, 0x59, 0x47, 0xF0, 0xAD, 0xD4, 0xA2, 0xAF, 0x9C, 0xA4, 0x72, 0xC0, 0xB7, 0xFD, 0x93, 0x26, 0x36, 0x3F, 0xF7, 0xCC, 0x34, 0xA5, 0xE5, 0xF1, 0x71, 0xD8, 0x31, 0x15, 0x04, 0xC7, 0x23, 0xC3, 0x18, 0x96, 0x05, 0x9A, 0x07, 0x12, 0x80, 0xE2, 0xEB, 0x27, 0xB2, 0x75, 0x09, 0x83, 0x2C, 0x1A, 0x1B, 0x6E, 0x5A, 0xA0, 0x52, 0x3B, 0xD6, 0xB3, 0x29, 0xE3, 0x2F, 0x84, 0x53, 0xD1, 0x00, 0xED, 0x20, 0xFC, 0xB1, 0x5B, 0x6A, 0xCB, 0xBE, 0x39, 0x4A, 0x4C, 0x58, 0xCF, 0xD0, 0xEF, 0xAA, 0xFB, 0x43, 0x4D, 0x33, 0x85, 0x45, 0xF9, 0x02, 0x7F, 0x50, 0x3C, 0x9F, 0xA8, 0x51, 0xA3, 0x40, 0x8F, 0x92, 0x9D, 0x38, 0xF5, 0xBC, 0xB6, 0xDA, 0x21, 0x10, 0xFF, 0xF3, 0xD2, 0xCD, 0x0C, 0x13, 0xEC, 0x5F, 0x97, 0x44, 0x17, 0xC4, 0xA7, 0x7E, 0x3D, 0x64, 0x5D, 0x19, 0x73, 0x60, 0x81, 0x4F, 0xDC, 0x22, 0x2A, 0x90, 0x88, 0x46, 0xEE, 0xB8, 0x14, 0xDE, 0x5E, 0x0B, 0xDB, 0xE0, 0x32, 0x3A, 0x0A, 0x49, 0x06, 0x24, 0x5C, 0xC2, 0xD3, 0xAC, 0x62, 0x91, 0x95, 0xE4, 0x79, 0xE7, 0xC8, 0x37, 0x6D, 0x8D, 0xD5, 0x4E, 0xA9, 0x6C, 0x56, 0xF4, 0xEA, 0x65, 0x7A, 0xAE, 0x08, 0xBA, 0x78, 0x25, 0x2E, 0x1C, 0xA6, 0xB4, 0xC6, 0xE8, 0xDD, 0x74, 0x1F, 0x4B, 0xBD, 0x8B, 0x8A, 0x70, 0x3E, 0xB5, 0x66, 0x48, 0x03, 0xF6, 0x0E, 0x61, 0x35, 0x57, 0xB9, 0x86, 0xC1, 0x1D, 0x9E, 0xE1, 0xF8, 0x98, 0x11, 0x69, 0xD9, 0x8E, 0x94, 0x9B, 0x1E, 0x87, 0xE9, 0xCE, 0x55, 0x28, 0xDF, 0x8C, 0xA1, 0x89, 0x0D, 0xBF, 0xE6, 0x42, 0x68, 0x41, 0x99, 0x2D, 0x0F, 0xB0, 0x54, 0xBB, 0x16};
	private static final int[]	invSbox		= new int[]{0x52, 0x09, 0x6A, 0xD5, 0x30, 0x36, 0xA5, 0x38, 0xBF, 0x40, 0xA3, 0x9E, 0x81, 0xF3, 0xD7, 0xFB, 0x7C, 0xE3, 0x39, 0x82, 0x9B, 0x2F, 0xFF, 0x87, 0x34, 0x8E, 0x43, 0x44, 0xC4, 0xDE, 0xE9, 0xCB, 0x54, 0x7B, 0x94, 0x32, 0xA6, 0xC2, 0x23, 0x3D, 0xEE, 0x4C, 0x95, 0x0B, 0x42, 0xFA, 0xC3, 0x4E, 0x08, 0x2E, 0xA1, 0x66, 0x28, 0xD9, 0x24, 0xB2, 0x76, 0x5B, 0xA2, 0x49, 0x6D, 0x8B, 0xD1, 0x25, 0x72, 0xF8, 0xF6, 0x64, 0x86, 0x68, 0x98, 0x16, 0xD4, 0xA4, 0x5C, 0xCC, 0x5D, 0x65, 0xB6, 0x92, 0x6C, 0x70, 0x48, 0x50, 0xFD, 0xED, 0xB9, 0xDA, 0x5E, 0x15, 0x46, 0x57, 0xA7, 0x8D, 0x9D, 0x84, 0x90, 0xD8, 0xAB, 0x00, 0x8C, 0xBC, 0xD3, 0x0A, 0xF7, 0xE4, 0x58, 0x05, 0xB8, 0xB3, 0x45, 0x06, 0xD0, 0x2C, 0x1E, 0x8F, 0xCA, 0x3F, 0x0F, 0x02, 0xC1, 0xAF, 0xBD, 0x03, 0x01, 0x13, 0x8A, 0x6B, 0x3A, 0x91, 0x11, 0x41, 0x4F, 0x67, 0xDC, 0xEA, 0x97, 0xF2, 0xCF, 0xCE, 0xF0, 0xB4, 0xE6, 0x73, 0x96, 0xAC, 0x74, 0x22, 0xE7, 0xAD, 0x35, 0x85, 0xE2, 0xF9, 0x37, 0xE8, 0x1C, 0x75, 0xDF, 0x6E, 0x47, 0xF1, 0x1A, 0x71, 0x1D, 0x29, 0xC5, 0x89, 0x6F, 0xB7, 0x62, 0x0E, 0xAA, 0x18, 0xBE, 0x1B, 0xFC, 0x56, 0x3E, 0x4B, 0xC6, 0xD2, 0x79, 0x20, 0x9A, 0xDB, 0xC0, 0xFE, 0x78, 0xCD, 0x5A, 0xF4, 0x1F, 0xDD, 0xA8, 0x33, 0x88, 0x07, 0xC7, 0x31, 0xB1, 0x12, 0x10, 0x59, 0x27, 0x80, 0xEC, 0x5F, 0x60, 0x51, 0x7F, 0xA9, 0x19, 0xB5, 0x4A, 0x0D, 0x2D, 0xE5, 0x7A, 0x9F, 0x93, 0xC9, 0x9C, 0xEF, 0xA0, 0xE0, 0x3B, 0x4D, 0xAE, 0x2A, 0xF5, 0xB0, 0xC8, 0xEB, 0xBB, 0x3C, 0x83, 0x53, 0x99, 0x61, 0x17, 0x2B, 0x04, 0x7E, 0xBA, 0x77, 0xD6, 0x26, 0xE1, 0x69, 0x14, 0x63, 0x55, 0x21, 0x0C, 0x7D};
	private static final int[]	rcon		= new int[]{0x8d, 0x01, 0x02, 0x04, 0x08, 0x10, 0x20, 0x40, 0x80, 0x1b, 0x36, 0x6c, 0xd8, 0xab, 0x4d, 0x9a, 0x2f, 0x5e, 0xbc, 0x63, 0xc6, 0x97, 0x35, 0x6a, 0xd4, 0xb3, 0x7d, 0xfa, 0xef, 0xc5, 0x91, 0x39, 0x72, 0xe4, 0xd3, 0xbd, 0x61, 0xc2, 0x9f, 0x25, 0x4a, 0x94, 0x33, 0x66, 0xcc, 0x83, 0x1d, 0x3a, 0x74, 0xe8, 0xcb, 0x8d, 0x01, 0x02, 0x04, 0x08, 0x10, 0x20, 0x40, 0x80, 0x1b, 0x36, 0x6c, 0xd8, 0xab, 0x4d, 0x9a, 0x2f, 0x5e, 0xbc, 0x63, 0xc6, 0x97, 0x35, 0x6a, 0xd4, 0xb3, 0x7d, 0xfa, 0xef, 0xc5, 0x91, 0x39, 0x72, 0xe4, 0xd3, 0xbd, 0x61, 0xc2, 0x9f, 0x25, 0x4a, 0x94, 0x33, 0x66, 0xcc, 0x83, 0x1d, 0x3a, 0x74, 0xe8, 0xcb, 0x8d, 0x01, 0x02, 0x04, 0x08, 0x10, 0x20, 0x40, 0x80, 0x1b, 0x36, 0x6c, 0xd8, 0xab, 0x4d, 0x9a, 0x2f, 0x5e, 0xbc, 0x63, 0xc6, 0x97, 0x35, 0x6a, 0xd4, 0xb3, 0x7d, 0xfa, 0xef, 0xc5, 0x91, 0x39, 0x72, 0xe4, 0xd3, 0xbd, 0x61, 0xc2, 0x9f, 0x25, 0x4a, 0x94, 0x33, 0x66, 0xcc, 0x83, 0x1d, 0x3a, 0x74, 0xe8, 0xcb, 0x8d, 0x01, 0x02, 0x04, 0x08, 0x10, 0x20, 0x40, 0x80, 0x1b, 0x36, 0x6c, 0xd8, 0xab, 0x4d, 0x9a, 0x2f, 0x5e, 0xbc, 0x63, 0xc6, 0x97, 0x35, 0x6a, 0xd4, 0xb3, 0x7d, 0xfa, 0xef, 0xc5, 0x91, 0x39, 0x72, 0xe4, 0xd3, 0xbd, 0x61, 0xc2, 0x9f, 0x25, 0x4a, 0x94, 0x33, 0x66, 0xcc, 0x83, 0x1d, 0x3a, 0x74, 0xe8, 0xcb, 0x8d, 0x01, 0x02, 0x04, 0x08, 0x10, 0x20, 0x40, 0x80, 0x1b, 0x36, 0x6c, 0xd8, 0xab, 0x4d, 0x9a, 0x2f, 0x5e, 0xbc, 0x63, 0xc6, 0x97, 0x35, 0x6a, 0xd4, 0xb3, 0x7d, 0xfa, 0xef, 0xc5, 0x91, 0x39, 0x72, 0xe4, 0xd3, 0xbd, 0x61, 0xc2, 0x9f, 0x25, 0x4a, 0x94, 0x33, 0x66, 0xcc, 0x83, 0x1d, 0x3a, 0x74, 0xe8, 0xcb};
	private static byte[]		pearson		= new byte[]{(byte) 0x62, (byte) 0x06, (byte) 0x55, (byte) 0x96, (byte) 0x24, (byte) 0x17, (byte) 0x70, (byte) 0xA4, (byte) 0x87, (byte) 0xCF, (byte) 0xA9, (byte) 0x05, (byte) 0x1A, (byte) 0x40, (byte) 0xA5, (byte) 0xDB, (byte) 0x3D, (byte) 0x14, (byte) 0x44, (byte) 0x59, (byte) 0x82, (byte) 0x3F, (byte) 0x34, (byte) 0x66, (byte) 0x18, (byte) 0xE5, (byte) 0x84, (byte) 0xF5, (byte) 0x50, (byte) 0xD8, (byte) 0xC3, (byte) 0x73, (byte) 0x5A, (byte) 0xA8, (byte) 0x9C, (byte) 0xCB, (byte) 0xB1, (byte) 0x78, (byte) 0x02, (byte) 0xBE, (byte) 0xBC, (byte) 0x07, (byte) 0x64, (byte) 0xB9, (byte) 0xAE, (byte) 0xF3, (byte) 0xA2, (byte) 0x0A, (byte) 0xED, (byte) 0x12, (byte) 0xFD, (byte) 0xE1, (byte) 0x08, (byte) 0xD0, (byte) 0xAC, (byte) 0xF4, (byte) 0xFF, (byte) 0x7E, (byte) 0x65, (byte) 0x4F, (byte) 0x91, (byte) 0xEB, (byte) 0xE4, (byte) 0x79, (byte) 0x7B, (byte) 0xFB, (byte) 0x43, (byte) 0xFA, (byte) 0xA1, (byte) 0x00, (byte) 0x6B, (byte) 0x61, (byte) 0xF1, (byte) 0x6F, (byte) 0xB5, (byte) 0x52, (byte) 0xF9, (byte) 0x21, (byte) 0x45, (byte) 0x37, (byte) 0x3B, (byte) 0x99, (byte) 0x1D, (byte) 0x09, (byte) 0xD5, (byte) 0xA7, (byte) 0x54, (byte) 0x5D, (byte) 0x1E, (byte) 0x2E, (byte) 0x5E, (byte) 0x4B, (byte) 0x97, (byte) 0x72, (byte) 0x49, (byte) 0xDE, (byte) 0xC5, (byte) 0x60, (byte) 0xD2, (byte) 0x2D, (byte) 0x10, (byte) 0xE3, (byte) 0xF8, (byte) 0xCA, (byte) 0x33, (byte) 0x98, (byte) 0xFC, (byte) 0x7D, (byte) 0x51, (byte) 0xCE, (byte) 0xD7, (byte) 0xBA, (byte) 0x27, (byte) 0x9E, (byte) 0xB2, (byte) 0xBB, (byte) 0x83, (byte) 0x88, (byte) 0x01, (byte) 0x31, (byte) 0x32, (byte) 0x11, (byte) 0x8D, (byte) 0x5B, (byte) 0x2F, (byte) 0x81, (byte) 0x3C, (byte) 0x63, (byte) 0x9A, (byte) 0x23, (byte) 0x56, (byte) 0xAB, (byte) 0x69, (byte) 0x22, (byte) 0x26, (byte) 0xC8, (byte) 0x93, (byte) 0x3A, (byte) 0x4D, (byte) 0x76, (byte) 0xAD, (byte) 0xF6, (byte) 0x4C, (byte) 0xFE, (byte) 0x85, (byte) 0xE8, (byte) 0xC4, (byte) 0x90, (byte) 0xC6, (byte) 0x7C, (byte) 0x35, (byte) 0x04, (byte) 0x6C, (byte) 0x4A, (byte) 0xDF, (byte) 0xEA, (byte) 0x86, (byte) 0xE6, (byte) 0x9D, (byte) 0x8B, (byte) 0xBD, (byte) 0xCD, (byte) 0xC7, (byte) 0x80, (byte) 0xB0, (byte) 0x13, (byte) 0xD3, (byte) 0xEC, (byte) 0x7F, (byte) 0xC0, (byte) 0xE7, (byte) 0x46, (byte) 0xE9, (byte) 0x58, (byte) 0x92, (byte) 0x2C, (byte) 0xB7, (byte) 0xC9, (byte) 0x16, (byte) 0x53, (byte) 0x0D, (byte) 0xD6, (byte) 0x74, (byte) 0x6D, (byte) 0x9F, (byte) 0x20, (byte) 0x5F, (byte) 0xE2, (byte) 0x8C, (byte) 0xDC, (byte) 0x39, (byte) 0x0C, (byte) 0xDD, (byte) 0x1F, (byte) 0xD1, (byte) 0xB6, (byte) 0x8F, (byte) 0x5C, (byte) 0x95, (byte) 0xB8, (byte) 0x94, (byte) 0x3E, (byte) 0x71, (byte) 0x41, (byte) 0x25, (byte) 0x1B, (byte) 0x6A, (byte) 0xA6, (byte) 0x03, (byte) 0x0E, (byte) 0xCC, (byte) 0x48, (byte) 0x15, (byte) 0x29, (byte) 0x38, (byte) 0x42, (byte) 0x1C, (byte) 0xC1, (byte) 0x28, (byte) 0xD9, (byte) 0x19, (byte) 0x36, (byte) 0xB3, (byte) 0x75, (byte) 0xEE, (byte) 0x57, (byte) 0xF0, (byte) 0x9B, (byte) 0xB4, (byte) 0xAA, (byte) 0xF2, (byte) 0xD4, (byte) 0xBF, (byte) 0xA3, (byte) 0x4E, (byte) 0xDA, (byte) 0x89, (byte) 0xC2, (byte) 0xAF, (byte) 0x6E, (byte) 0x2B, (byte) 0x77, (byte) 0xE0, (byte) 0x47, (byte) 0x7A, (byte) 0x8E, (byte) 0x2A, (byte) 0xA0, (byte) 0x68, (byte) 0x30, (byte) 0xF7, (byte) 0x67, (byte) 0x0F, (byte) 0x0B, (byte) 0x8A, (byte) 0xEF};
	
	private static final byte	b102		= (byte) 0x02;
	private static final byte	b103		= (byte) 0x03;
	private static final byte	b202		= (byte) 0x0e;
	private static final byte	b203		= (byte) 0x0b;
	private static final byte	b204		= (byte) 0x0d;
	private static final byte	b205		= (byte) 0x09;
	
	private static final byte[]	ffMulCache	= new byte[32768];
	
	
	private int					nk			= 0;
	private int					nr			= 0;
	private byte[][]			w			= null;
	
	private byte[][]			statecache	= null;
	private byte[][]			laststate	= null;
	private byte[][]			tmpstate	= null;
	
	
	static
	{
		for(int i = 0; i < 128; i++)
		{
			for(int j = 0; j < 256; j++)
			{
				ffMulCache[(i * 256) + j] = ffMulCalc((byte) i, (byte) j);
			}
		}
	}
	
	
	private void initialize()
	{
		statecache = new byte[4][4];
		laststate = new byte[4][4];
		tmpstate = new byte[4][4];
	}
	
	
	private byte[] generateValidationHash(byte[] data)
	{
		if(data.length <= 0)
		{
			return new byte[0];
		}
		byte[] hh = new byte[HASH_LENGTH];
		for(int j = 0; j < hh.length; j++)
		{
			byte h = pearson[((data[0] + j) & 0xff) % 256];
			for(int i = 1; i < data.length; i++)
			{
				h = pearson[(h ^ data[i & 0xff]) & 0xff];
			}
			hh[j] = h;
		}
		return hh;
	}
	
	private void xorFuncState(byte[][] state, final byte[][] last)
	{
		for(int c = 0; c < 4; c++)
		{
			for(int l = 0; l < 4; l++)
			{
				state[l][c] ^= last[l][c];
			}
		}
	}
	
	private void xorFunc(byte[] a, byte[] b)
	{
		for(int i = 0; i < a.length; i++)
		{
			a[i] ^= b[i];
		}
	}
	
	private void fill(byte[][] dest, final byte[][] state)
	{
		for(int c = 0; c < 4; c++)
		{
			for(int l = 0; l < 4; l++)
			{
				dest[l][c] = state[l][c];
			}
		}
	}
	
	private byte[] copy(final byte[] a)
	{
		return Arrays.copyOf(a, a.length);
	}
	
	private void subWord(byte[] in)
	{
		for(int i = 0; i < in.length; i++)
		{
			in[i] = (byte) (sbox[in[i] & 0x000000ff] & 0xff);
		}
	}
	
	private void rotateWord(byte[] input)
	{
		byte input0 = input[0];
		input[0] = input[1];
		input[1] = input[2];
		input[2] = input[3];
		input[3] = input0;
	}
	
	private void addRoundKey(byte[][] state, final int round)
	{
		int roundx4 = round * 4;
		for(int c = 0; c < 4; c++)
		{
			for(int l = 0; l < 4; l++)
			{
				state[l][c] ^= w[roundx4 + c][l];
			}
		}
	}
	
	private void subBytes(byte[][] state)
	{
		for(int row = 0; row < 4; row++)
		{
			for(int col = 0; col < 4; col++)
			{
				state[row][col] = (byte) (sbox[(state[row][col] & 0x000000ff)] & 0xff);
			}
		}
	}
	
	private void invSubBytes(byte[][] state)
	{
		for(int row = 0; row < 4; row++)
		{
			for(int col = 0; col < 4; col++)
			{
				state[row][col] = (byte) (invSbox[(state[row][col] & 0x000000ff)] & 0xff);
			}
		}
	}
	
	private void shiftRows(byte[][] state)
	{
		byte state10 = state[1][0];
		state[1][0] = state[1][1];
		state[1][1] = state[1][2];
		state[1][2] = state[1][3];
		state[1][3] = state10;
		
		byte state20 = state[2][0];
		byte state21 = state[2][1];
		state[2][0] = state[2][2];
		state[2][1] = state[2][3];
		state[2][2] = state20;
		state[2][3] = state21;
		
		byte state33 = state[3][3];
		state[3][3] = state[3][2];
		state[3][2] = state[3][1];
		state[3][1] = state[3][0];
		state[3][0] = state33;
	}
	
	private void invShiftRows(byte[][] state)
	{
		byte state10 = state[1][0];
		state[1][0] = state[1][3];
		state[1][3] = state[1][2];
		state[1][2] = state[1][1];
		state[1][1] = state10;
		
		byte state20 = state[2][0];
		byte state21 = state[2][1];
		state[2][1] = state[2][3];
		state[2][0] = state[2][2];
		state[2][3] = state21;
		state[2][2] = state20;
		
		byte state33 = state[3][3];
		state[3][3] = state[3][0];
		state[3][0] = state[3][1];
		state[3][1] = state[3][2];
		state[3][2] = state33;
	}
	
	private void invMixColumns(byte[][] s)
	{
		for(int c = 0; c < 4; c++)
		{
			byte s0c = (byte) (ffMul(b202, s[0][c]) ^ ffMul(b203, s[1][c]) ^ ffMul(b204, s[2][c]) ^ ffMul(b205, s[3][c]));
			byte s1c = (byte) (ffMul(b205, s[0][c]) ^ ffMul(b202, s[1][c]) ^ ffMul(b203, s[2][c]) ^ ffMul(b204, s[3][c]));
			byte s2c = (byte) (ffMul(b204, s[0][c]) ^ ffMul(b205, s[1][c]) ^ ffMul(b202, s[2][c]) ^ ffMul(b203, s[3][c]));
			byte s3c = (byte) (ffMul(b203, s[0][c]) ^ ffMul(b204, s[1][c]) ^ ffMul(b205, s[2][c]) ^ ffMul(b202, s[3][c]));
			
			s[0][c] = s0c;
			s[1][c] = s1c;
			s[2][c] = s2c;
			s[3][c] = s3c;
		}
	}
	
	private void mixColumns(byte[][] s)
	{
		for(int c = 0; c < 4; c++)
		{
			byte s0c = (byte) (ffMul(b102, s[0][c]) ^ ffMul(b103, s[1][c]) ^ s[2][c] ^ s[3][c]);
			byte s1c = (byte) (s[0][c] ^ ffMul(b102, s[1][c]) ^ ffMul(b103, s[2][c]) ^ s[3][c]);
			byte s2c = (byte) (s[0][c] ^ s[1][c] ^ ffMul(b102, s[2][c]) ^ ffMul(b103, s[3][c]));
			byte s3c = (byte) (ffMul(b103, s[0][c]) ^ s[1][c] ^ s[2][c] ^ ffMul(b102, s[3][c]));
			
			s[0][c] = s0c;
			s[1][c] = s1c;
			s[2][c] = s2c;
			s[3][c] = s3c;
		}
	}
	
	private byte[] deletePadding(final byte[] input, final boolean addedValidationHash)
	{
		byte paddingLength = (byte) (input[input.length - 1] & 0x0f);
		int newSize = input.length - paddingLength - 1;
		if(addedValidationHash)
		{
			newSize -= HASH_LENGTH;
		}
		if(newSize <= 0)
		{
			return new byte[0];
		}
		
		if(addedValidationHash)
		{
			byte[] output = new byte[newSize];
			System.arraycopy(input, HASH_LENGTH, output, 0, newSize);
			return output;
		}
		else
		{
			return Arrays.copyOf(input, newSize);
		}
	}
	
	private static byte ffMul(final byte a, final byte b)
	{
		int aa = a & 0xff;
		int bb = b & 0xff;
		return ffMulCache[(aa * 256) + bb];
	}
	
	private static byte ffMulCalc(final byte a, final byte b)
	{
		byte aa = a;
		byte bb = b;
		byte r = 0;
		byte t;
		while(aa != 0)
		{
			if((aa & 1) != 0)
			{
				r ^= bb;
			}
			t = (byte) (bb & 0x80);
			bb <<= 1;
			if(t != 0)
			{
				bb ^= 0x1b;
			}
			aa &= 0xff;
			aa >>= 1;
		}
		return r;
	}
	
	private void putIvInLastState(byte[] bytes)
	{
		if((IV_LENGTH <= 0) || (bytes.length < IV_LENGTH))
		{
			return;
		}
		
		int ivi = 0;
		for(int row = 0; row < 4; row++)
		{
			for(int col = 0; col < 4; col++)
			{
				laststate[row][col] = bytes[ivi];
				ivi++;
				if(ivi == IV_LENGTH)
				{
					ivi = 0;
				}
			}
			ivi--;
			if(ivi == -1)
			{
				ivi += IV_LENGTH;
			}
		}
	}
	
	private byte[] randomBytes(int length)
	{
		byte[] bytes = new byte[length];
		RANDOM.nextBytes(bytes);
		return bytes;
	}
	
	private boolean areBytesEqual(byte[] a, byte[] b)
	{
		if((a == null) || (b == null))
		{
			return false;
		}
		if(a == b)
		{
			return true;
		}
		if(a.length != b.length)
		{
			return false;
		}
		
		for(int i = 0; i < a.length; i++)
		{
			if(a[i] != b[i])
			{
				return false;
			}
		}
		return true;
	}
	
	private void encryptBloc(byte[] in)
	{
		{
			int im4 = 0;
			int im4x4 = 0;
			int id4 = 0;
			for(int i = 0; i < in.length; i++)
			{
				statecache[id4][im4] = in[im4x4 + id4];
				im4++;
				im4x4 += 4;
				if(im4 == 4)
				{
					im4 = 0;
					im4x4 = 0;
					id4++;
				}
			}
		}
		xorFuncState(statecache, laststate);
		
		addRoundKey(statecache, 0);
		for(int round = 1; round < nr; round++)
		{
			subBytes(statecache);
			shiftRows(statecache);
			mixColumns(statecache);
			addRoundKey(statecache, round);
		}
		subBytes(statecache);
		shiftRows(statecache);
		addRoundKey(statecache, nr);
		
		{
			int im4 = 0;
			int im4x4 = 0;
			int id4 = 0;
			for(int i = 0; i < in.length; i++)
			{
				in[im4x4 + id4] = statecache[id4][im4];
				im4++;
				im4x4 += 4;
				if(im4 == 4)
				{
					im4 = 0;
					im4x4 = 0;
					id4++;
				}
			}
		}
		
		byte[][] tmp = laststate;
		laststate = statecache;
		statecache = tmp;
	}
	
	private void decryptBloc(byte[] in)
	{
		{
			int im4 = 0;
			int im4x4 = 0;
			int id4 = 0;
			for(int i = 0; i < in.length; i++)
			{
				statecache[id4][im4] = in[im4x4 + id4];
				im4++;
				im4x4 += 4;
				if(im4 == 4)
				{
					im4 = 0;
					im4x4 = 0;
					id4++;
				}
			}
		}
		fill(tmpstate, statecache);
		
		addRoundKey(statecache, nr);
		for(int round = nr - 1; round >= 1; round--)
		{
			invSubBytes(statecache);
			invShiftRows(statecache);
			addRoundKey(statecache, round);
			invMixColumns(statecache);
		}
		invSubBytes(statecache);
		invShiftRows(statecache);
		addRoundKey(statecache, 0);
		
		xorFuncState(statecache, laststate);
		
		{
			int im4 = 0;
			int im4x4 = 0;
			int id4 = 0;
			for(int i = 0; i < in.length; i++)
			{
				in[im4x4 + id4] = statecache[id4][im4];
				im4++;
				im4x4 += 4;
				if(im4 == 4)
				{
					im4 = 0;
					im4x4 = 0;
					id4++;
				}
			}
		}
		
		byte[][] tmp = laststate;
		laststate = tmpstate;
		tmpstate = tmp;
	}
	
	private byte[][] generateSubkeys(final byte[] key)
	{
		byte[][] tmp = new byte[4 * (nr + 1)][4];
		int i = 0;
		while(i < nk)
		{
			tmp[i][0] = key[i * 4];
			tmp[i][1] = key[(i * 4) + 1];
			tmp[i][2] = key[(i * 4) + 2];
			tmp[i][3] = key[(i * 4) + 3];
			i++;
		}
		i = nk;
		byte[] temp = new byte[4];
		while(i < (4 * (nr + 1)))
		{
			for(int k = 0; k < 4; k++)
			{
				temp[k] = tmp[i - 1][k];
			}
			if((i % nk) == 0)
			{
				rotateWord(temp);
				subWord(temp);
				temp[0] = (byte) (temp[0] ^ (rcon[i / nk] & 0xff));
			}
			else if((nk > 6) && ((i % nk) == 4))
			{
				subWord(temp);
			}
			byte[] newtmpi = copy(tmp[i - nk]);
			xorFunc(newtmpi, temp);
			tmp[i] = newtmpi;
			i++;
		}
		return tmp;
	}
	
	private byte[] fixKey(final byte[] key)
	{
		if(key.length == 0)
		{
			return new byte[]{1, 2, 3, 4};
		}
		if((key.length % 4) == 0)
		{
			return key;
		}
		int fixedKeySize = (int) (Math.ceil(key.length / 4.0) * 4);
		byte[] fixedKey = new byte[fixedKeySize];
		System.arraycopy(key, 0, fixedKey, 0, key.length);
		for(int i = key.length; i < fixedKeySize; i++)
		{
			fixedKey[i] = key[(i - key.length) % key.length];
		}
		return fixedKey;
	}
	
	private byte[] _encrypt(final byte[] in, final AesKey key, final boolean addValidationHash)
	{
		if((key == null) || (key.length <= 0) || (key.subkeys == null))
		{
			return new byte[0];
		}
		
		initialize();
		
		nk = key.length / 4;
		nr = nk + 6;
		
		byte[] iv = randomBytes(IV_LENGTH);
		putIvInLastState(iv);
		
		int hashLength = (addValidationHash ? HASH_LENGTH : 0);
		
		int length = 16 - ((in.length + hashLength) % 16);
		byte[] padding = randomBytes(length);
		padding[padding.length - 1] = (byte) ((length - 1) | (padding[padding.length - 1] << 4));
		
		byte[] tmp = new byte[IV_LENGTH + in.length + hashLength + length];
		byte[] bloc = new byte[16];
		
		w = key.subkeys;
		
		System.arraycopy(iv, 0, tmp, 0, IV_LENGTH);
		
		if(addValidationHash)
		{
			byte[] hash = generateValidationHash(in);
			System.arraycopy(hash, 0, bloc, 0, HASH_LENGTH);
		}
		
		int i;
		int padi = 0;
		int im16 = (hashLength % 16);
		for(i = hashLength; i < (in.length + length + hashLength); i++)
		{
			if((i > 0) && (im16 == 0))
			{
				encryptBloc(bloc);
				System.arraycopy(bloc, 0, tmp, (i - 16) + IV_LENGTH, bloc.length);
			}
			if((i - hashLength) < in.length)
			{
				bloc[im16] = in[i - hashLength];
			}
			else
			{
				bloc[im16] = padding[padi];
				padi++;
			}
			
			im16++;
			if(im16 == 16)
			{
				im16 = 0;
			}
		}
		encryptBloc(bloc);
		System.arraycopy(bloc, 0, tmp, (i - 16) + IV_LENGTH, bloc.length);
		return tmp;
	}
	
	private byte[] _decrypt(final byte[] in, final AesKey key, final boolean addedValidationHash)
	{
		if((key == null) || (key.length <= 0) || (key.subkeys == null))
		{
			return new byte[0];
		}
		if((in.length - IV_LENGTH) < 16)
		{
			return new byte[0];
		}
		if(((in.length - IV_LENGTH) % 16) != 0)
		{
			return new byte[0];
		}
		
		initialize();
		
		putIvInLastState(in);
		
		byte[] tmp = new byte[in.length - IV_LENGTH];
		byte[] bloc = new byte[16];
		
		nk = key.length / 4;
		nr = nk + 6;
		w = key.subkeys;
		
		int i;
		int im16 = 0;
		for(i = 0; i < tmp.length; i++)
		{
			if((i > 0) && (im16 == 0))
			{
				decryptBloc(bloc);
				System.arraycopy(bloc, 0, tmp, i - 16, bloc.length);
			}
			if(i < tmp.length)
			{
				bloc[im16] = in[i + IV_LENGTH];
			}
			
			im16++;
			if(im16 == 16)
			{
				im16 = 0;
			}
		}
		decryptBloc(bloc);
		System.arraycopy(bloc, 0, tmp, i - 16, bloc.length);
		
		if(addedValidationHash)
		{
			byte[] hash = new byte[HASH_LENGTH];
			System.arraycopy(tmp, 0, hash, 0, HASH_LENGTH);
			
			tmp = deletePadding(tmp, true);
			
			byte[] generatedHash = generateValidationHash(tmp);
			if(!areBytesEqual(hash, generatedHash))
			{
				return new byte[0];
			}
			return tmp;
		}
		
		return deletePadding(tmp, false);
	}
	
	
	public static AesKey createKey(final byte[] key)
	{
		EncryptionAes aes = new EncryptionAes();
		byte[] fixedKey = aes.fixKey(key);
		aes.nk = fixedKey.length / 4;
		aes.nr = aes.nk + 6;
		byte[][] subkeys = aes.generateSubkeys(fixedKey);
		return new AesKey(fixedKey.length, subkeys);
	}
	
	
	public static byte[] encrypt(final byte[] data, final AesKey key, final boolean addValidationHash)
	{
		return new EncryptionAes()._encrypt(data, key, addValidationHash);
	}
	
	public static byte[] decrypt(final byte[] data, final AesKey key, final boolean addedValidationHash)
	{
		return new EncryptionAes()._decrypt(data, key, addedValidationHash);
	}
	
	
	public static byte[] encrypt(final byte[] data, final byte[] key, final boolean addValidationHash)
	{
		return new EncryptionAes()._encrypt(data, createKey(key), addValidationHash);
	}
	
	public static byte[] decrypt(final byte[] data, final byte[] key, final boolean addedValidationHash)
	{
		return new EncryptionAes()._decrypt(data, createKey(key), addedValidationHash);
	}
}
