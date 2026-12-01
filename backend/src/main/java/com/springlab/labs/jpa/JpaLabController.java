package com.springlab.labs.jpa;

import java.util.List;
import java.util.Map;
import java.util.Set;

import com.springlab.common.RequestIdFilter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("demo | seminar")
@RequestMapping("/api/v1/labs/jpa")
class JpaLabController {
    private static final Set<Integer> SUPPORTED_SIZES = Set.of(10, 50, 100);
    private static final String SIZE_MESSAGE = "Chỉ hỗ trợ 10, 50 hoặc 100 phòng ban";

    private final JpaQueryService queries;
    private final JpaExperiment experiment;

    JpaLabController(JpaQueryService queries, JpaExperiment experiment) {
        this.queries = queries;
        this.experiment = experiment;
    }

    @GetMapping("/dataset")
    JpaQueryService.Dataset dataset() {
        return queries.dataset();
    }

    @PostMapping(path = "/compare", consumes = MediaType.APPLICATION_JSON_VALUE)
    JpaExperiment.Comparison compare(@RequestAttribute(RequestIdFilter.HEADER) String requestId,
                                     @Valid @RequestBody CompareRequest request) {
        if (!SUPPORTED_SIZES.contains(request.departmentCount())) {
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Dữ liệu không hợp lệ");
            problem.setTitle("Validation failed");
            problem.setProperty("errors", Map.of("departmentCount", List.of(SIZE_MESSAGE)));
            throw new ErrorResponseException(HttpStatus.BAD_REQUEST, problem, null);
        }
        return experiment.compare(requestId, request.departmentCount());
    }

    record CompareRequest(@NotNull(message = SIZE_MESSAGE) Integer departmentCount) {
    }
}
