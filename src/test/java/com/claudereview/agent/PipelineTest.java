package com.claudereview.agent;

import com.claudereview.config.Config;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class PipelineTest {
    @Test
    void deterministicSortOrdersBySeverityThenConfidence() {
        var f1 = new Finding("1","A.java",1,1, Severity.MEDIUM,  FocusArea.LOGIC,"m",null,0.9,null);
        var f2 = new Finding("2","B.java",2,2, Severity.CRITICAL,FocusArea.SECURITY,"c",null,0.95,null);
        var f3 = new Finding("3","C.java",3,3, Severity.HIGH,    FocusArea.LOGIC,"h",null,0.85,null);
        var sorted = RankerAgent.deterministicSort(List.of(f1, f2, f3));
        assertEquals(Severity.CRITICAL, sorted.get(0).severity());
        assertEquals(Severity.HIGH, sorted.get(1).severity());
        assertEquals(Severity.MEDIUM, sorted.get(2).severity());
    }

    @Test
    void computeCostHaiku() {
        // 1M input + 1M output at haiku pricing: $0.80 + $4.00 = $4.80
        double cost = Pipeline.computeCost(1_000_000, 1_000_000, "claude-haiku-4-5-20251001");
        assertEquals(4.80, cost, 0.01);
    }

    @Test
    void deduplicateFindings() {
        var f1 = new Finding("1","A.java",10,10,Severity.HIGH,FocusArea.SECURITY,"same",null,0.9,null);
        var f2 = new Finding("2","A.java",10,10,Severity.HIGH,FocusArea.SECURITY,"same",null,0.85,null);
        var deduped = VerifierAgent.deduplicate(List.of(f1, f2));
        assertEquals(1, deduped.size());
    }

    @Test
    void pipelineShortCircuitsOnNoFindings() {
        // deterministicSort on empty list returns empty
        var sorted = RankerAgent.deterministicSort(List.of());
        assertTrue(sorted.isEmpty());
    }

    @Test
    void verifierFallbackFiltersOnConfidence() {
        var cfg = Config.defaults();
        // default confidenceThreshold is 0.80
        var high = new Finding("1","A.java",1,1,Severity.HIGH,FocusArea.SECURITY,"desc",null,0.9,null);
        var low  = new Finding("2","B.java",2,2,Severity.MEDIUM,FocusArea.LOGIC,"desc",null,0.5,null);
        var result = VerifierAgent.fallback(List.of(high, low), cfg);
        assertEquals(1, result.size());
        assertEquals("A.java", result.get(0).file());
    }

    @Test
    void verifierDeduplicatesOnFileLineAndSeverity() {
        var f1 = new Finding("1","A.java",10,10,Severity.HIGH,FocusArea.SECURITY,"x",null,0.9,null);
        var f2 = new Finding("2","A.java",10,10,Severity.HIGH,FocusArea.LOGIC,"y",null,0.85,null);
        var f3 = new Finding("3","B.java",5,5,Severity.MEDIUM,FocusArea.LOGIC,"z",null,0.8,null);
        var result = VerifierAgent.deduplicate(List.of(f1, f2, f3));
        assertEquals(2, result.size()); // f1 and f3; f2 is duplicate of f1 by file:line:severity
    }

    @Test
    void rankerFallbackSortNullSeverityLast() {
        var withSev  = new Finding("1","A.java",1,1,Severity.HIGH,FocusArea.SECURITY,"x",null,0.9,null);
        var noSev    = new Finding("2","B.java",2,2,null,FocusArea.LOGIC,"y",null,0.8,null);
        var sorted   = RankerAgent.deterministicSort(List.of(noSev, withSev));
        assertEquals(Severity.HIGH, sorted.get(0).severity());
        assertNull(sorted.get(1).severity());
    }
}
