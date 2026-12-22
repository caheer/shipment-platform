package com.example.shipment.client;

import com.example.shipment.dto.invoice.CreateInvoiceRequestDto;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.UUID;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class InvoiceRestClientTest {
    @Test
    void postsToInvoiceCollection() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        InvoiceRestClient client = new InvoiceRestClient(builder, "http://invoice-service");
        server.expect(requestTo("http://invoice-service/api/invoices"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.CREATED));

        client.createInvoice(new CreateInvoiceRequestDto(UUID.randomUUID(), "Shipment", null,
                null, UUID.randomUUID(), "Customer", null, UUID.randomUUID(), 1));
        server.verify();
    }
}
