import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class Server {
    public static void main(String[] args) {
        int port = 5000;
        int maxClients = 32;
        RoomDirectory rooms = new RoomDirectory();

        try (ServerSocket serverSocket = new ServerSocket(port);
             ClientThreadManager threads = new ClientThreadManager(rooms, maxClients)) {

            System.out.println("Server berjalan...");
            System.out.println("Menunggu koneksi mahasiswa...");

            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("Mahasiswa berhasil terhubung!");
                System.out.println("Alamat client: " + clientSocket.getInetAddress());

                // Serahkan sesi mahasiswa ke Thread Pool.
                // Server dapat langsung menerima koneksi berikutnya.
                threads.handleClient(clientSocket);
            }
        } catch (IOException e) {
            System.err.println("Terjadi kesalahan: " + e.getMessage());
        }
    }
}
