# Java Chat Application

## Project Description
A complete real-time chat application built using Java. The system allows multiple users to connect and communicate across local networks and the internet (via ngrok tunneling). It utilizes Java Sockets and Multithreading to manage multiple client-server activities. The server manages logs, message history, and file transfers using a MySQL database. The front-end is built with JavaFX, providing a modern, user-friendly GUI.

## Group Members
*   **Hooriya Aamer** (09-131242-108)
*   **Ayesha Noor** (09-131242-021)

## Technologies Used
*   **Back-End:** Java, WebSockets, Multithreading, TCP/IP, MySQL, JDBC
*   **Front-End:** JavaFX, SceneBuilder (FXML)
*   **Tools:** IntelliJ IDEA, Maven, Git/GitHub

## Key Features
*   Real-time text messaging with sender tagging.
*   Secure User Authentication (Login and Sign Up with hashed passwords).
*   File sharing capability (up to 10MB).
*   Server-side logging and connection history.
*   Offline message queuing (messages deliver when the user logs back in).
*   Responsive, multi-threaded server handling multiple clients simultaneously.

## Database Setup
The project uses MySQL. The database and tables are created automatically on the first run, but you must set up the connection:
1. Open `ChatServer/src/main/java/com/chatapp/server/ChatDatabase.java`.
2. Update the `DEFAULT_PASSWORD` variable to match your local MySQL root password.
3. Ensure MySQL is running on `localhost:3306`.

## How to Run
1. Start the server by running `ChatServer.java`.
2. Start the client by running `ChatClient.java`.
3. Enter a username and password on the login screen to begin chatting.
