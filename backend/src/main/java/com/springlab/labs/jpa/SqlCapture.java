package com.springlab.labs.jpa;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.hibernate.cfg.AvailableSettings;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("demo | seminar")
class SqlCapture implements StatementInspector, HibernatePropertiesCustomizer {
    private static final int MAX_STATEMENTS = 120;
    private static final int MAX_STATEMENT_LENGTH = 2_000;

    private final ThreadLocal<Capture> active = new ThreadLocal<>();

    @Override
    public void customize(Map<String, Object> hibernateProperties) {
        hibernateProperties.put(AvailableSettings.STATEMENT_INSPECTOR, this);
    }

    <T> Measurement<T> measure(Supplier<T> operation) {
        if (active.get() != null) {
            throw new IllegalStateException("A SQL capture is already active on this thread");
        }

        Capture capture = new Capture();
        active.set(capture);
        try {
            long started = System.nanoTime();
            T result = operation.get();
            double durationMs = (System.nanoTime() - started) / 1_000_000.0;
            return new Measurement<>(result, capture.selectCount, durationMs,
                    List.copyOf(capture.statements), capture.truncated);
        } finally {
            // Request threads are pooled, so failures must discard the capture as well.
            active.remove();
        }
    }

    @Override
    public String inspect(String sql) {
        Capture capture = active.get();
        if (capture != null && isSelect(sql.stripLeading())) {
            capture.record(sql);
        }
        return sql;
    }

    private static boolean isSelect(String sql) {
        return sql.regionMatches(true, 0, "select", 0, 6)
                && (sql.length() == 6 || Character.isWhitespace(sql.charAt(6)));
    }

    record Measurement<T>(T result, int selectCount, double durationMs,
                          List<String> sqlStatements, boolean sqlTruncated) {
    }

    private static final class Capture {
        private final List<String> statements = new ArrayList<>();
        private int selectCount;
        private boolean truncated;

        private void record(String sql) {
            selectCount++;
            if (statements.size() == MAX_STATEMENTS) {
                truncated = true;
                return;
            }

            if (sql.length() > MAX_STATEMENT_LENGTH) {
                statements.add(sql.substring(0, MAX_STATEMENT_LENGTH));
                truncated = true;
            } else {
                statements.add(sql);
            }
        }
    }
}
