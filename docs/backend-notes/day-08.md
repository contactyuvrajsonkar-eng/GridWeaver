## If a device sends a line of 500 MB with no newline, what does readLine() do, and what happens to your server?
readLine() keeps reading characters and storing them in memory until it sees a newline (\n) or the connection ends. It has no size limit. If a device sends 500 MB with no newline, readLine() keeps growing its buffer, and the text it has collected sits in your server's memory.Because of this JVM may throw OutOfMemoryError.

## For solving this issue we had also replace the code From Buffered Reader to Bounded Line Reader

![Todays Change](images/change.png)