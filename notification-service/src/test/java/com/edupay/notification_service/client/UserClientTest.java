package com.edupay.notification_service.client;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class UserClientTest {

    @Test
    void resolvesInternalIdFromUserServiceApiResponseDataEnvelope() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://user-service");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();

        server.expect(requestTo("http://user-service/api/v1/users/me"))
                .andExpect(header("Authorization", "Bearer test-token"))
                .andRespond(withSuccess(
                        """
                        {
                          "success": true,
                          "message": "Current user retrieved successfully",
                          "data": {
                            "id": 42,
                            "username": "student1"
                          }
                        }
                        """,
                        MediaType.APPLICATION_JSON
                ));

        UserClient client = new UserClient(builder.build());

        assertEquals(42L, client.getCurrentUserId("test-token"));
        server.verify();
    }
}
