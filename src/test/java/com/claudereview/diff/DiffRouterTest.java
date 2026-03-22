package com.claudereview.diff;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DiffRouterTest {
    @Test void detectsGitHub() {
        assertEquals(DiffRouter.Platform.GITHUB,
            DiffRouter.detect("https://github.com/org/repo/pull/42"));
    }
    @Test void detectsGitLab() {
        assertEquals(DiffRouter.Platform.GITLAB,
            DiffRouter.detect("https://gitlab.com/org/project/-/merge_requests/5"));
    }
    @Test void detectsBitbucket() {
        assertEquals(DiffRouter.Platform.BITBUCKET,
            DiffRouter.detect("https://bitbucket.org/org/repo/pull-requests/3"));
    }
    @Test void detectsNumber() {
        assertEquals(DiffRouter.Platform.NUMBER,
            DiffRouter.detect("123"));
    }
}
