import java.io.IOException;
import java.net.Socket;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

// Mengelola worker thread untuk setiap sesi mahasiswa.
final class ClientThreadManager implements AutoCloseable {
    private final RoomDirectory rooms;
    private final ThreadPoolExecutor pool;
    private final Set<Socket> activeSockets = ConcurrentHashMap.newKeySet();

    ClientThreadManager(RoomDirectory rooms, int maxClients) {
        this.rooms = rooms;
        AtomicInteger threadNumber = new AtomicInteger(1);

        // Buat worker sesuai kebutuhan, maksimal maxClients sesi aktif.
        // Tidak ada antrean: koneksi berlebih langsung ditolak.
        pool = new ThreadPoolExecutor(
                0, maxClients, 60, TimeUnit.SECONDS,
                new SynchronousQueue<>(),
                task -> new Thread(task, "worker-klien-" + threadNumber.getAndIncrement()));
    }

    // Server menyerahkan socket ke pool tanpa menunggu sesi selesai.
    synchronized void handleClient(Socket socket) {
        activeSockets.add(socket);
        try {
            pool.execute(() -> {
                try {
                    System.out.println(Thread.currentThread().getName()
                            + " menangani client " + socket.getRemoteSocketAddress());
                    new RoomSession(socket, rooms).run();
                } finally {
                    activeSockets.remove(socket);
                    closeSocket(socket);
                    System.out.println(Thread.currentThread().getName() + " selesai.");
                }
            });
        } catch (RejectedExecutionException error) {
            activeSockets.remove(socket);
            closeSocket(socket);
            System.out.println("Koneksi ditolak: kapasitas server penuh atau server berhenti.");
        }
    }

    @Override
    public synchronized void close() {
        pool.shutdownNow();
        // Menutup socket juga membebaskan worker yang sedang menunggu readLine().
        for (Socket socket : activeSockets) {
            closeSocket(socket);
        }
    }

    private static void closeSocket(Socket socket) {
        try {
            socket.close();
        } catch (IOException error) {
            System.err.println("Gagal menutup socket: " + error.getMessage());
        }
    }
}
