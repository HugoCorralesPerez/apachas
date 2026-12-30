package com.hugocorrales.apachas.expense;

import com.hugocorrales.apachas.expense.ExpenseDtos.ExpensePage;
import com.hugocorrales.apachas.expense.ExpenseDtos.ExpenseRequest;
import com.hugocorrales.apachas.expense.ExpenseDtos.ExpenseResponse;
import com.hugocorrales.apachas.user.CurrentUser;

import jakarta.validation.Valid;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/groups/{groupId}/expenses")
public class ExpenseController {

    private final ExpenseService service;
    private final CsvExporter csvExporter;

    public ExpenseController(ExpenseService service, CsvExporter csvExporter) {
        this.service = service;
        this.csvExporter = csvExporter;
    }

    @GetMapping
    ExpensePage search(@PathVariable Long groupId, @RequestParam(required = false) String q,
            @RequestParam(required = false) Category category, @RequestParam(defaultValue = "0") int page,
            @AuthenticationPrincipal CurrentUser user) {
        return service.search(groupId, q, category, page, user);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ExpenseResponse create(@PathVariable Long groupId, @Valid @RequestBody ExpenseRequest request,
            @AuthenticationPrincipal CurrentUser user) {
        return service.create(groupId, request, user);
    }

    @PutMapping("/{expenseId}")
    ExpenseResponse update(@PathVariable Long groupId, @PathVariable Long expenseId,
            @Valid @RequestBody ExpenseRequest request, @AuthenticationPrincipal CurrentUser user) {
        return service.update(groupId, expenseId, request, user);
    }

    @DeleteMapping("/{expenseId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long groupId, @PathVariable Long expenseId,
            @AuthenticationPrincipal CurrentUser user) {
        service.delete(groupId, expenseId, user);
    }

    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    ResponseEntity<String> export(@PathVariable Long groupId, @AuthenticationPrincipal CurrentUser user) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"gastos.csv\"")
                .body(csvExporter.export(groupId, user));
    }
}
