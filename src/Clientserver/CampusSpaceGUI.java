import java.awt.*;
import java.awt.event.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** Desktop client: backend remains the only source of room availability. */
public final class CampusSpaceGUI extends JFrame implements GuiConnection.Listener {
    private static final Color BG = new Color(0xF3F6FA), WHITE = Color.WHITE,
        NAVY = new Color(0x142D43), INK = new Color(0x182B3C), MUTED = new Color(0x526779),
        TEAL = new Color(0x087F75), GREEN_BG = new Color(0xE4F5EF),
        ORANGE = new Color(0xA64B12), ORANGE_BG = new Color(0xFFF0DD), LINE = new Color(0xDCE4EB);
    private final CardLayout layout = new CardLayout();
    private final JPanel screens = new JPanel(layout);
    private final JTextField host = field("host", "localhost"), port = field("port", "5000"),
        nim = field("nim", ""), name = field("name", "");
    private final JButton login = button("Masuk ke dashboard", "login", TEAL, WHITE);
    private final JLabel loginNote = label("Masukkan identitas mahasiswa untuk memulai.", 13, MUTED),
        connectionLabel = label("Belum terhubung", 13, MUTED), userLabel = label("", 15, WHITE),
        total = label("—", 29, INK), free = label("—", 29, TEAL), busy = label("—", 29, ORANGE),
        notice = label("Menunggu daftar ruang dari server.", 14, MUTED);
    private final JButton refresh = button("Refresh daftar", "refresh", WHITE, TEAL),
        logout = button("Keluar", "logout", WHITE, NAVY);
    private final JTextArea activity = new JTextArea(8, 30);
    private final JPanel roomGrid = new JPanel(new GridLayout(0, 3, 14, 14));
    private final Map<String,String> rooms = new LinkedHashMap<>();
    private GuiConnection connection;
    private boolean loggedIn, exiting, loading;
    private String loginCommand;
    private final Timer loginTimeout = new Timer(10000, e -> failLogin("Server tidak merespons login. Coba kembali."));

    public CampusSpaceGUI() {
        super("CampusSpace | Ruang Belajar Kampus");
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(880, 650));
        setSize(1080, 760);
        setLocationRelativeTo(null);
        loginTimeout.setRepeats(false);
        screens.add(makeLogin(), "login");
        screens.add(makeDashboard(), "dashboard");
        setContentPane(screens);
        login.addActionListener(e -> startLogin());
        refresh.addActionListener(e -> send("DAFTAR"));
        logout.addActionListener(e -> signOut());
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                loginTimeout.stop();
                if (connection != null) connection.close();
                dispose();
            }
        });
        getRootPane().setDefaultButton(login);
    }

    private JPanel makeLogin() {
        JPanel page = new JPanel(new BorderLayout()); page.setBackground(BG);
        JPanel brand = new JPanel(); brand.setLayout(new BoxLayout(brand, BoxLayout.Y_AXIS));
        brand.setBackground(NAVY); brand.setBorder(new EmptyBorder(70, 38, 50, 32));
        brand.setPreferredSize(new Dimension(375, 0));
        brand.add(label("CAMPUS / SPACE", 14, new Color(0x8CE2D0)));
        brand.add(Box.createVerticalStrut(36));
        brand.add(label("Ruang belajar", 33, WHITE));
        brand.add(label("lebih mudah.", 33, WHITE));
        brand.add(Box.createVerticalStrut(22));
        brand.add(label("Cari ruang kosong dan ajukan", 15, new Color(0xC4D6E4)));
        brand.add(label("penggunaan secara langsung.", 15, new Color(0xC4D6E4)));
        brand.add(Box.createVerticalStrut(38));
        for (String s : new String[]{"01  Lihat ketersediaan ruang", "02  Gunakan ruang belajar", "03  Pantau pembaruan langsung"}) {
            brand.add(label(s, 15, WHITE)); brand.add(Box.createVerticalStrut(18));
        }
        brand.add(Box.createVerticalGlue());
        brand.add(label("TCP SOCKET  /  JAVA", 12, new Color(0x8CE2D0)));
        page.add(brand, BorderLayout.WEST);
        JPanel outer = new JPanel(new GridBagLayout()); outer.setBackground(BG);
        JPanel form = new JPanel(); form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setBackground(WHITE); form.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE), new EmptyBorder(30, 32, 30, 32)));
        form.setPreferredSize(new Dimension(445, 495));
        form.add(label("Selamat datang", 27, INK)); form.add(Box.createVerticalStrut(5));
        form.add(label("Masuk sebagai mahasiswa", 14, MUTED)); form.add(Box.createVerticalStrut(22));
        addField(form, "NIM", nim); addField(form, "Nama mahasiswa", name);
        JPanel network = new JPanel(new GridLayout(1, 2, 12, 0)); network.setOpaque(false);
        JPanel h = stack(); addField(h, "Host server", host); JPanel p = stack(); addField(p, "Port", port);
        network.add(h); network.add(p); network.setAlignmentX(Component.LEFT_ALIGNMENT); network.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76)); form.add(network);
        login.setAlignmentX(Component.LEFT_ALIGNMENT); login.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44)); form.add(login);
        form.add(Box.createVerticalStrut(12));
        loginNote.setName("loginNote"); loginNote.setAlignmentX(Component.LEFT_ALIGNMENT); form.add(loginNote);
        outer.add(form); page.add(outer, BorderLayout.CENTER); return page;
    }

    private JPanel makeDashboard() {
        JPanel page = new JPanel(new BorderLayout()); page.setBackground(BG);
        JPanel header = new JPanel(new BorderLayout(15, 0)); header.setBackground(NAVY); header.setBorder(new EmptyBorder(18, 26, 18, 26));
        JPanel brand = stack(); brand.add(label("CampusSpace", 23, WHITE)); brand.add(label("PEMANTAUAN RUANG BELAJAR", 11, new Color(0xA6D9D1)));
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 15, 3)); right.setOpaque(false); right.add(userLabel); right.add(logout);
        header.add(brand, BorderLayout.WEST); header.add(right, BorderLayout.EAST); page.add(header, BorderLayout.NORTH);
        JPanel content = stack(); content.setBorder(new EmptyBorder(24, 26, 22, 26)); content.setBackground(BG); content.setOpaque(true);
        JPanel heading = new JPanel(new BorderLayout()); heading.setOpaque(false); heading.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel words = stack(); words.add(label("Ketersediaan ruang", 27, INK)); words.add(label("Status langsung dari server kampus", 14, MUTED));
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0)); actions.setOpaque(false); actions.add(connectionLabel); actions.add(refresh);
        heading.add(words, BorderLayout.WEST); heading.add(actions, BorderLayout.EAST); content.add(heading); content.add(Box.createVerticalStrut(18));
        JPanel stats = new JPanel(new GridLayout(1, 3, 14, 0)); stats.setOpaque(false); stats.setAlignmentX(Component.LEFT_ALIGNMENT);
        stats.add(stat("TOTAL RUANG", total)); stats.add(stat("TERSEDIA", free)); stats.add(stat("SEDANG DIGUNAKAN", busy));
        stats.setMaximumSize(new Dimension(Integer.MAX_VALUE, 90)); content.add(stats); content.add(Box.createVerticalStrut(22));
        content.add(label("Daftar ruang belajar", 19, INK)); content.add(Box.createVerticalStrut(10));
        roomGrid.setOpaque(false); roomGrid.setAlignmentX(Component.LEFT_ALIGNMENT); content.add(roomGrid); content.add(Box.createVerticalStrut(12));
        notice.setName("notice"); content.add(notice); content.add(Box.createVerticalStrut(18));
        content.add(label("Aktivitas sesi", 17, INK)); content.add(Box.createVerticalStrut(8));
        activity.setName("activity"); activity.setEditable(false); activity.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12)); activity.setForeground(INK); activity.setBackground(WHITE); activity.setBorder(new EmptyBorder(10, 12, 10, 12)); activity.setLineWrap(true); activity.setWrapStyleWord(true);
        JScrollPane logScroll = new JScrollPane(activity); logScroll.setAlignmentX(Component.LEFT_ALIGNMENT); logScroll.setBorder(BorderFactory.createLineBorder(LINE)); logScroll.setPreferredSize(new Dimension(650, 115)); content.add(logScroll);
        content.add(Box.createVerticalStrut(8)); content.add(label("Status dan izin penggunaan ditentukan oleh server, bukan oleh aplikasi ini.", 12, MUTED));
        JScrollPane scroller = new JScrollPane(content); scroller.setBorder(null); scroller.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER); scroller.getVerticalScrollBar().setUnitIncrement(16); page.add(scroller, BorderLayout.CENTER);
        return page;
    }

    private void startLogin() {
        if (connection != null) return;
        String id = nim.getText().strip(), student = name.getText().strip(), server = host.getText().strip();
        if (!id.matches("[A-Za-z0-9]+") || student.isEmpty() || student.matches(".*[\\r\\n].*")) {
            setLoginNote("Isi NIM (huruf/angka) dan nama dengan benar.", ORANGE); return;
        }
        int number;
        try { number = Integer.parseInt(port.getText().strip()); if (number < 1 || number > 65535 || server.isEmpty()) throw new NumberFormatException(); }
        catch (NumberFormatException e) { setLoginNote("Host atau port server tidak valid.", ORANGE); return; }
        loginCommand = "MASUK " + id.toUpperCase(Locale.ROOT) + " " + student;
        login.setEnabled(false); setLoginNote("Menghubungkan ke server...", MUTED);
        connection = new GuiConnection(this); loginTimeout.restart(); connection.connect(server, number);
    }

    @Override public void onMessage(GuiConnection source, String message) {
        if (source != connection) return;
        if (message.startsWith("SIAP")) { source.send(loginCommand); return; }
        if (message.startsWith("OK MASUK ")) {
            loginTimeout.stop(); loggedIn = true; loading = true; exiting = false; rooms.clear(); activity.setText("");
            String[] info = message.split(" ", 4); userLabel.setText("<html>" + html(info.length == 4 ? info[3] + "  |  " + info[2] : info[2]) + "</html>");
            connectionLabel.setText("● Terhubung"); connectionLabel.setForeground(TEAL);
            getRootPane().setDefaultButton(null); refresh.setEnabled(true); logout.setEnabled(true);
            showNotice("Menunggu daftar ruang dari server.", MUTED); renderRooms(); layout.show(screens, "dashboard");
            log("Login berhasil."); source.send("DAFTAR"); return;
        }
        if (message.equals("OK KELUAR")) { returnToLogin("Berhasil keluar dari sesi.", TEAL); return; }
        if (message.startsWith("ERROR ")) {
            String detail = errorText(message.substring(6));
            if (!loggedIn) { failLogin(detail); return; }
            showNotice(detail, ORANGE); log("Ditolak: " + detail); return;
        }
        if (!loggedIn) return;
        if (message.startsWith("DAFTAR ")) {
            rooms.clear();
            for (String entry : message.substring(7).split(",")) {
                String[] pair = entry.split("=", 2); if (pair.length == 2) rooms.put(pair[0], pair[1]);
            }
            loading = false; renderRooms(); showNotice("Daftar ruangan diperbarui.", TEAL); log("Daftar ruang diterima dari server.");
        } else if (message.startsWith("STATUS ")) {
            String[] parts = message.split(" ", 3);
            if (parts.length == 3) {
                rooms.put(parts[1], parts[2]); renderRooms();
                String detail = parts[1] + " sekarang " + statusText(parts[2]).toLowerCase(Locale.ROOT) + ".";
                showNotice(detail, TEAL); log("Pembaruan server: " + detail);
            }
        }
    }

    @Override public void onClosed(GuiConnection source, String reason) {
        if (source != connection) return;
        returnToLogin(reason, ORANGE);
    }

    private void renderRooms() {
        roomGrid.removeAll();
        long available = rooms.values().stream().filter("TERSEDIA"::equals).count();
        long occupied = rooms.values().stream().filter("SEDANG_DIGUNAKAN"::equals).count();
        total.setText(loading ? "—" : String.valueOf(rooms.size())); free.setText(loading ? "—" : String.valueOf(available)); busy.setText(loading ? "—" : String.valueOf(occupied));
        for (var entry : rooms.entrySet()) roomGrid.add(roomCard(entry.getKey(), entry.getValue()));
        roomGrid.setMaximumSize(new Dimension(Integer.MAX_VALUE, Math.max(10, ((rooms.size()+2)/3)*170)));
        roomGrid.revalidate(); roomGrid.repaint();
    }

    private JPanel roomCard(String code, String status) {
        boolean available = status.equals("TERSEDIA"), occupied = status.equals("SEDANG_DIGUNAKAN");
        JPanel card = stack(); card.setOpaque(true); card.setBackground(WHITE); card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE), new EmptyBorder(15, 16, 15, 16)));
        card.add(label("RUANG BELAJAR", 11, MUTED)); card.add(Box.createVerticalStrut(4)); card.add(label(code, 25, INK)); card.add(Box.createVerticalStrut(7));
        JLabel state = label(statusText(status), 12, available ? TEAL : occupied ? ORANGE : MUTED);
        state.setName("status-" + code); state.setOpaque(true); state.setBackground(available ? GREEN_BG : occupied ? ORANGE_BG : BG); state.setBorder(new EmptyBorder(4, 7, 4, 7)); card.add(state); card.add(Box.createVerticalStrut(12));
        JButton action = button(available ? "Gunakan ruang" : "Lepaskan ruang", "action-" + code, available ? TEAL : BG, available ? WHITE : INK);
        action.setAlignmentX(Component.LEFT_ALIGNMENT); action.setMaximumSize(new Dimension(Integer.MAX_VALUE, 35)); action.setEnabled(!exiting && (available || occupied));
        action.setToolTipText(available ? "Ajukan penggunaan ke server" : "Hanya pemakai yang berhak melepaskan ruang; server akan memvalidasi.");
        action.addActionListener(e -> send((available ? "PAKAI " : "LEPAS ") + code)); card.add(action); return card;
    }

    private void send(String command) {
        if (!loggedIn || exiting || connection == null) return;
        log("Permintaan: " + command); connection.send(command);
    }

    private void signOut() {
        if (!loggedIn || exiting || connection == null) return;
        exiting = true; refresh.setEnabled(false); logout.setEnabled(false); renderRooms();
        GuiConnection old = connection; old.send("KELUAR");
        Timer timeout = new Timer(4000, e -> { if (connection == old) returnToLogin("Sesi ditutup dari aplikasi.", MUTED); }); timeout.setRepeats(false); timeout.start();
    }

    private void failLogin(String reason) { returnToLogin(reason, ORANGE); }
    private void returnToLogin(String reason, Color color) {
        loginTimeout.stop(); GuiConnection old = connection; connection = null; if (old != null) old.close();
        loggedIn = false; exiting = false; loading = false; rooms.clear(); renderRooms(); login.setEnabled(true);
        setLoginNote(reason, color); getRootPane().setDefaultButton(login); layout.show(screens, "login");
    }

    private void log(String message) {
        activity.append("[" + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "] " + message + "\n");
        if (activity.getDocument().getLength() > 24000) activity.replaceRange("", 0, 8000);
        activity.setCaretPosition(activity.getDocument().getLength());
    }
    private void setLoginNote(String message, Color color) { loginNote.setText("<html>" + html(message) + "</html>"); loginNote.setForeground(color); }
    private void showNotice(String message, Color color) { notice.setText(message); notice.setForeground(color); }
    private static String html(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }
    private static String statusText(String status) { return switch(status) { case "TERSEDIA" -> "Tersedia"; case "SEDANG_DIGUNAKAN" -> "Sedang digunakan"; default -> "Status tidak dikenal"; }; }
    private static String errorText(String code) { return switch(code) {
        case "NIM_SEDANG_AKTIF" -> "NIM sedang aktif di perangkat lain.";
        case "NAMA_TIDAK_SESUAI_NIM" -> "Nama tidak sesuai dengan NIM yang tercatat.";
        case "FORMAT_MASUK" -> "Format NIM atau nama tidak valid.";
        case "RUANG_SUDAH_DIGUNAKAN" -> "Ruangan sudah digunakan mahasiswa lain.";
        case "RUANG_SUDAH_TERSEDIA" -> "Ruangan sudah tersedia.";
        case "BUKAN_PEMAKAI_RUANG" -> "Hanya pemakai ruangan yang boleh melepaskannya.";
        case "RUANG_TIDAK_DITEMUKAN" -> "Ruangan tidak ditemukan.";
        case "MASUK_DULU" -> "Silakan masuk terlebih dahulu.";
        default -> "Server menolak permintaan: " + code;
    }; }
    private static JPanel stack() { JPanel p = new JPanel(); p.setOpaque(false); p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS)); p.setAlignmentX(Component.LEFT_ALIGNMENT); return p; }
    private static JLabel label(String text, int size, Color color) { JLabel l = new JLabel(text); l.setFont(new Font("SansSerif", size >= 17 ? Font.BOLD : Font.PLAIN, size)); l.setForeground(color); l.setAlignmentX(Component.LEFT_ALIGNMENT); return l; }
    private static JTextField field(String id, String value) { JTextField f = new JTextField(value); f.setName(id); f.setFont(new Font("SansSerif", Font.PLAIN, 14)); f.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE), new EmptyBorder(8, 10, 8, 10))); f.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40)); f.setAlignmentX(Component.LEFT_ALIGNMENT); return f; }
    private static void addField(JPanel p, String title, JTextField field) { p.add(label(title, 13, INK)); p.add(Box.createVerticalStrut(5)); p.add(field); p.add(Box.createVerticalStrut(13)); }
    private static JButton button(String title, String id, Color bg, Color fg) { JButton b = new JButton(title); b.setName(id); b.setFont(new Font("SansSerif", Font.BOLD, 13)); b.setBackground(bg); b.setForeground(fg); b.setOpaque(true); b.setFocusPainted(true); b.setBorder(new EmptyBorder(10, 15, 10, 15)); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return b; }
    private static JPanel stat(String heading, JLabel value) { JPanel p = stack(); p.setBackground(WHITE); p.setOpaque(true); p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE), new EmptyBorder(12, 16, 12, 16))); p.add(label(heading, 12, MUTED)); p.add(Box.createVerticalStrut(5)); p.add(value); return p; }
    public static void main(String[] args) { SwingUtilities.invokeLater(() -> { try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); } catch (Exception ignored) {} new CampusSpaceGUI().setVisible(true); }); }
}
