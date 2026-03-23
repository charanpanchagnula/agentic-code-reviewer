package com.claudereview.config;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import static org.junit.jupiter.api.Assertions.*;

class ConfigTest {
    @Test
    void defaultsAreApplied() {
        var cfg = Config.defaults();
        assertEquals(4, cfg.agents());
        assertEquals("claude-haiku-4-5-20251001", cfg.model());
        assertEquals(0.80, cfg.confidenceThreshold(), 0.001);
    }

    @Test
    void loadsFromJsonFile(@TempDir Path tmp) throws Exception {
        var file = tmp.resolve("config.json");
        Files.writeString(file, """
            {"agents": 6, "model": "claude-sonnet-4-6", "confidence_threshold": 0.9}
            """);
        var cfg = Config.load(file.toString());
        assertEquals(6, cfg.agents());
        assertEquals("claude-sonnet-4-6", cfg.model());
        assertEquals(0.9, cfg.confidenceThreshold(), 0.001);
    }

    @Test
    void missingFileUsesDefaults() {
        var cfg = Config.load("/nonexistent/path.json");
        assertEquals(Config.defaults().agents(), cfg.agents());
    }

    @Test
    void validateThrowsWhenAgentsTooLow() {
        Config cfg = Config.defaults();
        cfg.setAgents(0);
        assertThrows(IllegalArgumentException.class, cfg::validate);
    }

    @Test
    void validateThrowsWhenAgentsTooHigh() {
        Config cfg = Config.defaults();
        cfg.setAgents(11);
        assertThrows(IllegalArgumentException.class, cfg::validate);
    }

    @Test
    void validatePassesForValidAgentCount() {
        Config cfg = Config.defaults();
        cfg.setAgents(5);
        assertDoesNotThrow(cfg::validate);
    }
}
