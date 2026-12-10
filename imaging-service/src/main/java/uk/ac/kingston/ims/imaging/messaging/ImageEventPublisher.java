/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : ImageEventPublisher.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Outbound event port of the imaging service: announces that
 *               an image was uploaded (Observer / publish-subscribe).
 *  Design ref : CWK1 Fig. 4 (upload sequence), TRD 9
 *  Traces to  : FR5, FR7
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.messaging;

import uk.ac.kingston.ims.common.events.ImageUploadedEvent;

/** Program to this interface; {@link OutboxImageEventPublisher} stores it in the transactional outbox (ADR-P4). */
public interface ImageEventPublisher {

    /**
     * @param event the upload event (routing key {@code image.uploaded})
     */
    void publishImageUploaded(ImageUploadedEvent event);
}
