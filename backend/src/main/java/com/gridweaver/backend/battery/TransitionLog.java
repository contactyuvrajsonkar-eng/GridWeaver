package com.gridweaver.backend.battery;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.ArrayDeque;
import java.util.Deque;

@Component
public class TransitionLog {
	private final Deque<TransitionRecord> records = new ArrayDeque<>();
	private final int capacity;

	public TransitionLog(@Value("${gridweaver.audit-log.capacity:1000}")int capacity) {
		if (capacity <= 0) {
		    throw new IllegalArgumentException("Capacity must be positive");
		}
		this.capacity = capacity;
	}

	public synchronized void add(TransitionRecord record) {
		if (record == null) {
		    throw new NullPointerException("Transition record cannot be null");
		}
		records.addLast(record);
		if (records.size() > capacity) {
		    records.removeFirst();
		}
		
	}
	public synchronized int size() {
	    return records.size();
	}
	public synchronized List<TransitionRecord> getAll() {
		return List.copyOf(records);

	}
}
