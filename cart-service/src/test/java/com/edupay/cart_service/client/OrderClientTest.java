package com.edupay.cart_service.client;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class OrderClientTest {

    @Test
    void readsTheOrderReturnedByOrderService() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://order-service/api/v1/orders"))
                .andRespond(withSuccess("""
                        {"id": 7, "userId": 42, "status": "PENDING_PAYMENT",
                         "totalAmount": 50.00, "currency": "USD", "items": []}
                        """, MediaType.APPLICATION_JSON));

        var order = new OrderClient(builder, "http://order-service")
                .createOrder("Bearer token", List.of(new OrderClient.CheckoutItem(5L, 1)));

        assertEquals(7L, order.id());
        assertEquals("PENDING_PAYMENT", order.status());
        assertEquals(0, order.totalAmount().compareTo(new BigDecimal("50.00")));
        server.verify();
    }
}
