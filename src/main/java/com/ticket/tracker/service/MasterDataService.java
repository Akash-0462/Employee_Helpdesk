package com.ticket.tracker.service;

import com.ticket.tracker.dto.CategoryRequest;
import com.ticket.tracker.dto.CategoryResponse;
import com.ticket.tracker.dto.DepartmentRequest;
import com.ticket.tracker.dto.DepartmentResponse;
import com.ticket.tracker.dto.RoleRequest;
import com.ticket.tracker.dto.RoleResponse;
import com.ticket.tracker.dto.RoleUpdateRequest;
import com.ticket.tracker.entity.Category;
import com.ticket.tracker.entity.Department;
import com.ticket.tracker.entity.Role;
import com.ticket.tracker.exception.BadRequestException;
import com.ticket.tracker.exception.ConflictException;
import com.ticket.tracker.exception.ResourceNotFoundException;
import com.ticket.tracker.repository.CategoryRepository;
import com.ticket.tracker.repository.DepartmentRepository;
import com.ticket.tracker.repository.RoleRepository;
import com.ticket.tracker.security.RoleNames;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/** Roles, departments and categories: small admin-managed lookup data. */
@Service
@Transactional
public class MasterDataService {

    private static final Set<String> BUILT_IN_ROLES =
            Set.of(RoleNames.ADMIN, RoleNames.HR, RoleNames.AGENT, RoleNames.EMPLOYEE);

    private final RoleRepository roleRepository;
    private final DepartmentRepository departmentRepository;
    private final CategoryRepository categoryRepository;

    public MasterDataService(RoleRepository roleRepository,
                             DepartmentRepository departmentRepository,
                             CategoryRepository categoryRepository) {
        this.roleRepository = roleRepository;
        this.departmentRepository = departmentRepository;
        this.categoryRepository = categoryRepository;
    }

    // ---------- roles ----------

    @Transactional(readOnly = true)
    public List<RoleResponse> listRoles() {
        return roleRepository.findAllByOrderByRoleName().stream().map(RoleResponse::from).toList();
    }

    public RoleResponse createRole(RoleRequest request) {
        String name = request.roleName().trim().toUpperCase();
        if (roleRepository.existsByRoleName(name)) {
            throw new ConflictException("Role " + name + " already exists");
        }
        Role role = new Role();
        role.setRoleName(name);
        role.setDescription(request.description());
        return RoleResponse.from(roleRepository.save(role));
    }

    public RoleResponse updateRole(Long roleId, RoleUpdateRequest request) {
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new ResourceNotFoundException("Role " + roleId + " not found"));
        if (request.description() != null) {
            role.setDescription(request.description());
        }
        if (request.active() != null) {
            if (!request.active() && BUILT_IN_ROLES.contains(role.getRoleName())) {
                throw new BadRequestException("Built-in role " + role.getRoleName() + " cannot be deactivated");
            }
            role.setActive(request.active());
        }
        return RoleResponse.from(role);
    }

    // ---------- departments ----------

    @Transactional(readOnly = true)
    public List<DepartmentResponse> listDepartments(boolean includeInactive) {
        List<Department> list = includeInactive
                ? departmentRepository.findAllByOrderByDepartmentName()
                : departmentRepository.findByActiveTrueOrderByDepartmentName();
        return list.stream().map(DepartmentResponse::from).toList();
    }

    public DepartmentResponse createDepartment(DepartmentRequest request) {
        String name = request.departmentName().trim();
        if (departmentRepository.existsByDepartmentNameIgnoreCase(name)) {
            throw new ConflictException("Department " + name + " already exists");
        }
        Department department = new Department();
        department.setDepartmentName(name);
        department.setDescription(request.description());
        return DepartmentResponse.from(departmentRepository.save(department));
    }

    public DepartmentResponse updateDepartment(Long departmentId, DepartmentRequest request) {
        Department department = findDepartment(departmentId);
        String name = request.departmentName().trim();
        if (!name.equalsIgnoreCase(department.getDepartmentName())
                && departmentRepository.existsByDepartmentNameIgnoreCase(name)) {
            throw new ConflictException("Department " + name + " already exists");
        }
        department.setDepartmentName(name);
        department.setDescription(request.description());
        if (request.active() != null) {
            department.setActive(request.active());
        }
        return DepartmentResponse.from(department);
    }

    // ---------- categories ----------

    @Transactional(readOnly = true)
    public List<CategoryResponse> listCategories(Long departmentId, boolean includeInactive) {
        List<Category> list;
        if (includeInactive) {
            list = categoryRepository.findAllByOrderByCategoryName();
        } else if (departmentId != null) {
            list = categoryRepository.findByActiveTrueAndDepartmentDepartmentIdOrderByCategoryName(departmentId);
        } else {
            list = categoryRepository.findByActiveTrueOrderByCategoryName();
        }
        return list.stream().map(CategoryResponse::from).toList();
    }

    public CategoryResponse createCategory(CategoryRequest request) {
        Department department = findDepartment(request.departmentId());
        String name = request.categoryName().trim();
        if (categoryRepository.existsByCategoryNameIgnoreCaseAndDepartmentDepartmentId(name, department.getDepartmentId())) {
            throw new ConflictException("Category " + name + " already exists in " + department.getDepartmentName());
        }
        Category category = new Category();
        category.setCategoryName(name);
        category.setDepartment(department);
        return CategoryResponse.from(categoryRepository.save(category));
    }

    public CategoryResponse updateCategory(Long categoryId, CategoryRequest request) {
        Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category " + categoryId + " not found"));
        category.setCategoryName(request.categoryName().trim());
        category.setDepartment(findDepartment(request.departmentId()));
        if (request.active() != null) {
            category.setActive(request.active());
        }
        return CategoryResponse.from(category);
    }

    private Department findDepartment(Long departmentId) {
        return departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Department " + departmentId + " not found"));
    }
}
