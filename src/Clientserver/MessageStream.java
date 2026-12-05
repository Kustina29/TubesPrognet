import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;

public final class MessageStream {
    private final BufferedReader reader;
    private final BufferedWriter writer;

    public MessageStream(InputStream input, OutputStream output) {
        reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
        writer = new BufferedWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8));
    }

    public String receive() throws IOException {
        return reader.readLine();
    }

    public synchronized void send(String message) throws IOException {
        if (message.indexOf('\n') >= 0 || message.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("Satu pesan harus berada pada satu baris.");
        }
        writer.write(message);
        writer.write('\n');
        writer.flush();
    }
}
