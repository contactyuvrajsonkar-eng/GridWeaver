## 1.  What did you learn about the simulator's TCP communication and message format?
The simulator communicates through TCP using host as 127.0.0.1 and port 9000. It sends JSONL which means each line contains one independent JSON object.

## 2.  What does the backend need to provide for the frontend?
Backend need to provide REST API endpoints, and web socket communications to the front end for integration and live updates.

## 3.  What are the important telemetry and regional calculation requirements?
Identifier are case sensitive. Connection status and battery state are seperate. The backend calculates gridLoadPct using demand, generation and rated import capacity.

## 4.  Why must the counter be an AtomicLong?
We use AtomicLong because your server handles multiple client connections using different threads, and all those threads share the same counter.

## 5.  Why do we create one ObjectMapper and not one per line?
A shared ObjectMapper helps multiple threads parse JSON without creating a new mapper for every line, because it is thread-safe after configuration.

## 6.  What does the server do when a line is invalid, and why does it keep the connection open? (This is from Yuvraj's decision 7.)
Reject that event, increment the validation-error counter, but keep the connection open.

## Command for running the simulator
mvn -f simulator\pom.xml verify

## 7. TCP Line Server Integration

### Jackson Integration

- Created a shared `ObjectMapper` to parse incoming JSON messages.
- Converted each JSON line into a `TelemetryEvent` object.
- Used `parseAndPrint(String json)` to handle parsing.
- Printed the thread name, device ID, and parsed event.
- Caught `JacksonException` to handle invalid JSON without printing stack traces.

### Message Counters

- Added `AtomicLong` counters for successfully parsed and rejected messages.
- Used `incrementAndGet()` to safely update counters across multiple client threads.
- Printed the total parsed and rejected messages when a client disconnects.

### Simulator Integration Test

- Started the TCP server on port `9000`.
- Connected 3 simulator devices using 3 TCP connections.
- Ran the simulator for 15 seconds.
- Successfully received and parsed 45 messages.
- No messages failed during the simulator test.

**Result:**
- Parsed: 45
- Rejected: 0
- Simulator status: `BUILD SUCCESS`

### Manual Error Handling Test

- Sent an intentionally malformed JSON message.
- The server rejected it and printed a short error message.
- Sent a valid JSON message on the same connection.
- The server successfully parsed the valid message.
- Confirmed that the server continued running after receiving malformed JSON.

**Result:**
- Parsed: 46
- Rejected: 1
- Connection remained open after the invalid message.