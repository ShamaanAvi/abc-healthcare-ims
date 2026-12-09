/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : imaging-service
 *  File       : RabbitImageEventPublisher.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Sends ImageUploadedEvent to the ims.events topic exchange
 *               with routing key image.uploaded. Logs IDs only.
 *  Design ref : CWK1 Fig. 4, TRD 9, TRD 16
 *  Traces to  : FR5, FR7
 * ============================================================================
 */
package uk.ac.kingston.ims.imaging.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitOperations;
import org.springframework.stereotype.Component;
import uk.ac.kingston.ims.common.events.EventRouting;
import uk.ac.kingston.ims.common.events.ImageUploadedEvent;

/** RabbitMQ implementation of {@link ImageEventPublisher}. */
@Component
public class RabbitImageEventPublisher implements ImageEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitImageEventPublisher.class);

    private final RabbitOperations rabbitOperations;

    /**
     * @param rabbitOperations Boot-configured RabbitTemplate (JSON converter from ims-common)
     */
    public RabbitImageEventPublisher(RabbitOperations rabbitOperations) {
        this.rabbitOperations = rabbitOperations;
    }

    /**
     * Called after the metadata commit. A broker failure cannot undo the upload,
     * so it is logged at ERROR for follow-up (an outbox is future work).
     */
    @Override
    public void publishImageUploaded(ImageUploadedEvent event) {
        try {
            rabbitOperations.convertAndSend(EventRouting.EXCHANGE, EventRouting.IMAGE_UPLOADED, event);
            log.info("event=ImageUploaded imageId={} patientId={} modality={} uploadedBy={}",
                    event.imageId(), event.patientId(), event.modality(), event.uploadedBy());
        } catch (AmqpException brokerFailure) {
            log.error("ImageUploaded event NOT published eventId={} imageId={} reason={}",
                    event.eventId(), event.imageId(), brokerFailure.getMessage());
        }
    }
}
