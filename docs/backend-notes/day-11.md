
## 1. What is a bean, and why is the listener one?
Bean is an object created and managed by Spring.TelemetryListener is a bean because it has @Component, allowing Spring to manage its lifecycle and start/stop it automatically.

## 2. Why must the accept loop not run on the startup thread?
Because the accept loop continuously waits for client connections. If it runs on the startup thread, Spring Boot startup will get blocked and the application may not finish starting.

## 3. Why do host and port live in application.properties?
Host and port are kept in application.properties so we can change the listener's network settings without changing the Java code.