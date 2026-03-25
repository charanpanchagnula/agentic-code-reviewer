package com.codereview.memory;
import java.nio.file.*;
import java.security.MessageDigest;
import java.sql.*;
import java.time.Instant;
import java.util.*;

/**
 * SQLite-backed persistence layer for code-review findings, false-positive records, and
 * cross-PR consolidation insights.
 *
 * <p>All mutating operations are {@code synchronized} to support concurrent reads from
 * multiple threads. Open with {@link #open(String, String)} and close via
 * try-with-resources.
 */
public class MemoryDb implements AutoCloseable {
    private final Connection conn;
    private final String repo;

    private static final String[] SCHEMA = {
        "CREATE TABLE IF NOT EXISTS findings (id TEXT PRIMARY KEY, repo TEXT NOT NULL, file TEXT NOT NULL, line INTEGER, severity TEXT NOT NULL, category TEXT NOT NULL, description TEXT NOT NULL, accepted INTEGER NOT NULL DEFAULT 1, pr_ref TEXT, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)",
        "CREATE TABLE IF NOT EXISTS consolidations (id TEXT PRIMARY KEY, repo TEXT NOT NULL, insight_text TEXT NOT NULL, source_finding_ids TEXT NOT NULL, created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)",
        "CREATE TABLE IF NOT EXISTS false_positives (id TEXT PRIMARY KEY, repo TEXT NOT NULL, file TEXT NOT NULL, category TEXT NOT NULL, pattern_hash TEXT NOT NULL, times_rejected INTEGER NOT NULL DEFAULT 1, last_seen TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP, UNIQUE(repo,file,category,pattern_hash))",
        "CREATE INDEX IF NOT EXISTS idx_findings_repo_file ON findings(repo,file)",
        "CREATE INDEX IF NOT EXISTS idx_fp_hash ON false_positives(repo,pattern_hash)",
        "CREATE TABLE IF NOT EXISTS file_review_log (repo TEXT NOT NULL, file TEXT NOT NULL, reviewed_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)",
        "CREATE INDEX IF NOT EXISTS idx_frl_repo_file ON file_review_log(repo,file)"
    };

    /**
     * Lightweight projection of a stored finding, returned by query methods.
     */
    public record FindingRecord(String id, String file, int line, String severity,
                                 String category, String description, boolean accepted, String prRef) {}

    /**
     * Opens (or creates) the SQLite database at {@code dbPath}, applying the schema if
     * necessary.
     *
     * @param repoPath absolute path to the repository root; used to derive a stable repo ID
     * @param dbPath   explicit database file path, or {@code null}/blank to use the default
     *                 {@code <repoPath>/.agentic-code-reviewer/memory.db}
     * @return an open {@code MemoryDb} instance
     * @throws Exception if the database cannot be opened or the schema cannot be applied
     */
    public static MemoryDb open(String repoPath, String dbPath) throws Exception {
        if (dbPath == null || dbPath.isBlank())
            dbPath = repoPath + "/.agentic-code-reviewer/memory.db";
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

    /**
     * Closes the underlying JDBC connection.
     *
     * @throws Exception if the connection cannot be closed
     */
    public void close() throws Exception { conn.close(); }

    /**
     * Inserts or replaces a finding record.
     *
     * @param r the finding to persist
     * @throws Exception on SQL errors
     */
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

    /**
     * Returns {@code true} if a finding for the given file, line, and category already
     * exists in the database for this repository.
     *
     * @param file     the file path
     * @param line     the line number
     * @param category the finding category
     * @return {@code true} if a matching record exists
     * @throws Exception on SQL errors
     */
    public synchronized boolean isDuplicate(String file, int line, String category) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
            "SELECT 1 FROM findings WHERE repo=? AND file=? AND line=? AND category=? LIMIT 1")) {
            ps.setString(1, repo); ps.setString(2, file);
            ps.setInt(3, line);    ps.setString(4, category);
            try (var rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    /**
     * Retrieves stored findings for the given file paths, or all findings when
     * {@code files} is {@code null}.
     *
     * @param files the file paths to filter by, or {@code null} to return all findings
     *              (up to 200 most recent)
     * @return findings ordered by creation time descending, limited to 100 per query
     * @throws Exception on SQL errors
     */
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

    /**
     * Returns {@code true} if the given pattern has been dismissed as a false positive at
     * least twice.
     *
     * @param file     the file path
     * @param category the finding category
     * @param hash     the pattern hash (finding ID or derived key)
     * @return {@code true} if {@code times_rejected >= 2}
     * @throws Exception on SQL errors
     */
    public synchronized boolean isFalsePositive(String file, String category, String hash) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
            "SELECT times_rejected FROM false_positives WHERE repo=? AND file=? AND category=? AND pattern_hash=?")) {
            ps.setString(1,repo); ps.setString(2,file); ps.setString(3,category); ps.setString(4,hash);
            try (var rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) >= 2;
            }
        }
    }

    /**
     * Records a false-positive dismissal, incrementing the rejection count if a matching
     * record already exists.
     *
     * @param file     the file path
     * @param category the finding category
     * @param hash     the pattern hash (finding ID or derived key)
     * @throws Exception on SQL errors
     */
    public synchronized void recordFalsePositive(String file, String category, String hash) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
            "INSERT INTO false_positives(id,repo,file,category,pattern_hash,times_rejected,last_seen) VALUES(?,?,?,?,?,1,CURRENT_TIMESTAMP) ON CONFLICT(repo,file,category,pattern_hash) DO UPDATE SET times_rejected=times_rejected+1,last_seen=CURRENT_TIMESTAMP")) {
            ps.setString(1,shortId()); ps.setString(2,repo); ps.setString(3,file);
            ps.setString(4,category); ps.setString(5,hash);
            ps.executeUpdate();
        }
    }

    /**
     * Persists a consolidation insight produced by the {@link ConsolidationAgent}.
     *
     * @param insight   the plain-English insight string
     * @param sourceIds JSON array string of the finding IDs that contributed to this insight
     * @throws Exception on SQL errors
     */
    public synchronized void insertConsolidation(String insight, String sourceIds) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
            "INSERT INTO consolidations(id,repo,insight_text,source_finding_ids,created_at) VALUES(?,?,?,?,?)")) {
            ps.setString(1,shortId()); ps.setString(2,repo);
            ps.setString(3,insight); ps.setString(4,sourceIds);
            ps.setString(5,Instant.now().toString());
            ps.executeUpdate();
        }
    }

    /**
     * Returns the {@code n} most recent consolidation insight strings for this repository.
     *
     * @param n maximum number of insights to return
     * @return insight strings ordered by creation time descending
     * @throws Exception on SQL errors
     */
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

    /**
     * Records that the given file was reviewed right now, for use by incremental mode.
     *
     * @param file the file path
     * @throws Exception on SQL errors
     */
    public synchronized void logFileReviewed(String file) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
            "INSERT INTO file_review_log(repo,file) VALUES(?,?)")) {
            ps.setString(1, repo); ps.setString(2, file);
            ps.executeUpdate();
        }
    }

    /**
     * Returns {@code true} if the given file was reviewed within the last {@code hoursBack}
     * hours, used by incremental mode to skip recently reviewed files.
     *
     * @param file      the file path
     * @param hoursBack how many hours to look back
     * @return {@code true} if a review was logged within the window
     * @throws Exception on SQL errors
     */
    public synchronized boolean wasRecentlyReviewed(String file, int hoursBack) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
            "SELECT 1 FROM file_review_log WHERE repo=? AND file=? AND reviewed_at > datetime('now',?) LIMIT 1")) {
            ps.setString(1, repo); ps.setString(2, file);
            ps.setString(3, "-" + hoursBack + " hours");
            try (var rs = ps.executeQuery()) { return rs.next(); }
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
