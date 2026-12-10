# Java Chat Application

## Project Description

A real-time chat application developed using Java that allows multiple users to communicate over local networks and the internet using ngrok tunneling.

The application uses a client-server architecture with Java networking and multithreading to manage multiple users simultaneously. It also provides a JavaFX graphical interface and MySQL database integration.

## Group Members

- **Hooriya Aamer**
- **Ayesha Noor**

## Technologies Used

- **Programming Language:** Java
- **Networking:** Java Sockets, TCP/IP
- **Concurrency:** Multithreading
- **Frontend:** JavaFX, FXML, SceneBuilder
- **Database:** MySQL, JDBC
- **Build Tool:** Maven
- **Development Environment:** IntelliJ IDEA
- **Version Control:** Git and GitHub

## Key Features

- Real-time messaging between connected users.
- User registration and login authentication.
- Password hashing for improved security.
- File sharing with a maximum file size of 10MB.
- Server-side logging and connection history.
- Offline message queuing and delivery.
- Multiple simultaneous client connections.
- User-friendly JavaFX graphical interface.

## Prerequisites

Before running the application, ensure that you have:

1. Java JDK installed.
2. MySQL Server installed and running.
3. IntelliJ IDEA or another compatible Java IDE.
4. Maven configured if required by the project.
5. Internet connectivity for remote communication through ngrok.

## Database Configuration

The application uses MySQL for storing user information, message history and server logs.

1. Open `ChatServer/src/main/java/com/chatapp/server/ChatDatabase.java`.
2. Configure the database credentials according to your local MySQL setup.
3. Make sure MySQL is running on `localhost:3306`.
4. Run the server to initialize the database and tables if automatic initialization is implemented.

**Security Note:** Never upload personal database passwords or sensitive credentials to a public repository.

## How to Run

1. Open the project in IntelliJ IDEA.
2. Configure the MySQL database connection.
3. Start the server by running `ChatServer.java`.
4. Start the client by running `ChatClient.java`.
5. Register or log in using the application interface.
6. Start communicating with other connected users.

## Application Architecture

The application follows a client-server architecture:

- **Client:** Provides the graphical interface and allows users to send and receive messages.
- **Server:** Manages client connections and message communication.
- **Multithreading:** Handles multiple connected users simultaneously.
- **Database:** Stores relevant user information, message history and logs.
- **JDBC:** Provides communication between Java and MySQL.

## Troubleshooting

| Issue | Possible Solution |
|---|---|
| Database connection error | Check MySQL service and database credentials. |
| Server connection failed | Ensure the server is running. |
| Login unsuccessful | Verify the entered credentials. |
| Remote connection issue | Check ngrok configuration and tunnel status. |
| Application fails to launch | Verify Java and Maven configuration. |

## Future Enhancements

- Group chat functionality.
- Message search and filtering.
- User profile customization.
- Improved notifications.
- Automated testing.

## Conclusion

The Java Chat Application demonstrates the use of Java networking, multithreading, database connectivity and graphical user interface development to build a real-time communication system.
