package com.edupay.api_gateway.filter;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.UUID;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter implements WebFilter {

    private static final String REQUEST_ID = "X-Request-ID";

    @Override
    public Mono<Void> filter(
            ServerWebExchange exchange,
            WebFilterChain chain
    ) {

        String incomingRequestId =
                exchange.getRequest()
                        .getHeaders()
                        .getFirst(REQUEST_ID);

        final String requestId =
                incomingRequestId == null || incomingRequestId.isBlank()
                        ? UUID.randomUUID().toString()
                        : incomingRequestId;

        ServerWebExchange mutatedExchange =
                exchange.mutate()
                        .request(request ->
                                request.header(REQUEST_ID, requestId))
                        .build();

        mutatedExchange.getResponse()
                .getHeaders()
                .set(REQUEST_ID, requestId);

        return chain.filter(mutatedExchange);
    }
}