
### What does accept() do ? 

accept() waits until a client connects.

## Why is a thread per client needed?

We create a separate thread for each client connection

## What does readLine() return when the client disconnects?

readLine() returns null when it reaches the end of the client’s input. The while loop then ends, and the next println prints the thread name followed by is disconnected.