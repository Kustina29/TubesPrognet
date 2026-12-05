import java.io.IOException;
import java.net.Socket;
import java.util.Locale;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

final class RoomSession implements Runnable {
    private static final String END_OF_MESSAGES = "";

    private final Socket socket;
    private final RoomDirectory rooms;
    private final BlockingQueue<String> outgoing = new ArrayBlockingQueue<>(128);
    private String nim;

    RoomSession(Socket socket, RoomDirectory rooms) {
        this.socket = socket;
        this.rooms = rooms;
    }

    @Override
    public void run() {
        Thread writer = null;
        try (socket) {
            MessageStream messages = new MessageStream(socket.getInputStream(), socket.getOutputStream());
            writer = new Thread(() -> writeMessages(messages), "kirim-" + socket.getPort());
            writer.start();
            enqueue("SIAP | MASUK <NIM> <nama> | DAFTAR | PAKAI <kode> | LEPAS <kode> | KELUAR");

            boolean requestedExit;
            try {
                requestedExit = readCommands(messages);
            } finally {
                rooms.signOut(nim, this);
            }

            if (requestedExit) {
                enqueue("OK KELUAR");
            }
            enqueue(END_OF_MESSAGES);
            writer.join();
        } catch (IOException error) {
            System.err.println("Koneksi mahasiswa terhenti. " + error.getMessage());
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        } finally {
            if (writer != null) {
                writer.interrupt();
            }
        }
    }

    private boolean readCommands(MessageStream messages) throws IOException {
        String request;
        while ((request = messages.receive()) != null) {
            String[] parts = request.strip().split("\\s+", 2);
            String command = parts[0].toUpperCase(Locale.ROOT);
            String argument = parts.length == 2 ? parts[1] : "";
            if (command.equals("KELUAR") && argument.isEmpty()) {
                return true;
            }
            handle(command, argument);
        }
        return false;
    }

    private void handle(String command, String argument) {
        switch (command) {
            case "" -> enqueue("ERROR PESAN_KOSONG");
            case "MASUK" -> signIn(argument);
            case "KELUAR" -> enqueue("ERROR FORMAT_KELUAR");
            default -> handleRoomCommand(command, argument);
        }
    }

    private void handleRoomCommand(String command, String argument) {
        if (nim == null) {
            enqueue("ERROR MASUK_DULU");
            return;
        }
        switch (command) {
            case "DAFTAR" -> {
                if (argument.isEmpty()) {
                    rooms.list(this);
                } else {
                    enqueue("ERROR FORMAT_DAFTAR");
                }
            }
            case "PAKAI" -> changeStatus(argument, true);
            case "LEPAS" -> changeStatus(argument, false);
            default -> enqueue("ERROR PERINTAH_TIDAK_DIKENAL");
        }
    }

    private void signIn(String argument) {
        if (nim != null) {
            enqueue("ERROR SUDAH_MASUK");
            return;
        }
        String[] identity = argument.split("\\s+", 2);
        if (identity.length != 2 || !identity[0].matches("[A-Za-z0-9]+")) {
            enqueue("ERROR FORMAT_MASUK");
            return;
        }
        String studentNim = identity[0].toUpperCase(Locale.ROOT);
        if (rooms.signIn(studentNim, identity[1], this)) {
            nim = studentNim;
        }
    }

    private void changeStatus(String code, boolean inUse) {
        if (code.isEmpty()) {
            enqueue("ERROR KODE_RUANG_WAJIB");
            return;
        }
        rooms.changeStatus(code.toUpperCase(Locale.ROOT), nim, inUse, this);
    }

    void enqueue(String message) {
        if (!outgoing.offer(message)) {
            closeSocket();
        }
    }

    private void writeMessages(MessageStream messages) {
        try {
            String message;
            while (!(message = outgoing.take()).equals(END_OF_MESSAGES)) {
                messages.send(message);
            }
        } catch (IOException error) {
            System.err.println("Pengiriman ke mahasiswa terhenti. " + error.getMessage());
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
        } finally {
            closeSocket();
        }
    }

    private void closeSocket() {
        try {
            socket.close();
        } catch (IOException error) {
            System.err.println("Koneksi mahasiswa gagal ditutup. " + error.getMessage());
        }
    }
}
