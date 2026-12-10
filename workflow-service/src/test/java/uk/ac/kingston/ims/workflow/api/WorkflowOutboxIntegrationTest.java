/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : workflow-service
 *  File       : WorkflowOutboxIntegrationTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-11
 *  Purpose    : Runs the real transactional outbox inside workflow-service
 *               (H2): a recorded consultation stores its TaskRecordedEvent
 *               and audit record with the task and the relay hands both to
 *               the broker port; a refused request stores nothing; an event
 *               from imaging is turned into a task and announced through the
 *               outbox, once per event.
 *  Design ref : ADR-P4 (transactional outbox), CWK1 Fig. 4 and 5
 *  Traces to  : FR7, FR10, FR15, FR16, NFR3
 * ============================================================================
 */
package uk.ac.kingston.ims.workflow.api;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import uk.ac.kingston.ims.common.events.EventRouting;
import uk.ac.kingston.ims.common.events.ImageUploadedEvent;
import uk.ac.kingston.ims.common.outbox.EventSender;
import uk.ac.kingston.ims.common.outbox.JdbcOutboxRepository;
import uk.ac.kingston.ims.common.outbox.OutboxMessage;
import uk.ac.kingston.ims.workflow.client.PatientClient;
import uk.ac.kingston.ims.workflow.client.PatientExistsResponse;
import uk.ac.kingston.ims.workflow.messaging.WorkflowEventListener;
import uk.ac.kingston.ims.workflow.support.TestTokens;

import javax.sql.DataSource;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WorkflowOutboxIntegrationTest {

    private static final long RELAY_WAIT_MS = 5000;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private WorkflowEventListener listener;

    @Autowired
    private DataSource dataSource;

    @MockitoBean
    private PatientClient patientClient;

    /** Broker port: accepts everything, so the test checks what the relay hands over. */
    @MockitoBean
    private EventSender eventSender;

    private JdbcClient jdbc;

    @BeforeEach
    void setUp() {
        jdbc = JdbcClient.create(dataSource);
    }

    private long outboxRows(String routingKey) {
        return jdbc.sql("SELECT COUNT(*) FROM " + JdbcOutboxRepository.TABLE + " WHERE routing_key = ?")
                .param(routingKey).query(Long.class).single();
    }

    private long outboxRowsMentioning(String text) {
        return jdbc.sql("SELECT COUNT(*) FROM " + JdbcOutboxRepository.TABLE + " WHERE payload LIKE ?")
                .param("%" + text + "%").query(Long.class).single();
    }

    @Test
    void consultation_storesTaskEventAndAuditWithTheTaskAndTheRelaySendsThem() throws Exception {
        when(patientClient.exists(anyLong())).thenReturn(new PatientExistsResponse(true, true));
        long tasksBefore = outboxRows(EventRouting.TASK_RECORDED);

        mockMvc.perform(post("/api/workflow/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":100201,\"notes\":\"Discussed results\"}")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isCreated());

        assertThat(outboxRows(EventRouting.TASK_RECORDED)).isEqualTo(tasksBefore + 1);
        assertThat(outboxRowsMentioning("\"patientId\":100201")).isGreaterThanOrEqualTo(2); // event + audit
        verify(eventSender, timeout(RELAY_WAIT_MS)).send(argThat((OutboxMessage message) ->
                message.routingKey().equals(EventRouting.TASK_RECORDED) && message.payload().contains("100201")));
        verify(eventSender, timeout(RELAY_WAIT_MS)).send(argThat((OutboxMessage message) ->
                message.routingKey().startsWith("audit.") && message.payload().contains("100201")));
    }

    @Test
    void refusedConsultation_storesNothing() throws Exception {
        when(patientClient.exists(anyLong())).thenReturn(new PatientExistsResponse(true, false)); // inactive

        mockMvc.perform(post("/api/workflow/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"patientId\":100202,\"notes\":\"Discussed results\"}")
                        .header(HttpHeaders.AUTHORIZATION, TestTokens.doctor()))
                .andExpect(status().isNotFound());

        assertThat(outboxRowsMentioning("\"patientId\":100202")).isZero();
    }

    @Test
    void imageEvent_becomesOneTaskAnnouncedThroughTheOutbox() {
        UUID imageId = UUID.randomUUID();
        ImageUploadedEvent event = new ImageUploadedEvent(UUID.randomUUID(), Instant.parse("2026-12-11T09:00:00Z"),
                imageId, 100203L, "CT", "LUNG_CANCER", 500001L);

        listener.onImageUploaded(event);

        assertThat(outboxRowsMentioning(imageId.toString())).isEqualTo(1);
        verify(eventSender, timeout(RELAY_WAIT_MS)).send(argThat((OutboxMessage message) ->
                message.routingKey().equals(EventRouting.TASK_RECORDED)
                        && message.payload().contains(imageId.toString())));
        long tasks = jdbc.sql("SELECT COUNT(*) FROM workflow_task WHERE image_id = ?").param(imageId)
                .query(Long.class).single();
        assertThat(tasks).isEqualTo(1);
    }
}
