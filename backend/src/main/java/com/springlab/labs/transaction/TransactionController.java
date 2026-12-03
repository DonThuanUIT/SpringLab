package com.springlab.labs.transaction;

import com.springlab.common.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("demo | seminar")
@RequestMapping("/api/v1/labs/transaction")
class TransactionController {
    private final TransactionLab lab;

    private final boolean seminar;

    TransactionController(TransactionLab lab, Environment environment) {
        this.lab = lab;
        this.seminar = environment.matchesProfiles("seminar");
    }

    @GetMapping("/accounts")
    AccountSnapshot accounts(HttpServletRequest request) {
        return lab.accounts(scope(request));
    }

    @PostMapping("/reset")
    AccountSnapshot reset(HttpServletRequest request) {
        return lab.reset(scope(request));
    }

    @PostMapping(path = "/run", consumes = MediaType.APPLICATION_JSON_VALUE)
    TransactionResult run(@RequestAttribute(RequestIdFilter.HEADER) String requestId,
                          @Valid @RequestBody RunRequest request, HttpServletRequest servletRequest) {
        return lab.run(scope(servletRequest), requestId, request.mode(), request.failAfterDebit());
    }

    private SandboxScope scope(HttpServletRequest request) {
        if (!seminar) {
            return SandboxScope.LOCAL_DEMO;
        }
        if (request.getAttribute(SeminarAccessFilter.SANDBOX) instanceof SandboxScope scope) {
            return scope;
        }
        throw new IllegalStateException("Seminar transaction without a verified sandbox");
    }

    record RunRequest(
            @NotNull(message = "Cần chọn chế độ giao dịch") TransactionResult.Mode mode,
            @NotNull(message = "Cần chọn có bật lỗi hay không") Boolean failAfterDebit) {
    }
}
