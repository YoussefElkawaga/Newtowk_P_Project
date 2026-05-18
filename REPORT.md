# Network Programming Project Report
## Real-Time Multi-Client Chat Application

---

## 1. Introduction

This report documents the design and implementation of a real-time, multi-client chat application developed for the Network Programming course. The system enables multiple users to communicate simultaneously over a TCP network using a client-server architecture. The application supports broadcast messaging, private messaging, online user tracking, simulated client load testing, automatic reconnection, and real-time performance monitoring.

The project demonstrates core network programming concepts including TCP socket communication, multithreading, concurrent programming, and robust error handling, all organized within a clean, modular object-oriented architecture.

---

## 2. Objectives

- Design and implement a TCP-based client-server chat system
- Support multiple simultaneous clients using multithreading
- Ensure thread safety in all shared data structures
- Provide a professional graphical user interface
- Implement real-time message delivery with broadcast and private messaging
- Track online users dynamically
- Handle connection failures with automatic reconnection
- Simulate client load for performance testing
- Monitor and report system performance metrics
- Build a stable, production-quality system that never crashes unexpectedly

---

## 3. Technologies Used

| Technology | Version | Purpose |
|------------|---------|---------|
| Java | 22 | Primary programming language |
| Java TCP Sockets | java.net | Network communication |
| Java Swing | javax.swing | Graphical user interface |
| Java Concurrency | java.util.concurrent | Thread pools, thread-safe collections |
| ExecutorService | java.util.concurrent | Managed thread lifecycle |
| ConcurrentHashMap | java.util.concurrent | Thread-safe user registry |
| AtomicLong | java.util.concurrent.atomic | Lock-free metrics counters |

---

## 4. System Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                        SERVER                                │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────────┐   │
│  │  Server.java  │  │  ServerGUI   │  │ PerformanceMonitor│  │
│  │  (Main Loop)  │  │  (Admin UI)  │  │  (Metrics)       │  │
│  └──────┬───────┘  └──────────────┘  └──────────────────┘   │
│         │                                                     │
│  ┌──────┴──────────────────────────────┐                     │
│  │  ClientHandler (Thread per Client)   │                    │
│  │  ┌─Client-1┐┌─Client-2┐┌─Client-N┐ │                    │
│  │  │  Thread  ││  Thread  ││  Thread  │ │                    │
│  │  └─────────┘└─────────┘└─────────┘ │                    │
│  └──────────────────────────────────────┘                     │
└──────────────────────┬──────────────────────────────────────┘
                       │ TCP Sockets
        ┌──────────────┼──────────────┐
        ▼              ▼              ▼
┌──────────────┐ ┌──────────────┐ ┌──────────────┐
│  ClientGUI   │ │  ClientGUI   │ │  BotClient   │
│  (User)      │ │  (User)      │ │  (Simulated) │
└──────────────┘ └──────────────┘ └──────────────┘
```

### Package Structure

```
src/
├── common/          Message, MessageType, Protocol, Constants, Utils
├── server/          Server, ClientHandler, ServerGUI, ServerLogger
├── client/          Client, ClientGUI, ReconnectionManager
├── performance/     Metrics, PerformanceMonitor
└── simulation/      BotClient, SimulatedClientManager
```

---

## 5. TCP Communication

### Socket Setup

The server creates a `ServerSocket` bound to a configurable port and continuously calls `accept()` in a loop. Each accepted connection returns a `Socket` that is passed to a new `ClientHandler` thread:

```java
ServerSocket serverSocket = new ServerSocket(port);
while (running) {
    Socket clientSocket = serverSocket.accept();
    ClientHandler handler = new ClientHandler(clientSocket, this);
    threadPool.submit(handler);
}
```

Clients establish a connection by creating a `Socket` to the server's address and port:

```java
Socket socket = new Socket(host, port);
BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
PrintWriter writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);
```

### Protocol Design

Communication uses a custom text-based protocol over TCP. Each message is structured as:

```
MESSAGE_TYPE\n
SENDER\n
TIMESTAMP\n
CONTENT\n
RECIPIENT\n
---END---\n
```

The `Protocol` class handles encoding/decoding. Each field is on its own line, and `---END---` marks the message boundary. This design is:
- **Simple** — easy to debug with a telnet client
- **Portable** — works across Java versions and platforms
- **Extensible** — new fields can be added without breaking existing clients

Message types are defined in the `MessageType` enum:
- `CHAT` — Regular broadcast message
- `JOIN` — Client connection notification
- `LEAVE` — Client disconnect notification
- `USERS_LIST` — Online user list update
- `PRIVATE` — Direct message between two users
- `TYPING` — Typing indicator
- `ERROR` — Error notification
- `SYSTEM` — System notification (join/leave announcements)

---

## 6. Multithreading

### Thread Architecture

The system uses three thread pools:

1. **Server accept loop** (main thread) — Accepts incoming connections
2. **Client handlers** (cached thread pool) — One thread per connected client
3. **Performance monitor** (scheduled thread pool) — Periodic metric reporting
4. **Reconnection manager** (scheduled thread pool per client) — Auto-reconnection

### Thread Safety Mechanisms

| Mechanism | Usage |
|-----------|-------|
| `ConcurrentHashMap` | Thread-safe user registry mapping usernames to handlers |
| `AtomicLong` | Lock-free counters for messages, errors, clients |
| `CopyOnWriteArrayList` | Thread-safe logger callback list |
| `synchronized` blocks | Broadcast iteration guard |
| `volatile` variables | Running flags visible across threads |
| `SwingUtilities.invokeLater` | EDT-safe GUI updates |

### Why ExecutorService?

- Decouples task submission from thread management
- Reuses threads instead of creating new ones
- Provides graceful shutdown with configurable timeouts
- Handles thread lifecycle exceptions

---

## 7. Features Overview

### 7.1 Broadcast Messaging
When a client sends a `CHAT` message, the server iterates through all registered `ClientHandler` instances and writes the encoded message to each output stream, excluding the sender.

### 7.2 Private Messaging
Clients prefix messages with `@username` to send privately. The server extracts the target, looks up the corresponding `ClientHandler` in the registry, and routes the message directly.

### 7.3 Online Users List
When a client joins or leaves, the server compiles the current username list and broadcasts a `USERS_LIST` message to all connected clients.

### 7.4 Typing Indicators
Clients send `TYPING` messages on key press (debounced to 2-second intervals). The server broadcasts these to all other clients, which display "username is typing..." below the users panel. Indicators clear after 3 seconds of inactivity.

### 7.5 Colored Console Logs
`ServerLogger` uses ANSI escape codes to colorize log output: green for success, red for errors, yellow for warnings, cyan for info, purple for system messages. All logs include timestamps and are displayed in both terminal and server GUI.

### 7.6 Reconnection Handling
`ReconnectionManager` detects connection loss and attempts to reconnect with exponential backoff (2s, 4s, 8s, 16s, max 30s). The client GUI shows a "Reconnect" button and status updates during the reconnection process.

### 7.7 Simulated Clients
`BotClient` automatically connects, sends random messages from a predefined phrase list at random intervals, then disconnects. `SimulatedClientManager` launches multiple bots concurrently for load testing.

### 7.8 Performance Monitoring
`PerformanceMonitor` uses a `ScheduledExecutorService` to log metrics every 5 seconds: total messages, client count, messages per minute, error count, and server uptime.

---

## 8. GUI Screenshots

*(Screenshots would be inserted here in the final document)*

The GUI includes:
- **Server Control Panel** — Log viewer, statistics panel, start/stop controls
- **Client Chat Window** — Styled chat area, online users panel, input field, send button
- **Login Dialog** — Username, host, and port configuration

Both interfaces use a custom dark theme with accent colors for a modern appearance.

---

## 9. Challenges and Solutions

| Challenge | Solution |
|-----------|----------|
| Thread-safe broadcast | Used `ConcurrentHashMap` and iterated with proper exception handling per handler |
| Message framing | Implemented delimiter-based protocol with `---END---` marker to handle TCP stream boundaries |
| GUI freezing | All socket operations run in background threads; all UI updates dispatched via `SwingUtilities.invokeLater()` |
| Duplicate usernames | Used `putIfAbsent()` for atomic registration check |
| Client crash handling | Each handler wraps read/write in try-catch; cleanup runs in `finally` block |
| Typing indicator flood | Implemented 2-second debounce on client side and 3-second auto-clear on receiver side |
| Reconnection state management | Separate `ReconnectionManager` class with its own executor, independent of the main client thread |

---

## 10. Conclusion

This project successfully implements a professional-grade real-time chat application using Java TCP socket programming. The system demonstrates:

- **TCP Communication** — Reliable, ordered message delivery via sockets
- **Client-Server Architecture** — Clear separation of concerns with modular package structure
- **Multithreading** — Efficient handling of multiple concurrent clients
- **Concurrent Programming** — Thread-safe data structures and lock-free metrics
- **Error Handling** — Graceful degradation without crashes
- **OOP Design** — Clean interfaces, separation of concerns, reusable components

The application is stable, scalable, and ready for evaluation. All required and bonus features are implemented, and the system can be demonstrated with multiple real clients and simulated bots simultaneously.

---

*Project submitted for Network Programming course.*
