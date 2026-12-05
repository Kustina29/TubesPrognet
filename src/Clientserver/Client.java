import java.io.IOException;
import java.net.Socket;

public class Client {
    public static void main(String[] args) {
        
        String host = "localhost";
        int port = 5000;

        try {
            Socket socket = new Socket(host, port);

            System.out.println("Berhasil terhubung ke server!");
            System.out.println("Server: "+ host);
            System.out.println("Port: "+ port);

            socket.close();
        } catch (IOException e) {
            System.out.println("Gagal terhubung: "+ e.getMessage());
        }
    }
}