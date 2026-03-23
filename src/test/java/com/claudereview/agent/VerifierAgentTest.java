package com.claudereview.agent;

import com.claudereview.config.Config;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class VerifierAgentTest {

    @Test
    void fallbackFiltersLowConfidence() {
        var cfg = Config.defaults(); // confidenceThreshold = 0.80
        var keep   = new Finding("1","A.java",1,1,Severity.HIGH,FocusArea.SECURITY,"desc",null,0.95,null);
        var border = new Finding("2","B.java",2,2,Severity.MEDIUM,FocusArea.LOGIC,"desc",null,0.80,null);
        var drop   = new Finding("3","C.java",3,3,Severity.SUGGESTION,FocusArea.TESTS,"desc",null,0.79,null);
        var result = VerifierAgent.fallback(List.of(keep, border, drop), cfg);
        assertEquals(2, result.size());
        assertTrue(result.stream().noneMatch(f -> f.file().equals("C.java")));
    }

    @Test
    void fallbackDeduplicatesAfterFiltering() {
        var cfg = Config.defaults();
        var f1 = new Finding("1","A.java",10,10,Severity.HIGH,FocusArea.SECURITY,"x",null,0.9,null);
        var f2 = new Finding("2","A.java",10,10,Severity.HIGH,FocusArea.SECURITY,"y",null,0.85,null);
        var result = VerifierAgent.fallback(List.of(f1, f2), cfg);
        assertEquals(1, result.size());
    }

    @Test
    void fallbackReturnsEmptyWhenAllBelowThreshold() {
        var cfg = Config.defaults();
        var f = new Finding("1","A.java",1,1,Severity.MEDIUM,FocusArea.LOGIC,"desc",null,0.5,null);
        var result = VerifierAgent.fallback(List.of(f), cfg);
        assertTrue(result.isEmpty());
    }
}
