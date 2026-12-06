import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import javax.swing.SwingUtilities;

/** TCP transport for the GUI. No network operation runs on Swing's UI thread. */
final class GuiConnection implements AutoCloseable {
    interface Listener {
        void onMessage(GuiConnection source, String message);
        void onClosed(GuiConnection source, String reason);
    }

    private final Socket socket = new Socket();
    private final ExecutorService sender = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "gui-sender");
        thread.setDaemon(true);
        return thread;
    });
    private final Listener listener;
    private volatile MessageStream stream;
    private volatile boolean closed;

    GuiConnection(Listener listener) { this.listener = listener; }

    void connect(String host, int port) {
        Thread reader = new Thread(() -> {
            String reason = "Koneksi ditutup oleh server.";
            try {
                socket.connect(new InetSocketAddress(host, port), 4000);
                socket.setSoTimeout(5000);
                stream = new MessageStream(socket.getInputStream(), socket.getOutputStream());
                String greeting = stream.receive();
                if (greeting == null) throw new IOException("Server tidak menerima koneksi.");
                if (!greeting.startsWith("SIAP")) throw new IOException("Protokol server tidak sesuai.");
                socket.setSoTimeout(0);
                dispatch(greeting);
                String message;
                while ((message = stream.receive()) != null) {
                    dispatch(message);
                    if (message.equals("OK KELUAR")) break;
                }
            } catch (IOException ex) {
                reason = "Koneksi terhenti: " + ex.getMessage();
            } finally {
                close();
                String detail = reason;
                SwingUtilities.invokeLater(() -> listener.onClosed(this, detail));
            }
        }, "gui-receiver");
        reader.setDaemon(true);
        reader.start();
    }

    private void dispatch(String message) {
        SwingUtilities.invokeLater(() -> listener.onMessage(this, message));
    }

    void send(String command) {
        if (closed || stream == null) return;
        try {
            sender.execute(() -> {
                try { stream.send(command); }
                catch (IOException ex) { close(); }
            });
        } catch (RejectedExecutionException ignored) { /* connection already closed */ }
    }

    @Override public synchronized void close() {
        if (closed) return;
        closed = true;
        sender.shutdownNow();
        try { socket.close(); } catch (IOException ignored) { }
    }
}
