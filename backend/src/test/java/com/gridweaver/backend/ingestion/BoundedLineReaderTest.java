package com.gridweaver.backend.ingestion;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

public class BoundedLineReaderTest
{
    @Test
    void shouldReadNormalLine() throws Exception
    {
        ByteArrayInputStream stream =
                new ByteArrayInputStream("abc\n".getBytes(StandardCharsets.UTF_8));

        BoundedLineReader reader = new BoundedLineReader(stream, 10);

        assertEquals("abc", reader.readLine());
    }
    @Test
    void shouldRemoveCarriageReturnFromCRLF() throws Exception
    {
        ByteArrayInputStream stream =
                new ByteArrayInputStream("abc\r\n".getBytes(StandardCharsets.UTF_8));

        BoundedLineReader reader = new BoundedLineReader(stream, 10);

        assertEquals("abc", reader.readLine());
    }
    @Test
    void shouldPreserveCarriageReturnInsideLine() throws Exception
    {
        ByteArrayInputStream stream =
                new ByteArrayInputStream("a\rb\n".getBytes(StandardCharsets.UTF_8));

        BoundedLineReader reader = new BoundedLineReader(stream, 10);

        assertEquals("a\rb", reader.readLine());
    }
    @Test
    void shouldReadEmptyLine() throws Exception
    {
        ByteArrayInputStream stream =
                new ByteArrayInputStream("\n".getBytes(StandardCharsets.UTF_8));

        BoundedLineReader reader = new BoundedLineReader(stream, 10);

        assertEquals("", reader.readLine());
    }
    @Test
    void shouldReturnNullForIncompleteLine() throws Exception
    {
        ByteArrayInputStream stream =
                new ByteArrayInputStream("abc".getBytes(StandardCharsets.UTF_8));

        BoundedLineReader reader = new BoundedLineReader(stream, 10);

        assertEquals(null, reader.readLine());
    }
    @Test
    void shouldAcceptLineAtMaximumSize() throws Exception
    {
        ByteArrayInputStream stream =
                new ByteArrayInputStream("1234567890\n".getBytes(StandardCharsets.UTF_8));

        BoundedLineReader reader = new BoundedLineReader(stream, 10);

        assertEquals("1234567890", reader.readLine());
    }
    @Test
    void shouldRejectLineAboveMaximumSize()
    {
        ByteArrayInputStream stream =
                new ByteArrayInputStream("12345678901\n".getBytes(StandardCharsets.UTF_8));

        BoundedLineReader reader = new BoundedLineReader(stream, 10);

        assertThrows(LineTooLongException.class, reader::readLine);
    }
    @Test
    void shouldAcceptMaximumSizeWithCRLF() throws Exception
    {
        ByteArrayInputStream stream =
                new ByteArrayInputStream("1234567890\r\n".getBytes(StandardCharsets.UTF_8));

        BoundedLineReader reader = new BoundedLineReader(stream, 10);

        assertEquals("1234567890", reader.readLine());
    }
    @Test
    void shouldRejectAboveMaximumSizeWithCRLF()
    {
        ByteArrayInputStream stream =
                new ByteArrayInputStream("12345678901\r\n".getBytes(StandardCharsets.UTF_8));

        BoundedLineReader reader = new BoundedLineReader(stream, 10);

        assertThrows(LineTooLongException.class, reader::readLine);
    }
    @Test
    void shouldRejectInvalidUtf8()
    {
        byte[] invalidBytes = {(byte) 0xFF, '\n'};

        ByteArrayInputStream stream = new ByteArrayInputStream(invalidBytes);

        BoundedLineReader reader = new BoundedLineReader(stream, 10);

        assertThrows(InvalidUtf8Exception.class, reader::readLine);
    }
}
