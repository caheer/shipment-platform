package com.example.pdf.client;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ShipmentClientTest {

    @Test
    void requestsPdfDataForShipment() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        ShipmentClient client = new ShipmentClient(builder, "http://shipment-service");
        UUID id = UUID.randomUUID();
        server.expect(requestTo("http://shipment-service/api/shipments/" + id + "/pdf-data"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess());

        client.getShipmentPdfDataByShipmentId(id);
        server.verify();
    }
}
