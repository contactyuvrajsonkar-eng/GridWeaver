
package com.gridweaver.backend.ingestion;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

public class BoundedLineReader
{
    private static final int DEFAULT_MAX_LINE_BYTES = 65_536;

    private final BufferedInputStream in;
    private final int maxLineBytes;

    public BoundedLineReader(InputStream input)
    {
        this(input, DEFAULT_MAX_LINE_BYTES);
    }

    public BoundedLineReader(InputStream input, int maxLineBytes)
    {
        if (maxLineBytes <= 0)
        {
            throw new IllegalArgumentException("Maximum line size must be positive");
        }

        this.in = new BufferedInputStream(input);
        this.maxLineBytes = maxLineBytes;
    }

    public String readLine()
            throws IOException, LineTooLongException, InvalidUtf8Exception
    {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();

        boolean lineComplete = false;
        boolean pendingCR = false;

        int b;

        while ((b = in.read()) != -1)
        {
            if (b == '\n')
            {
                lineComplete = true;
                break;
            }

            if (pendingCR)
            {
                if (buffer.size() >= maxLineBytes)
                {
                    // Caller must close the connection; do not reuse this reader.
                    throw new LineTooLongException(
                            "Line exceeds " + maxLineBytes + " bytes");
                }

                buffer.write('\r');
                pendingCR = false;
            }

            if (b == '\r')
            {
                pendingCR = true;
            }
            else
            {
                if (buffer.size() >= maxLineBytes)
                {
                    // Caller must close the connection; do not reuse this reader.
                    throw new LineTooLongException(
                            "Line exceeds " + maxLineBytes + " bytes");
                }

                buffer.write(b);
            }
        }

        // JSONL requires newline termination; discard incomplete final lines.
        if (!lineComplete)
        {
            return null;
        }

        byte[] bytes = buffer.toByteArray();

        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder();

        decoder.onMalformedInput(CodingErrorAction.REPORT);
        decoder.onUnmappableCharacter(CodingErrorAction.REPORT);

        try
        {
            return decoder.decode(ByteBuffer.wrap(bytes)).toString();
        }
        catch (CharacterCodingException e)
        {
            throw new InvalidUtf8Exception("Invalid UTF-8 received", e);
        }
    }
}


