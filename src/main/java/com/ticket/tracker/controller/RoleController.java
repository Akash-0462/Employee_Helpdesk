package com.ticket.tracker.controller;

import com.ticket.tracker.dto.RoleRequest;
import com.ticket.tracker.dto.RoleResponse;
import com.ticket.tracker.dto.RoleUpdateRequest;
import com.ticket.tracker.service.MasterDataService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/roles")
@PreAuthorize("hasRole('ADMIN')")
public class RoleController {

    private final MasterDataService masterDataService;

    public RoleController(MasterDataService masterDataService) {
        this.masterDataService = masterDataService;
    }

    @GetMapping
    public List<RoleResponse> list() {
        return masterDataService.listRoles();
    }

    @PostMapping
    public ResponseEntity<RoleResponse> create(@Valid @RequestBody RoleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(masterDataService.createRole(request));
    }

    @PutMapping("/{roleId}")
    public RoleResponse update(@PathVariable Long roleId, @Valid @RequestBody RoleUpdateRequest request) {
        return masterDataService.updateRole(roleId, request);
    }
}
