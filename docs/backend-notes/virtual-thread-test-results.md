# Virtual Thread Test Results

1. **Objective**  
Verify that each incoming TCP client connection is handled by a separate Java virtual thread.

2. **Implementation**

- Replaced platform thread creation with Thread.ofVirtual().

- Assigned unique thread names (vt-client-1, vt-client-2, etc.).

- Used Thread.currentThread().isVirtual() to verify the thread type.

- Preserved existing socket handling and try-with-resources logic.

3. **Test Setup**
- Java version: 21

- Server: GridWeaver TCP backend

- Simulator: GridWeaver TCP simulator

- Host: 127.0.0.1

- Port: 9000

- Devices: 3

- Connections: 3

4. **Test Results**
- Server started successfully.

- Three client connections were handled using virtual threads.

- Each connection received a unique virtual thread name.

- isVirtual() returned true.

- Telemetry messages were received and processed.



5. **Console Output**

![console image](images/console.png)
