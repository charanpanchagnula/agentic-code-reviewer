package com.claudereview.memory;
import java.nio.file.*;
import java.security.MessageDigest;
import java.sql.*;
import java.time.Instant;
import java.util.*;

public class MemoryDb implements AutoCloseable {
    private final Connection conn;
    private final String repo;

    private static final String[] SCHEMA = {
        "CREATE TABLE IF NOT EXISTS findings (id TEXT PRIMARY KEY, repo TEXT NOT NULL, file TEXT NOT NULL, line INTEGER, severity TEXT NOT NULL, category TEXT NOT NULL, description TEXT NOT NULL, accepted INTEGER NOT NULL DEFAULT 1, pr_ref TEXT, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)",
        "CREATE TABLE IF NOT EXISTS consolidations (id TEXT PRIMARY KEY, repo TEXT NOT NULL, insight_text TEXT NOT NULL, source_finding_ids TEXT NOT NULL, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)",
        "CREATE TABLE IF NOT EXISTS false_positives (id TEXT PRIMARY KEY, repo TEXT NOT NULL, file TEXT NOT NULL, category TEXT NOT NULL, pattern_hash TEXT NOT NULL, times_rejected INTEGER NOT NULL DEFAULT 1, last_seen TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, UNIQUE(repo,file,category,pattern_hash))",
        "CREATE INDEX IF NOT EXISTS idx_findings_repo_file ON findings(repo,file)",
        "CREATE INDEX IF NOT EXISTS idx_fp_hash ON false_positives(repo,pattern_hash)"
    };

    public record FindingRecord(String id, String file, int line, String severity,
                                 String category, String description, boolean accepted, String prRef) {}

    public static MemoryDb open(String repoPath, String dbPath) throws Exception {
        if (dbPath == null || dbPath.isBlank())
            dbPath = repoPath + "/.claude-review/memory.db";
        Files.createDirectories(Path.of(dbPath).getParent());
        Connection conn = DriverManager.getConnection("jdbc:sqlite:" + dbPath);
        try (Statement s = conn.createStatement()) {
            s.execute("PRAGMA journal_mode=WAL");
            s.execute("PRAGMA synchronous=NORMAL");
        }
        for (String stmt : SCHEMA) {
            try (Statement s = conn.createStatement()) { s.execute(stmt); }
        }
        return new MemoryDb(conn, repoId(repoPath));
    }

    private MemoryDb(Connection conn, String repo) { this.conn = conn; this.repo = repo; }

    public void close() throws Exception { conn.close(); }

    public synchronized void insertFinding(FindingRecord r) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
            "INSERT OR REPLACE INTO findings(id,repo,file,line,severity,category,description,accepted,pr_ref,created_at) VALUES(?,?,?,?,?,?,?,?,?,?)")) {
            ps.setString(1,r.id()); ps.setString(2,repo); ps.setString(3,r.file());
            ps.setInt(4,r.line()); ps.setString(5,r.severity()); ps.setString(6,r.category());
            ps.setString(7,r.description()); ps.setInt(8,r.accepted()?1:0);
            ps.setString(9,r.prRef()); ps.setString(10,Instant.now().toString());
            ps.executeUpdate();
        }
    }

    public synchronized boolean isDuplicate(String file, int line, String category) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
            "SELECT 1 FROM findings WHERE repo=? AND file=? AND line=? AND category=? LIMIT 1")) {
            ps.setString(1, repo); ps.setString(2, file);
            ps.setInt(3, line);    ps.setString(4, category);
            try (var rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    public synchronized List<FindingRecord> getFindingsForFiles(List<String> files) throws Exception {
        if (files == null) return queryAll();
        if (files.isEmpty()) return List.of();
        String ph = String.join(",", Collections.nCopies(files.size(), "?"));
        try (PreparedStatement ps = conn.prepareStatement(
            "SELECT id,file,line,severity,category,description,accepted,pr_ref FROM findings WHERE repo=? AND file IN("+ph+") ORDER BY created_at DESC LIMIT 100")) {
            ps.setString(1,repo);
            for (int i=0;i<files.size();i++) ps.setString(i+2,files.get(i));
            try (var rs = ps.executeQuery()) {
                return toList(rs);
            }
        }
    }

    private List<FindingRecord> queryAll() throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
            "SELECT id,file,line,severity,category,description,accepted,pr_ref FROM findings WHERE repo=? ORDER BY created_at DESC LIMIT 200")) {
            ps.setString(1,repo);
            try (var rs = ps.executeQuery()) {
                return toList(rs);
            }
        }
    }

    private List<FindingRecord> toList(ResultSet rs) throws Exception {
        List<FindingRecord> out = new ArrayList<>();
        while (rs.next()) out.add(new FindingRecord(
            rs.getString("id"),rs.getString("file"),rs.getInt("line"),
            rs.getString("severity"),rs.getString("category"),
            rs.getString("description"),rs.getInt("accepted")==1,rs.getString("pr_ref")));
        return out;
    }

    public synchronized boolean isFalsePositive(String file, String category, String hash) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
            "SELECT times_rejected FROM false_positives WHERE repo=? AND file=? AND category=? AND pattern_hash=?")) {
            ps.setString(1,repo); ps.setString(2,file); ps.setString(3,category); ps.setString(4,hash);
            try (var rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) >= 2;
            }
        }
    }

    public synchronized void recordFalsePositive(String file, String category, String hash) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
            "INSERT INTO false_positives(id,repo,file,category,pattern_hash,times_rejected,last_seen) VALUES(?,?,?,?,?,1,CURRENT_TIMESTAMP) ON CONFLICT(repo,file,category,pattern_hash) DO UPDATE SET times_rejected=times_rejected+1,last_seen=CURRENT_TIMESTAMP")) {
            ps.setString(1,shortId()); ps.setString(2,repo); ps.setString(3,file);
            ps.setString(4,category); ps.setString(5,hash);
            ps.executeUpdate();
        }
    }

    public synchronized void insertConsolidation(String insight, String sourceIds) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
            "INSERT INTO consolidations(id,repo,insight_text,source_finding_ids,created_at) VALUES(?,?,?,?,?)")) {
            ps.setString(1,shortId()); ps.setString(2,repo);
            ps.setString(3,insight); ps.setString(4,sourceIds);
            ps.setString(5,Instant.now().toString());
            ps.executeUpdate();
        }
    }

    public synchronized List<String> getRecentConsolidations(int n) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
            "SELECT insight_text FROM consolidations WHERE repo=? ORDER BY created_at DESC LIMIT ?")) {
            ps.setString(1,repo); ps.setInt(2,n);
            List<String> out = new ArrayList<>();
            try (var rs = ps.executeQuery()) {
                while (rs.next()) out.add(rs.getString(1));
            }
            return out;
        }
    }

    private static String repoId(String path) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                .digest(Path.of(path).toAbsolutePath().toString().getBytes());
            return HexFormat.of().formatHex(Arrays.copyOf(hash, 8));
        } catch (Exception e) { return String.valueOf(path.hashCode()); }
    }
    private static String shortId() {
        String hex = Long.toHexString(System.nanoTime());
        return hex.length() >= 8 ? hex.substring(hex.length() - 8) : hex;
    }
}
