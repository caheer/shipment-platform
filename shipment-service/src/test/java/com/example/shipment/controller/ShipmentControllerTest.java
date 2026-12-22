package com.example.shipment.controller;

import com.example.shipment.dto.shipment.ShipmentDetailsDto;
import com.example.shipment.dto.shipment.ShipmentDto;
import com.example.shipment.kafka.TestKafkaProducer;
import com.example.shipment.model.ShipmentStatus;
import com.example.shipment.service.ShipmentCommentService;
import com.example.shipment.service.ShipmentInvoiceService;
import com.example.shipment.service.ShipmentStatisticsService;
import com.example.shipment.service.ShipmentService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({ShipmentController.class, ShipmentCommentController.class, ShipmentInvoiceController.class,
        ShipmentStatisticsController.class, KafkaTestController.class})
class ShipmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ShipmentService shipmentService;

    @Test
    void shouldReturnShipmentDetails() throws Exception {

        // Arrange
        UUID shipmentId = UUID.randomUUID();

        ShipmentDetailsDto dto = new ShipmentDetailsDto(
                shipmentId,
                "Laptop",
                ShipmentStatus.CREATED,
                "Handle with care"
        );

        when(shipmentService.getShipmentById(shipmentId))
                .thenReturn(dto);

        // Act + Assert
        mockMvc.perform(get("/api/shipments/{shipmentId}",
                        shipmentId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.shipmentName").value("Laptop"))
                .andExpect(jsonPath("$.shipmentStatus").value("CREATED"));
    }

    @MockitoBean
    private ShipmentCommentService comments;
    @MockitoBean
    private ShipmentInvoiceService invoices;
    @MockitoBean
    private ShipmentStatisticsService statistics;
    @MockitoBean
    private TestKafkaProducer producer;

    @Test
    void collectionAndStaticPathsRemainDistinct() throws Exception {
        mockMvc.perform(get("/api/shipments")).andExpect(status().isOk());
        verify(shipmentService).getShipmentListPage(0, 5);
        mockMvc.perform(get("/api/shipments/search")).andExpect(status().isOk());
        verify(shipmentService).searchShipmentsByCriteria();
        mockMvc.perform(get("/api/shipments/status-counts")).andExpect(status().isOk());
        verify(statistics).getShipmentsStatusCount();
    }

    @Test
    void creationPointsToShipmentDetails() throws Exception {
        UUID id = UUID.randomUUID();
        when(shipmentService.createShipment(any())).thenReturn(new ShipmentDto(id, "Laptop"));
        mockMvc.perform(post("/api/shipments").contentType("application/json")
                        .content("""
                                {"shipmentName":"Laptop","shippingType":"STANDARD"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/shipments/" + id));
    }

    @Test
    void nestedResourcesUseShipmentId() throws Exception {
        UUID id = UUID.randomUUID();
        UUID commentId = UUID.randomUUID();
        String path = "/api/shipments/" + id;
        mockMvc.perform(get(path + "/pdf-data")).andExpect(status().isOk());
        verify(shipmentService).getShipmentPdfDataByShipmentId(id);
        mockMvc.perform(post(path + "/comments").contentType("application/json")
                .content("""
                        {"commentText":"Test","priorityAction":false}
                        """)).andExpect(status().isOk());
        mockMvc.perform(delete(path + "/comments/" + commentId)).andExpect(status().isOk());
        verify(comments).deleteShipmentComment(id, commentId);
        mockMvc.perform(post(path + "/invoice")).andExpect(status().isOk());
        verify(invoices).createShipmentInvoice(id);
        mockMvc.perform(post(path + "/invoice/revisions/2")).andExpect(status().isOk());
        verify(invoices).createShipmentInvoice(id, 2);
    }

    @Test
    void updatesKeepPatchAndNoContent() throws Exception {
        String path = "/api/shipments/" + UUID.randomUUID();
        mockMvc.perform(patch(path + "/status").contentType("application/json")
                .content("""
                        {"shipmentStatus":"IN_TRANSIT"}
                        """)).andExpect(status().isNoContent());
        mockMvc.perform(patch(path + "/customer").contentType("application/json")
                .content("""
                        {"customerId":"%s"}
                        """.formatted(UUID.randomUUID()))).andExpect(status().isNoContent());
        mockMvc.perform(patch(path + "/current-location").contentType("application/json")
                .content("""
                        {"locationId":"%s"}
                        """.formatted(UUID.randomUUID()))).andExpect(status().isNoContent());
    }

    @Test
    void diagnosticMessageRemainsARequestParameter() throws Exception {
        mockMvc.perform(post("/api/internal/kafka/messages").param("message", "test"))
                .andExpect(status().isOk());
        verify(producer).send("test");
    }
}
