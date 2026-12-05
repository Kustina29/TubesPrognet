import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;

final class RoomDirectory {
    private final Map<String, String> roomOwners = new LinkedHashMap<>();
    private final Map<String, String> studentNames = new HashMap<>();
    private final Map<String, RoomSession> activeStudents = new HashMap<>();

    RoomDirectory() {
        roomOwners.put("R101", null);
        roomOwners.put("R102", null);
        roomOwners.put("R103", null);
    }

    synchronized boolean signIn(String nim, String name, RoomSession session) {
        if (activeStudents.containsKey(nim)) {
            session.enqueue("ERROR NIM_SEDANG_AKTIF");
            return false;
        }
        String knownName = studentNames.putIfAbsent(nim, name);
        if (knownName != null && !knownName.equalsIgnoreCase(name)) {
            session.enqueue("ERROR NAMA_TIDAK_SESUAI_NIM");
            return false;
        }
        activeStudents.put(nim, session);
        session.enqueue("OK MASUK " + nim + " " + studentNames.get(nim));
        return true;
    }

    synchronized void signOut(String nim, RoomSession session) {
        activeStudents.remove(nim, session);
    }

    synchronized void list(RoomSession session) {
        StringJoiner entries = new StringJoiner(",", "DAFTAR ", "");
        roomOwners.forEach((room, owner) -> entries.add(room + "=" + status(owner)));
        session.enqueue(entries.toString());
    }

    synchronized void changeStatus(String room, String nim, boolean inUse, RoomSession session) {
        if (!roomOwners.containsKey(room)) {
            session.enqueue("ERROR RUANG_TIDAK_DITEMUKAN");
            return;
        }

        String currentOwner = roomOwners.get(room);
        if (inUse == (currentOwner != null)) {
            session.enqueue(inUse ? "ERROR RUANG_SUDAH_DIGUNAKAN" : "ERROR RUANG_SUDAH_TERSEDIA");
            return;
        }
        if (!inUse && !nim.equals(currentOwner)) {
            session.enqueue("ERROR BUKAN_PEMAKAI_RUANG");
            return;
        }

        String newOwner = inUse ? nim : null;
        roomOwners.put(room, newOwner);
        String update = "STATUS " + room + " " + status(newOwner);
        activeStudents.values().forEach(student -> student.enqueue(update));
    }

    private String status(String owner) {
        return owner == null ? "TERSEDIA" : "SEDANG_DIGUNAKAN";
    }
}
