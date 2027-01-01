package com.mir2.preview.paradox;

import java.io.DataInput;
import java.io.EOFException;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Small little-endian DataInput adapter used by the vendored BSD-3-Clause
 * Paradox reader. This replaces its Guava LittleEndianDataInputStream dependency.
 */
public final class LittleEndianDataInputStream extends FilterInputStream implements DataInput {
    public LittleEndianDataInputStream(InputStream input) {
        super(input);
    }

    @Override public void readFully(byte[] b) throws IOException { readFully(b, 0, b.length); }

    @Override public void readFully(byte[] b, int off, int len) throws IOException {
        int done = 0;
        while (done < len) {
            int n = in.read(b, off + done, len - done);
            if (n < 0) throw new EOFException();
            done += n;
        }
    }

    @Override public int skipBytes(int n) throws IOException {
        int skipped = 0;
        while (skipped < n) {
            long amount = in.skip(n - skipped);
            if (amount <= 0) {
                if (in.read() < 0) break;
                amount = 1;
            }
            skipped += (int) amount;
        }
        return skipped;
    }

    @Override public boolean readBoolean() throws IOException { return readUnsignedByte() != 0; }
    @Override public byte readByte() throws IOException { return (byte) readUnsignedByte(); }

    @Override public int readUnsignedByte() throws IOException {
        int value = in.read();
        if (value < 0) throw new EOFException();
        return value;
    }

    @Override public short readShort() throws IOException { return (short) readUnsignedShort(); }

    @Override public int readUnsignedShort() throws IOException {
        int b0 = readUnsignedByte();
        int b1 = readUnsignedByte();
        return b0 | (b1 << 8);
    }

    @Override public char readChar() throws IOException { return (char) readUnsignedShort(); }

    @Override public int readInt() throws IOException {
        int b0 = readUnsignedByte();
        int b1 = readUnsignedByte();
        int b2 = readUnsignedByte();
        int b3 = readUnsignedByte();
        return b0 | (b1 << 8) | (b2 << 16) | (b3 << 24);
    }

    @Override public long readLong() throws IOException {
        long b0 = readUnsignedByte();
        long b1 = readUnsignedByte();
        long b2 = readUnsignedByte();
        long b3 = readUnsignedByte();
        long b4 = readUnsignedByte();
        long b5 = readUnsignedByte();
        long b6 = readUnsignedByte();
        long b7 = readUnsignedByte();
        return b0 | (b1 << 8) | (b2 << 16) | (b3 << 24) |
               (b4 << 32) | (b5 << 40) | (b6 << 48) | (b7 << 56);
    }

    @Override public float readFloat() throws IOException { return Float.intBitsToFloat(readInt()); }
    @Override public double readDouble() throws IOException { return Double.longBitsToDouble(readLong()); }

    @Override public String readLine() throws IOException {
        StringBuilder line = new StringBuilder();
        int c;
        while ((c = in.read()) != -1) {
            if (c == '\n') break;
            if (c == '\r') {
                in.mark(1);
                int next = in.read();
                if (next != '\n' && next != -1) in.reset();
                break;
            }
            line.append((char) c);
        }
        if (c == -1 && line.length() == 0) return null;
        return line.toString();
    }

    @Override public String readUTF() throws IOException {
        throw new UnsupportedOperationException("UTF records are not part of the Paradox table stream");
    }
}
