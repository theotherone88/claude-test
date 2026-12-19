package com.example.springapp.api;

import com.example.springapp.security.AccessGuard;
import com.example.springapp.service.Insights;
import com.example.springapp.service.InsightsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The logged-in customer's money in and out, balances and top payees. Always the caller's own. */
@RestController
@RequestMapping("/api/insights")
public class InsightsController {

    private final InsightsService insightsService;
    private final AccessGuard access;

    public InsightsController(InsightsService insightsService, AccessGuard access) {
        this.insightsService = insightsService;
        this.access = access;
    }

    @Operation(summary = "Money in and out per month, balance history and top payees",
            description = "Covers the last `months` calendar months, this one included, in one currency. "
                    + "Transfers between the customer's own accounts are not counted as money in, money out or payees.")
    @GetMapping
    public Insights get(
            @Parameter(description = "Calendar months to cover, 1 to " + InsightsService.MAX_MONTHS)
            @RequestParam(defaultValue = "6") int months,
            @Parameter(description = "ISO 4217 code; defaults to the currency most of the customer's accounts use")
            @RequestParam(required = false) String currency) {
        return insightsService.build(access.currentUser().customerId(), months, currency);
    }
}
