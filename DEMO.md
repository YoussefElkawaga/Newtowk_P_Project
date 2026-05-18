# Demo Guide — Real-Time Chat Application

## Demo Scenario

### Setup (2 minutes)
1. Open the project folder
2. Run `build.bat` to compile
3. Run `run_server.bat` — Server GUI opens showing "STOPPED" status
4. Click "START SERVER" — status changes to "RUNNING"

### Multi-Client Connection (3 minutes)
1. Run `run_client.bat` — Login dialog appears
2. Enter username: `Ahmed`, keep default host/port, click OK
3. Chat window opens — shows "Connected" status and "Ahmed joined the chat"
4. Run second client: `run_client.bat` — enter username `Sara`
5. Both clients visible in each other's online users panel

### Broadcast Messaging (2 minutes)
1. In Ahmed's client, type "Hello everyone!" and press Enter
2. Message appears instantly in Sara's chat area with blue username, timestamp
3. Sara replies: "Hi Ahmed!" — Ahmed sees it in real time

### Private Messaging (1 minute)
1. In Ahmed's client, type: `@Sara Hello privately!`
2. Sara sees: `[Private from Ahmed] Hello privately!`
3. Ahmed sees: `[To Sara] Hello privately!`

### Online Users Tracking (1 minute)
1. Open third client as `John`
2. Ahmed and Sara see John appear in their online lists
3. Close John's client — he disappears from both lists with a "left the chat" notification

### Server Control Panel (1 minute)
1. Switch to Server GUI
2. Observe: client count, total messages, uptime updating in real time
3. Server logs show colored entries for connections, messages, disconnections

### Reconnection (1 minute)
1. Stop the server (click "STOP SERVER")
2. Clients show "Disconnected" status and "Reconnect" button
3. Restart server, click "Reconnect" on a client
4. Client reconnects and chat resumes

### Simulated Bots (2 minutes)
1. Run `run_bots.bat`
2. 5 bots connect automatically and begin sending messages
3. Server metrics show increased client count and message rate
4. Bot messages appear in connected clients' chat areas

### Performance Monitoring (30 seconds)
1. Server console shows periodic metrics:
   `[SYS] Metrics — msgs: 47 | clients: 7 | msgs/min: 15.3 | errors: 0 | uptime: 0d 0h 3m 15s`

## What to Showcase During Presentation

1. **TCP Communication** — Server console showing raw connection handling
2. **Multithreading** — Demonstrate multiple clients messaging simultaneously
3. **Thread Safety** — Point out ConcurrentHashMap, AtomicLong, synchronized broadcast
4. **Error Handling** — Kill a client abruptly, show server doesn't crash
5. **Clean Architecture** — Highlight package structure, OOP design, separation of concerns
6. **GUI Polish** — Dark theme, typing indicators, colored messages, online users panel
7. **Bonus Features** — Private messages, reconnection, bot simulation, performance monitor

## Expected Professor Questions

**Q: How does the server handle multiple clients simultaneously?**
A: The server maintains a `ConcurrentHashMap<String, ClientHandler>`. Each client gets its own thread from `Executors.newCachedThreadPool()`. Each `ClientHandler` independently reads from its socket and writes to all other handlers for broadcast.

**Q: How is thread safety ensured?**
A: We use `ConcurrentHashMap` for client registry (thread-safe without external synchronization), `AtomicLong` for metrics counters, `CopyOnWriteArrayList` for logger callbacks, and `ScheduledExecutorService` for background tasks.

**Q: What happens if a client disconnects unexpectedly?**
A: The `ClientHandler` catches `IOException` in its read loop, calls `server.removeClient()` to deregister, broadcasts a "left the chat" notification to remaining clients, and cleans up all resources in the `finally` block.

**Q: How does the reconnection work?**
A: The `ReconnectionManager` runs on a scheduled executor with exponential backoff (2s, 4s, 8s, 16s, max 30s). It retries `client.connect()` until successful or stopped by the user.

**Q: How is the protocol designed?**
A: We use a delimiter-based text protocol where each message field is separated by newlines and terminated with `---END---`. This is simple, debuggable, and avoids serialization compatibility issues.

**Q: How did you handle the case where a user tries to join with an existing username?**
A: The server uses `ConcurrentHashMap.putIfAbsent()` — if the username already exists, the operation returns `false`, the registration is rejected, and the server sends an `ERROR` message to that client.

**Q: How do private messages work?**
A: Clients use `@username content` syntax. If the message starts with `@`, the server extracts the target username and routes the message only to that specific `ClientHandler` instead of broadcasting to all.
