package com.ticket.tracker.controller;

import com.ticket.tracker.dto.CategoryRequest;
import com.ticket.tracker.dto.CategoryResponse;
import com.ticket.tracker.service.MasterDataService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final MasterDataService masterDataService;

    public CategoryController(MasterDataService masterDataService) {
        this.masterDataService = masterDataService;
    }

    // Any logged-in user: the category drop-down on the "new ticket" form.
    @GetMapping
    public List<CategoryResponse> listActive(@RequestParam(required = false) Long departmentId) {
        return masterDataService.listCategories(departmentId, false);
    }

    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    public List<CategoryResponse> listAll() {
        return masterDataService.listCategories(null, true);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CategoryResponse> create(@Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(masterDataService.createCategory(request));
    }

    @PutMapping("/{categoryId}")
    @PreAuthorize("hasRole('ADMIN')")
    public CategoryResponse update(@PathVariable Long categoryId, @Valid @RequestBody CategoryRequest request) {
        return masterDataService.updateCategory(categoryId, request);
    }
}
