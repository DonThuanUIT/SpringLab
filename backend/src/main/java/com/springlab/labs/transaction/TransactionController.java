package com.springlab.labs.transaction;

import com.springlab.common.RequestIdFilter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("demo")
@RequestMapping("/api/v1/labs/transaction")
class TransactionController {
    private final TransactionLab lab;

    TransactionController(TransactionLab lab) {
        this.lab = lab;
    }

    @GetMapping("/accounts")
    AccountSnapshot accounts() {
        return lab.accounts(SandboxScope.LOCAL_DEMO);
    }

    @PostMapping("/reset")
    AccountSnapshot reset() {
        return lab.reset(SandboxScope.LOCAL_DEMO);
    }

    @PostMapping(path = "/run", consumes = MediaType.APPLICATION_JSON_VALUE)
    TransactionResult run(@RequestAttribute(RequestIdFilter.HEADER) String requestId,
                          @Valid @RequestBody RunRequest request) {
        return lab.run(SandboxScope.LOCAL_DEMO, requestId, request.mode(), request.failAfterDebit());
    }

    record RunRequest(
            @NotNull(message = "Cần chọn chế độ giao dịch") TransactionResult.Mode mode,
            @NotNull(message = "Cần chọn có bật lỗi hay không") Boolean failAfterDebit) {
    }
}
