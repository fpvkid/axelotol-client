package axelotol.util.desktop;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.PointerByReference;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class WindowsToasts {
    public record Toast(long order, long arrived, String appId, String tag, String group, byte[] payload) {}

    private interface Sql extends Library {
        int sqlite3_open_v2(byte[] path, PointerByReference db, int flags, String vfs);
        int sqlite3_close(Pointer db);
        int sqlite3_busy_timeout(Pointer db, int ms);
        int sqlite3_prepare_v2(Pointer db, String sql, int bytes, PointerByReference stmt, PointerByReference tail);
        int sqlite3_step(Pointer stmt);
        int sqlite3_finalize(Pointer stmt);
        long sqlite3_column_int64(Pointer stmt, int column);
        Pointer sqlite3_column_text(Pointer stmt, int column);
        Pointer sqlite3_column_blob(Pointer stmt, int column);
        int sqlite3_column_bytes(Pointer stmt, int column);
    }

    private Sql sql;

    public List<Toast> read(long since) throws IOException {
        if (!Platform.isWindows()) throw new IOException("Windows required");
        String local = System.getenv("LOCALAPPDATA");
        if (local == null) throw new IOException("Notifications unavailable");
        return read(Path.of(local, "Microsoft", "Windows", "Notifications", "wpndatabase.db"), since);
    }

    List<Toast> read(Path path, long since) throws IOException {
        if (!Files.isRegularFile(path)) throw new IOException("Notifications unavailable");
        if (sql == null) sql = Native.load("winsqlite3", Sql.class);
        var handle = new PointerByReference();
        int opened = sql.sqlite3_open_v2(Native.toByteArray(path.toString(), "UTF-8"), handle, 1, null);
        Pointer db = handle.getValue();
        try {
            if (opened != 0) throw new IOException("Notifications locked");
            sql.sqlite3_busy_timeout(db, 150);
            long fileTime = (since + 11644473600000L) * 10000L;
            String query = "SELECT n.[Order],n.ArrivalTime,h.PrimaryId,n.Tag,n.[Group],n.Payload "
                    + "FROM Notification n JOIN NotificationHandler h ON h.RecordId=n.HandlerId "
                    + "WHERE n.Type='toast' AND n.Payload IS NOT NULL AND n.ArrivalTime>=" + fileTime
                    + " AND (lower(h.PrimaryId) LIKE '%discord%' OR lower(h.PrimaryId) LIKE '%telegram%'"
                    + " OR lower(h.PrimaryId) LIKE 'tdesktop.%') ORDER BY n.[Order] DESC LIMIT 64";
            var statement = new PointerByReference();
            if (sql.sqlite3_prepare_v2(db, query, -1, statement, null) != 0) {
                if (statement.getValue() != null) sql.sqlite3_finalize(statement.getValue());
                throw new IOException("Notification format unavailable");
            }
            Pointer stmt = statement.getValue();
            try {
                var result = new ArrayList<Toast>();
                int code;
                while ((code = sql.sqlite3_step(stmt)) == 100) {
                    int size = sql.sqlite3_column_bytes(stmt, 5);
                    if (size <= 0 || size > 65536) continue;
                    Pointer data = sql.sqlite3_column_blob(stmt, 5);
                    if (data == null) continue;
                    result.add(new Toast(sql.sqlite3_column_int64(stmt, 0),
                            sql.sqlite3_column_int64(stmt, 1) / 10000L - 11644473600000L,
                            text(stmt, 2), text(stmt, 3), text(stmt, 4), data.getByteArray(0, size)));
                }
                if (code != 101) throw new IOException("Notifications busy");
                return result.reversed();
            } finally {
                sql.sqlite3_finalize(stmt);
            }
        } finally {
            if (db != null) sql.sqlite3_close(db);
        }
    }

    private String text(Pointer stmt, int column) {
        Pointer value = sql.sqlite3_column_text(stmt, column);
        return value == null ? "" : value.getString(0, "UTF-8");
    }
}
