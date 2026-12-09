/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : api-gateway (tests)
 *  File       : RequestLoggingFilterTest.java
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Unit tests for correlation ID creation and propagation.
 *  Design ref : TRD 16
 *  Traces to  : NFR-Q2
 * ============================================================================
 */
package uk.ac.kingston.ims.gateway.filter;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import uk.ac.kingston.ims.common.web.CorrelationId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RequestLoggingFilterTest {

    private final RequestLoggingFilter filter = new RequestLoggingFilter();
    private final GatewayFilterChain chain = mock(GatewayFilterChain.class);

    RequestLoggingFilterTest() {
        when(chain.filter(any())).thenReturn(Mono.empty());
    }

    @Test
    void generatesIdAndPassesItDownstreamAndBack() {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/patients"));

        filter.filter(exchange, chain).block();

        String responseId = exchange.getResponse().getHeaders().getFirst(CorrelationId.HEADER);
        assertThat(responseId).isNotBlank();
        assertThat(downstreamHeader()).isEqualTo(responseId);
    }

    @Test
    void keepsCallersId() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/patients").header(CorrelationId.HEADER, "abc-123"));

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getHeaders().getFirst(CorrelationId.HEADER)).isEqualTo("abc-123");
        assertThat(downstreamHeader()).isEqualTo("abc-123");
    }

    private String downstreamHeader() {
        ArgumentCaptor<ServerWebExchange> captor = ArgumentCaptor.forClass(ServerWebExchange.class);
        verify(chain).filter(captor.capture());
        return captor.getValue().getRequest().getHeaders().getFirst(CorrelationId.HEADER);
    }
}
