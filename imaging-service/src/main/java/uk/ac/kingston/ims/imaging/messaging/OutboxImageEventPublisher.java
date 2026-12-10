/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : OutboxImageEventPublisher.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : ImageEventPublisher that stores ImageUploadedEvent in the
 *               service's transactional outbox (routing key image.uploaded),
 *               in the same transaction as the image metadata. The relay
 *               sends it once committed, retrying until RabbitMQ confirms.
 *               Replaces the direct RabbitImageEventPublisher (Phase 8R R03).
 *  Design ref : CWK1 Fig. 4, ADR-P4, TRD 9
 *  Traces to  : FR5, FR7
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.common.events.EventRouting;
import uk.ac.kingston.ims.common.events.ImageUploadedEvent;
import uk.ac.kingston.ims.common.outbox.EventOutbox;

/** Outbox implementation of {@link ImageEventPublisher}. */
@Component
public class OutboxImageEventPublisher implements ImageEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxImageEventPublisher.class);

    private final EventOutbox outbox;

    /**
     * @param outbox the service's transactional outbox (ims-common)
     */
    public OutboxImageEventPublisher(EventOutbox outbox) {
        this.outbox = outbox;
    }

    /**
     * Must be called inside the transaction that saves the image metadata.
     */
    @Override
    public void publishImageUploaded(ImageUploadedEvent event) {
        outbox.enqueue(EventRouting.IMAGE_UPLOADED, event.eventId(), event); // Traces: FR7, ADR-P4
        log.info("event=ImageUploaded stored eventId={} imageId={} patientId={} modality={}",
                event.eventId(), event.imageId(), event.patientId(), event.modality());
    }
}
