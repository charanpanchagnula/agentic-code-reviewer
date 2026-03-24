package com.claudereview.example;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.logging.Logger;

/**
 * Example payment service with intentional vulnerabilities for memory feature testing.
 */
public class PaymentService {

    private static final Logger LOG = Logger.getLogger(PaymentService.class.getName());
    private static final String DB_URL = "jdbc:sqlite:payments.db";
    private static final String API_SECRET = "sk-live-abc123xyz789";  // hardcoded secret

    // SQL injection: orderId interpolated directly
    public double getOrderTotal(String orderId) throws Exception {
        Connection conn = DriverManager.getConnection(DB_URL);
        Statement stmt = conn.createStatement();
        var rs = stmt.executeQuery("SELECT total FROM orders WHERE id = '" + orderId + "'");
        // connection, statement, resultset never closed
        return rs.next() ? rs.getDouble("total") : 0.0;
    }

    // Silent failure: exception swallowed, caller gets no feedback
    public boolean chargeCard(String cardToken, double amount) {
        try {
            if (amount <= 0) throw new IllegalArgumentException("amount must be positive");
            processCharge(cardToken, amount);
            return true;
        } catch (Exception e) {
            LOG.warning("charge failed");  // logs but returns false silently
            return false;
        }
    }

    // Logic bug: integer division loses cents (should use BigDecimal for money)
    public double splitAmount(double total, int ways) {
        return (int) total / ways;  // truncates to int before division — loses fractional dollars
    }

    // Timing attack: naive string comparison for token validation
    public boolean validateWebhookToken(String provided, String expected) {
        return provided.equals(expected);
    }

    // Resource leak + SQL injection in update path
    public void updateOrderStatus(String orderId, String status) throws Exception {
        Connection conn = DriverManager.getConnection(DB_URL);
        Statement stmt = conn.createStatement();
        stmt.executeUpdate(
            "UPDATE orders SET status = '" + status + "' WHERE id = '" + orderId + "'"
        );
        // conn never closed
    }

    private void processCharge(String token, double amount) throws Exception {
        // stub
    }
}
