package com.ticket.tracker.controller;

import com.ticket.tracker.dto.DepartmentRequest;
import com.ticket.tracker.dto.DepartmentResponse;
import com.ticket.tracker.service.MasterDataService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/departments")
public class DepartmentController {

    private final MasterDataService masterDataService;

    public DepartmentController(MasterDataService masterDataService) {
        this.masterDataService = masterDataService;
    }

    // Any logged-in user: active departments only.
    @GetMapping
    public List<DepartmentResponse> listActive() {
        return masterDataService.listDepartments(false);
    }

    @GetMapping("/all")
    @PreAuthorize("hasRole('ADMIN')")
    public List<DepartmentResponse> listAll() {
        return masterDataService.listDepartments(true);
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<DepartmentResponse> create(@Valid @RequestBody DepartmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(masterDataService.createDepartment(request));
    }

    @PutMapping("/{departmentId}")
    @PreAuthorize("hasRole('ADMIN')")
    public DepartmentResponse update(@PathVariable Long departmentId, @Valid @RequestBody DepartmentRequest request) {
        return masterDataService.updateDepartment(departmentId, request);
    }
}
