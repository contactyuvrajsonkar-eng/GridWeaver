package com.gridweaver.backend.ingestion;

public class LineTooLongException extends Exception
{
    private static final long serialVersionUID = 1L;

    public LineTooLongException(String message)
    {
        super(message);
    }
}
