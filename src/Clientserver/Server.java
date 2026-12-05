import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class Server {

    public static void main(String[] args) {
        int port = 5000;

        try {
            ServerSocket serverSocket = new ServerSocket(port);

            System.out.println("Server berjalan...");
            System.out.println("Menunggu koneksi mahasiswa...");

            Socket clientSocket = serverSocket.accept();

            System.out.println("Mahasiswa berhasil terhubung!");
            System.out.println("Alamat client: " + clientSocket.getInetAddress());

            clientSocket.close();
            serverSocket.close();
        } catch(IOException e) {
            System.out.println("Terjadi kesalahan: "+ e.getMessage());
        }
    }
}