package com.gridweaver.backend.battery;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.ArrayDeque;
import java.util.Deque;

@Component
public class TransitionLog {
	private final Deque<TransitionRecord> records = new ArrayDeque<>();
	private final int capacity;
	private final AtomicLong sequence=new AtomicLong(0);

	public TransitionLog(@Value("${gridweaver.audit-log.capacity:1000}")int capacity) {
		if (capacity <= 0) {
		    throw new IllegalArgumentException("Capacity must be positive");
		}
		this.capacity = capacity;
	}

	public synchronized TransitionRecord add(TransitionRecord record) {
		if (record == null) {
		    throw new NullPointerException("Transition record cannot be null");
		}
		long nextSequence=sequence.incrementAndGet();
		TransitionRecord sequenceRecord=new TransitionRecord(nextSequence,record.transitionId(),record.eventId(),record.deviceId(),record.regionId(),record.previousState(),record.newState(),record.reason(),record.processedAt());
		records.addLast(sequenceRecord);
		//records.addLast(record);
		if (records.size() > capacity) {
		    records.removeFirst();
		}
		return sequenceRecord;
		
	}
	public synchronized int size() {
	    return records.size();
	}
	public synchronized List<TransitionRecord> getAll() {
		return List.copyOf(records);

	}
}
