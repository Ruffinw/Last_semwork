package com.finwise.api.web;

import com.finwise.api.service.PlanningService;
import com.finwise.api.web.ApiDtos.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/spaces/{spaceId}")
@RequiredArgsConstructor
public class PlanningController {
    private final PlanningService service;

    @GetMapping("/categories")
    List<CategoryView> categories(@PathVariable UUID spaceId) { return service.categories(spaceId); }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    CategoryView createCategory(@PathVariable UUID spaceId, @Valid @RequestBody CategoryRequest request) {
        return service.createCategory(spaceId, request);
    }

    @GetMapping("/budgets")
    List<BudgetView> budgets(@PathVariable UUID spaceId, @RequestParam(required = false) LocalDate month) {
        return service.budgets(spaceId, month);
    }

    @PutMapping("/budgets")
    BudgetView saveBudget(@PathVariable UUID spaceId, @Valid @RequestBody BudgetRequest request) {
        return service.saveBudget(spaceId, request);
    }

    @GetMapping("/goals")
    List<GoalView> goals(@PathVariable UUID spaceId) { return service.goals(spaceId); }

    @PostMapping("/goals")
    @ResponseStatus(HttpStatus.CREATED)
    GoalView createGoal(@PathVariable UUID spaceId, @Valid @RequestBody GoalRequest request) {
        return service.createGoal(spaceId, request);
    }

    @PostMapping("/goals/{goalId}/contributions")
    GoalView contribute(@PathVariable UUID spaceId, @PathVariable UUID goalId,
                        @Valid @RequestBody GoalContributionRequest request) {
        return service.contribute(spaceId, goalId, request);
    }

    @GetMapping("/recurring")
    List<RecurringView> recurring(@PathVariable UUID spaceId) { return service.recurring(spaceId); }

    @PostMapping("/recurring")
    @ResponseStatus(HttpStatus.CREATED)
    RecurringView createRecurring(@PathVariable UUID spaceId, @Valid @RequestBody RecurringRequest request) {
        return service.createRecurring(spaceId, request);
    }

    @PostMapping("/recurring/run")
    RunRecurringResponse runRecurring(@PathVariable UUID spaceId,
                                      @RequestParam(required = false) LocalDate through) {
        return service.runRecurring(spaceId, through);
    }
}

