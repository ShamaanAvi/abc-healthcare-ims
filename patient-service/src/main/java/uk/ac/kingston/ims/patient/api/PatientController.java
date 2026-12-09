/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : patient-service
 *  File       : PatientController.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : REST endpoints of the patient service (/api/patients) with role checks; delegates all rules to PatientService.
 *  Design ref : CWK1 Fig. 2 (IPatientAPI), Table 12, TRD 7.4
 *  Traces to  : FR1, FR2, FR4, FR11, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.patient.api;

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
import uk.ac.kingston.ims.common.error.ValidationException;
import uk.ac.kingston.ims.common.web.PageResponse;
import uk.ac.kingston.ims.patient.domain.Patient;
import uk.ac.kingston.ims.patient.domain.PatientStatus;
import uk.ac.kingston.ims.patient.service.PatientService;

import java.net.URI;
import java.util.Optional;
import java.util.Set;

/** {@code /api/patients}. Controllers never touch the repository. */
@RestController
@RequestMapping("/api/patients")
public class PatientController {

    /** Fields a client may sort by; anything else is a 400. */
    static final Set<String> SORTABLE_FIELDS = Set.of("id", "fullName", "createdAt", "dateOfBirth");
    static final String DEFAULT_SORT = "createdAt,desc";
    static final int DEFAULT_PAGE_SIZE = 20;
    static final int MAX_PAGE_SIZE = 100;

    private final PatientService patientService;

    /**
     * @param patientService patient business logic
     */
    public PatientController(PatientService patientService) {
        this.patientService = patientService;
    }

    /**
     * Registers a patient and their login.
     *
     * @param request patient details, username and password
     * @return 201 with a Location header and the new patient
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Register a patient (ADMIN)")
    public ResponseEntity<PatientResponse> create(@Valid @RequestBody CreatePatientRequest request) {
        Patient patient = patientService.createPatient(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(patient.getId()).toUri();
        return ResponseEntity.created(location).body(PatientMapper.toResponse(patient));
    }

    /**
     * Lists or searches active patients (FR13).
     *
     * @param query name fragment or patient ID, optional
     * @param page  zero-based page
     * @param size  page size, 1 to 100
     * @param sort  {@code field,direction}, field one of {@link #SORTABLE_FIELDS}, e.g. {@code createdAt,desc}
     * @return one page of patients
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','RADIOLOGIST')")
    @Operation(summary = "List or search patients (staff)")
    public PageResponse<PatientResponse> search(
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "" + DEFAULT_PAGE_SIZE) @Min(1) @Max(MAX_PAGE_SIZE) int size,
            @RequestParam(defaultValue = DEFAULT_SORT) String sort) {
        PageRequest pageable = PageRequest.of(page, size, parseSort(sort));
        return PatientMapper.toPageResponse(patientService.searchPatients(query, pageable));
    }

    /**
     * @param sort {@code field} or {@code field,asc|desc}
     * @return the Spring Data sort (descending when no direction is given)
     * @throws ValidationException for an unknown field or direction (400)
     */
    static Sort parseSort(String sort) {
        String[] parts = sort.split(",", -1);
        String field = parts[0].trim();
        if (parts.length > 2 || !SORTABLE_FIELDS.contains(field)) {
            throw new ValidationException("sort must be field,direction with field one of " + SORTABLE_FIELDS);
        }
        Sort.Direction direction = parts.length == 1 ? Sort.Direction.DESC
                : Sort.Direction.fromOptionalString(parts[1].trim())
                        .orElseThrow(() -> new ValidationException("sort direction must be asc or desc"));
        return Sort.by(direction, field);
    }

    /**
     * @param id patient ID
     * @return the patient; a PATIENT caller only gets their own record (FR4)
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','RADIOLOGIST','PATIENT')")
    @Operation(summary = "Get one patient (staff, or the patient themself)")
    public PatientResponse get(@PathVariable long id) {
        return PatientMapper.toResponse(patientService.getPatient(id));
    }

    /**
     * @param id      patient ID
     * @param request new details
     * @return the updated patient
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Update a patient (ADMIN)")
    public PatientResponse update(@PathVariable long id, @Valid @RequestBody UpdatePatientRequest request) {
        return PatientMapper.toResponse(patientService.updatePatient(id, request));
    }

    /**
     * Soft delete: record kept as INACTIVE, login disabled (FR2).
     *
     * @param id patient ID
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Deactivate a patient (ADMIN)")
    public void delete(@PathVariable long id) {
        patientService.deactivatePatient(id);
    }

    /**
     * @return number of active patients (FR11)
     */
    @GetMapping("/count")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Count active patients (ADMIN)")
    public PatientCountResponse count() {
        return new PatientCountResponse(patientService.countActivePatients());
    }

    /**
     * Existence check for other services (e.g. imaging before an upload).
     *
     * @param id patient ID
     * @return whether the ID exists and is active
     */
    @GetMapping("/{id}/exists")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','RADIOLOGIST')")
    @Operation(summary = "Does a patient ID exist? (staff, internal)")
    public PatientExistsResponse exists(@PathVariable long id) {
        Optional<PatientStatus> status = patientService.findStatus(id);
        return new PatientExistsResponse(status.isPresent(), status.filter(PatientStatus.ACTIVE::equals).isPresent());
    }
}
