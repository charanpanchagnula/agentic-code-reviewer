package com.claudereview.diff;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DiffParserTest {
    static final String SIMPLE_DIFF = """
        diff --git a/src/Auth.java b/src/Auth.java
        index abc..def 100644
        --- a/src/Auth.java
        +++ b/src/Auth.java
        @@ -10,6 +10,8 @@
         public class Auth {
        -    public boolean validate(String token) {
        +    public boolean validate(String token) throws TokenException {
        +        if (token == null) throw new TokenException("null token");
             return true;
         }
        """;

    @Test
    void parsesOneFile() {
        var payload = DiffParser.parse(SIMPLE_DIFF, "local-staged");
        assertEquals(1, payload.files().size());
        assertEquals("src/Auth.java", payload.files().get(0).filePath());
    }

    @Test
    void countsAddedAndRemoved() {
        var payload = DiffParser.parse(SIMPLE_DIFF, "local-staged");
        assertEquals(2, payload.totalAdditions());
        assertEquals(1, payload.totalDeletions());
    }

    @Test
    void detectsNewFile() {
        String newFileDiff = """
            diff --git a/src/New.java b/src/New.java
            new file mode 100644
            --- /dev/null
            +++ b/src/New.java
            @@ -0,0 +1,3 @@
            +public class New {
            +}
            """;
        var payload = DiffParser.parse(newFileDiff, "local-staged");
        assertEquals(ChangeType.ADDED, payload.files().get(0).changeType());
    }

    @Test
    void emptyDiffThrows() {
        assertThrows(IllegalArgumentException.class,
            () -> DiffParser.parse("  ", "local-staged"));
    }
}
