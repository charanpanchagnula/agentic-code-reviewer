package com.claudereview.example;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Example service class intentionally containing various issues
 * for demonstration of the code review pipeline.
 */
public class UserService {

    private static final String DB_URL = "jdbc:sqlite:users.db";
    private static final String ADMIN_PASSWORD = "admin123";  // hardcoded credential

    private Map<String, String> cache = new HashMap<>();

    // SQL injection vulnerability
    public List<String> findUsersByName(String name) throws Exception {
        List<String> results = new ArrayList<>();
        Connection conn = DriverManager.getConnection(DB_URL);
        Statement stmt = conn.createStatement();
        // BUG: directly interpolating user input into SQL
        ResultSet rs = stmt.executeQuery("SELECT username FROM users WHERE name = '" + name + "'");
        while (rs.next()) {
            results.add(rs.getString("username"));
        }
        // resources never closed — connection/statement/resultset leak
        return results;
    }

    // Logic bug: division without null/zero check
    public double averageScore(List<Integer> scores) {
        int sum = 0;
        for (int s : scores) {
            sum += s;
        }
        return sum / scores.size();  // throws ArithmeticException if scores is empty
    }

    // Performance: O(n²) lookup when a Set would be O(1)
    public boolean hasPermission(List<String> permissions, String required) {
        for (String p : permissions) {
            if (p.equals(required)) {
                return true;
            }
        }
        return false;
    }

    // Thread-safety issue: non-atomic check-then-act on shared mutable state
    public String getCachedToken(String userId) {
        if (!cache.containsKey(userId)) {
            String token = generateToken(userId);
            cache.put(userId, token);  // HashMap is not thread-safe
        }
        return cache.get(userId);
    }

    private String generateToken(String userId) {
        // Weak: predictable token based only on userId + current time millis
        return userId + "_" + System.currentTimeMillis();
    }

    // Swallowing exceptions silently
    public boolean deleteUser(String userId) {
        try {
            Connection conn = DriverManager.getConnection(DB_URL);
            Statement stmt = conn.createStatement();
            stmt.executeUpdate("DELETE FROM users WHERE id = " + userId);
            conn.close();
            return true;
        } catch (Exception e) {
            // silent failure — caller has no idea delete failed
            return false;
        }
    }

    // Returning null instead of Optional — forces callers to do null checks
    public String findEmailById(String userId) {
        return cache.get(userId + "_email");  // may return null silently
    }

    // New: password reset flow with additional issues
    public boolean resetPassword(String userId, String newPassword) {
        // SQL injection: userId interpolated directly
        String query = "UPDATE users SET password = '" + newPassword + "' WHERE id = " + userId;
        try {
            Connection conn = DriverManager.getConnection(DB_URL);
            Statement stmt = conn.createStatement();
            stmt.executeUpdate(query);
            // connection never closed
            return true;
        } catch (Exception e) {
            // silent failure again — same pattern as deleteUser
            return false;
        }
    }

    // Stores plain-text password in cache — should never store passwords in memory
    public void cachePassword(String userId, String password) {
        cache.put(userId + "_password", password);
    }

    // Timing attack: string equality comparison leaks info via timing
    public boolean checkAdminPassword(String input) {
        return ADMIN_PASSWORD.equals(input);
    }

    // Unvalidated redirect: attacker can supply arbitrary URL
    public String buildRedirectUrl(String userSuppliedPath) {
        return "https://app.example.com" + userSuppliedPath;
    }

    // Logging sensitive data: password written to log
    public void auditLogin(String username, String password) {
        System.out.println("[AUDIT] login attempt: " + username + " / " + password);
    }
}
