package com.claudereview.agent;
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
}
