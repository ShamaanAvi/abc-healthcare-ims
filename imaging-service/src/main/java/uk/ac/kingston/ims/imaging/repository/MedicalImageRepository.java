/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : MedicalImageRepository.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Spring Data repository for image metadata; filtered queries
 *               use JPA Specifications (see ImageSpecifications).
 *  Design ref : TRD 7.6
 *  Traces to  : FR5, FR13
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import uk.ac.kingston.ims.imaging.domain.MedicalImage;

import java.util.UUID;

/** Repository pattern: persistence of {@link MedicalImage} metadata. */
public interface MedicalImageRepository extends JpaRepository<MedicalImage, UUID>,
        JpaSpecificationExecutor<MedicalImage> {
}
