package com.springlab.labs.jpa;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SqlCaptureTest {
    private final SqlCapture capture = new SqlCapture();

    @Test
    void countsEverySelectAndKeepsOnlyTheFirst120Samples() {
        var result = capture.measure(() -> {
            for (int i = 1; i <= 125; i++) {
                capture.inspect("select " + i);
            }
            return "actual result";
        });

        assertThat(result.result()).isEqualTo("actual result");
        assertThat(result.selectCount()).isEqualTo(125);
        assertThat(result.sqlTruncated()).isTrue();
        assertThat(result.sqlStatements()).hasSize(120).startsWith("select 1").endsWith("select 120");
    }

    @Test
    void truncatesStoredTextWithoutChangingTheStatementOrCountingWrites() {
        String longSelect = " \t\nSeLeCt " + "x".repeat(2_100);
        var result = capture.measure(() -> {
            assertThat(capture.inspect("update lab_account set balance = 1")).isEqualTo("update lab_account set balance = 1");
            assertThat(capture.inspect("selector")).isEqualTo("selector");
            return capture.inspect(longSelect);
        });

        assertThat(result.result()).isEqualTo(longSelect);
        assertThat(result.selectCount()).isOne();
        assertThat(result.sqlTruncated()).isTrue();
        assertThat(result.sqlStatements()).containsExactly(longSelect.substring(0, 2_000));
    }
}
