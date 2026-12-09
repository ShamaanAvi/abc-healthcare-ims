/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : staff-service
 *  File       : StaffController.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : REST endpoints of the staff service (/api/staff) with role
 *               checks; delegates all rules to StaffService.
 *  Design ref : CWK1 Fig. 3, TRD 7.5
 *  Traces to  : FR3, FR11
 * ============================================================================
 */
package uk.ac.kingston.ims.staff.api;

import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import uk.ac.kingston.ims.common.web.PageResponse;
import uk.ac.kingston.ims.staff.domain.MedicalStaff;
import uk.ac.kingston.ims.staff.domain.StaffType;
import uk.ac.kingston.ims.staff.service.StaffService;

import java.net.URI;

/** {@code /api/staff}. Controllers never touch the repository. */
@RestController
@RequestMapping("/api/staff")
public class StaffController {

    static final int DEFAULT_PAGE_SIZE = 20;
    static final int MAX_PAGE_SIZE = 100;

    private final StaffService staffService;

    /**
     * @param staffService staff business logic
     */
    public StaffController(StaffService staffService) {
        this.staffService = staffService;
    }

    /**
     * @param request staff details, type, username and password
     * @return 201 with a Location header and the new staff member
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Register a doctor or radiologist (ADMIN)")
    public ResponseEntity<StaffResponse> create(@Valid @RequestBody CreateStaffRequest request) {
        MedicalStaff staff = staffService.createStaff(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(staff.getId()).toUri();
        return ResponseEntity.created(location).body(StaffMapper.toResponse(staff));
    }

    /**
     * @param type DOCTOR or RADIOLOGIST, optional (400 for anything else)
     * @param page zero-based page
     * @param size page size, 1 to 100
     * @return one page of active staff, ordered by name
     */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "List staff, optionally by type (ADMIN)")
    public PageResponse<StaffResponse> list(
            @RequestParam(required = false) StaffType type,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "" + DEFAULT_PAGE_SIZE) @Min(1) @Max(MAX_PAGE_SIZE) int size) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by("fullName"));
        return StaffMapper.toPageResponse(staffService.listStaff(type, pageable));
    }

    /**
     * @param id staff ID
     * @return the staff member
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','RADIOLOGIST')")
    @Operation(summary = "Get one staff member (staff)")
    public StaffResponse get(@PathVariable long id) {
        return StaffMapper.toResponse(staffService.getStaff(id));
    }

    /**
     * @param id      staff ID
     * @param request new details
     * @return the updated staff member
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update a staff member (ADMIN)")
    public StaffResponse update(@PathVariable long id, @Valid @RequestBody UpdateStaffRequest request) {
        return StaffMapper.toResponse(staffService.updateStaff(id, request));
    }

    /**
     * Soft delete: record kept as INACTIVE, login disabled.
     *
     * @param id staff ID
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Deactivate a staff member (ADMIN)")
    public void delete(@PathVariable long id) {
        staffService.deactivateStaff(id);
    }

    /**
     * @return active doctors, radiologists and total (FR11)
     */
    @GetMapping("/count")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Count active staff by type (ADMIN)")
    public StaffCountResponse count() {
        return StaffMapper.toResponse(staffService.countStaff());
    }
}
