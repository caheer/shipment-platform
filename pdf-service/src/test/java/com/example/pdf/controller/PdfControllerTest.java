package com.example.pdf.controller;

import com.example.pdf.PdfGenerationCoordinator;
import com.example.pdf.PdfJobRegistry;
import com.example.pdf.PdfJobStatus;
import com.example.pdf.dto.PdfJobDto;
import com.example.pdf.service.S3PdfStorageService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PdfControllerTest {
    private final PdfGenerationCoordinator coordinator = mock(PdfGenerationCoordinator.class);
    private final PdfJobRegistry registry = mock(PdfJobRegistry.class);
    private final S3PdfStorageService storage = mock(S3PdfStorageService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
            new PdfController(coordinator, registry, storage)).build();

    @Test
    void createsAndListsJobsForShipment() throws Exception {
        UUID shipmentId = UUID.randomUUID();
        String path = "/api/shipments/{shipmentId}/pdf-jobs";
        mvc.perform(post(path, shipmentId)).andExpect(status().isOk());
        mvc.perform(get(path, shipmentId)).andExpect(status().isOk());
        verify(coordinator).startGenerationAsync(shipmentId);
        verify(registry).findByShipmentId(shipmentId);
    }

    @Test
    void retrievesJobStatusAndFile() throws Exception {
        UUID id = UUID.randomUUID();
        String path = "/api/pdf-jobs/" + id;
        when(registry.getJob(id)).thenReturn(new PdfJobDto(id, UUID.randomUUID(),
                PdfJobStatus.COMPLETED, null, null, null, "job.pdf", null));
        when(registry.getStatus(id)).thenReturn(PdfJobStatus.COMPLETED);
        byte[] pdf = {1, 2};
        when(storage.downloadPdf("job.pdf")).thenReturn(pdf);

        mvc.perform(get(path)).andExpect(status().isOk()).andExpect(jsonPath("$.jobId").value(id.toString()));
        mvc.perform(get(path + "/status")).andExpect(status().isOk()).andExpect(jsonPath("$").value("COMPLETED"));
        mvc.perform(get(path + "/file")).andExpect(status().isOk()).andExpect(content().bytes(pdf));
    }
}
