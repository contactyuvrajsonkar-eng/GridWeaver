package com.gridweaver.backend.ingestion;

import java.util.concurrent.atomic.AtomicLong;

import org.springframework.stereotype.Component;

@Component
public class IngestionMetrics {

private final AtomicLong parsedCount= new AtomicLong(0);
private final AtomicLong rejectedCount= new AtomicLong(0);
private final AtomicLong oversizedCount= new AtomicLong(0);
private final AtomicLong invalidUtf8Count= new AtomicLong(0);
private final AtomicLong malformedJsonCount = new AtomicLong(0);
private final AtomicLong validationFailedCount= new AtomicLong(0);
private final AtomicLong staleCount = new AtomicLong(0);
private final AtomicLong duplicateCount = new AtomicLong(0);

public void incrementParsed()
{
	parsedCount.incrementAndGet();
}

public void incrementRejected()
{
	rejectedCount.incrementAndGet();
}

public void incrementOversized()
{
	oversizedCount.incrementAndGet();
}

public void incrementInvalidUtf8()
{
	invalidUtf8Count.incrementAndGet();
}
public void incrementMalformedJson()
{
	malformedJsonCount.incrementAndGet();
}
public void incrementValidationFailed()
{
	validationFailedCount.incrementAndGet();
}
public void incrementStale() 
{
    staleCount.incrementAndGet();
}
public void incrementDuplicate() {
    duplicateCount.incrementAndGet();
}
public long getParsedCount() {
    return parsedCount.get();
}

public long getRejectedCount() {
    return rejectedCount.get();
}

public long getOversizedCount() {
    return oversizedCount.get();
}

public long getInvalidUtf8Count() {
    return invalidUtf8Count.get();
}

public long getMalformedJsonCount() {
    return malformedJsonCount.get();
}

public long getValidationFailedCount() {
    return validationFailedCount.get();
}

public long getStaleCount() {
    return staleCount.get();
}
public long getDuplicateCount() {
    return duplicateCount.get();
}
	
}
