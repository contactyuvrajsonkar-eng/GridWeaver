package com.gridweaver.backend.ingestion;

public class InvalidUtf8Exception extends Exception
{
    private static final long serialVersionUID = 1L;

    public InvalidUtf8Exception(String message, Throwable cause)
    {
        super(message, cause);
    }
}