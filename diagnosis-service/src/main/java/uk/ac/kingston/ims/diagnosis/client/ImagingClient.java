/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : diagnosis-service
 *  File       : ImagingClient.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Declarative HTTP interface to imaging-service. A new report
 *               takes its patientId and modality from the image, so a
 *               radiologist cannot attach a report to the wrong patient.
 *               The caller's JWT is forwarded by TokenRelay.
 *  Design ref : CWK1 Fig. 2 (IImagingAPI), Fig. 5, TRD 7.8, TRD 8
 *  Traces to  : FR8, FR9
 * ============================================================================
 */
package uk.ac.kingston.ims.diagnosis.client;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

import java.util.UUID;

/** Client for {@code imaging-service /api/images}. */
@HttpExchange("/api/images")
public interface ImagingClient {

    /**
     * @param imageId image ID
     * @return the image metadata this service needs
     */
    @GetExchange("/{id}")
    ImageSummaryResponse getImage(@PathVariable("id") UUID imageId);
}
