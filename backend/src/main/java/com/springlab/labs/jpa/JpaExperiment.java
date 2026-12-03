package com.springlab.labs.jpa;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import com.springlab.labs.jpa.JpaQueryService.DepartmentData;

@Service
@Profile("demo | seminar")
class JpaExperiment {
    private static final Logger log = LoggerFactory.getLogger(JpaExperiment.class);

    private final JpaQueryService queries;
    private final SqlCapture sql;

    JpaExperiment(JpaQueryService queries, SqlCapture sql) {
        this.queries = queries;
        this.sql = sql;
    }

    Comparison compare(String requestId, int departmentCount) {
        // Both calls go through the transaction proxy, so the second uses a fresh persistence context.
        var naive = sql.measure(() -> queries.naive(departmentCount));
        var optimized = sql.measure(() -> queries.joinFetch(departmentCount));
        boolean sameResult = naive.result().equals(optimized.result());
        int employeeCount = naive.result().stream().mapToInt(department -> department.employees().size()).sum();

        log.info("requestId={} lab=jpa sameResult={} naiveDurationMs={} optimizedDurationMs={}",
                requestId, sameResult, naive.durationMs(), optimized.durationMs());
        return new Comparison(requestId, naive.result().size(), employeeCount, sameResult,
                details(Strategy.NAIVE, naive), details(Strategy.JOIN_FETCH, optimized));
    }

    private static StrategyResult details(Strategy strategy, SqlCapture.Measurement<List<DepartmentData>> measurement) {
        return new StrategyResult(strategy, measurement.selectCount(), measurement.durationMs(),
                measurement.sqlStatements(), measurement.sqlTruncated());
    }

    record Comparison(String requestId, int departmentCount, int employeeCount, boolean sameResult,
                      StrategyResult naive, StrategyResult optimized) {
    }

    record StrategyResult(Strategy strategy, int selectCount, double durationMs,
                          List<String> sqlStatements, boolean sqlTruncated) {
    }

    enum Strategy {
        NAIVE, JOIN_FETCH
    }
}
