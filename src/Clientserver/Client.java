import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

public class Client {
    public static void main(String[] args) {
        String host = "localhost";
        int port = 5000;

        try (Socket socket = new Socket(host, port)) {
            System.out.println("Berhasil terhubung ke server!");
            System.out.println("Server: " + host);
            System.out.println("Port: " + port);

            MessageStream messages = new MessageStream(socket.getInputStream(), socket.getOutputStream());
            runSession(socket, messages);
        } catch (IOException e) {
            System.err.println("Kesalahan koneksi: " + e.getMessage());
        }
    }

    private static void runSession(Socket socket, MessageStream messages) throws IOException {
        String greeting = messages.receive();
        if (greeting == null) {
            System.out.println("Server menutup koneksi.");
            return;
        }
        System.out.println(greeting);

        Thread keyboardInput = new Thread(() -> sendCommands(socket, messages), "input-konsol");
        keyboardInput.setDaemon(true);
        keyboardInput.start();

        String message;
        while ((message = messages.receive()) != null) {
            System.out.println(message);
            if (message.equals("OK KELUAR")) {
                return;
            }
        }
        System.out.println("Server menutup koneksi.");
    }

    private static void sendCommands(Socket socket, MessageStream messages) {
        Console console = System.console();
        BufferedReader keyboard = console != null
                ? new BufferedReader(console.reader())
                : new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        try {
            String command;
            while ((command = keyboard.readLine()) != null) {
                messages.send(command);
            }
            socket.shutdownOutput();
        } catch (IOException error) {
            if (!socket.isClosed()) {
                System.err.println("Masukan klien terhenti. " + error.getMessage());
                try {
                    socket.close();
                } catch (IOException closeError) {
                    System.err.println("Koneksi klien gagal ditutup. " + closeError.getMessage());
                }
            }
        }
    }
}
