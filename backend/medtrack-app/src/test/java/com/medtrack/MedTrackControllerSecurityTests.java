package com.medtrack;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medtrack.catalog.service.MedicineCatalogService;
import com.medtrack.inventory.domain.BatchStatus;
import com.medtrack.inventory.dto.ReceiveBatchRequest;
import com.medtrack.inventory.service.InventoryService;
import com.medtrack.notification.domain.AlertType;
import com.medtrack.notification.service.NotificationService;
import com.medtrack.transfer.domain.TransferPriority;
import com.medtrack.transfer.dto.CreateTransferRequest;
import com.medtrack.transfer.service.StockTransferService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class MedTrackControllerSecurityTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private MedicineCatalogService catalogService;

    @Autowired
    private StockTransferService transferService;

    @Autowired
    private NotificationService notificationService;

    private String loginAndGetToken(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", "medtrack123"));
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode json = objectMapper.readTree(response);
        return json.get("token").asText();
    }

    @Test
    void unauthenticatedMutationIsRejectedWith401() throws Exception {
        mockMvc.perform(post("/api/alerts/scan"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/availability/search").param("query", "Metformin"))
                .andExpect(status().isOk());
    }

    @Test
    void roleAndFacilityOwnershipAreEnforcedOnDispense() throws Exception {
        String patientToken = loginAndGetToken("aarav.patient@medtrack.local");
        String pharmacy1Token = loginAndGetToken("rohan@indiranagar-care.local");

        String fefoPayload = objectMapper.writeValueAsString(Map.of(
                "medicineId", 1L,
                "quantity", 4,
                "actor", "ROHAN_K",
                "notes", "FEFO MockMvc test"
        ));

        // Patient cannot dispense
        mockMvc.perform(post("/api/organizations/1/dispense")
                        .header("Authorization", "Bearer " + patientToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fefoPayload))
                .andExpect(status().isForbidden());

        // Pharmacy #1 admin cannot dispense from Hospital #2
        mockMvc.perform(post("/api/organizations/2/dispense")
                        .header("Authorization", "Bearer " + pharmacy1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fefoPayload))
                .andExpect(status().isForbidden());

        // Pharmacy #1 admin can FEFO-dispense from Pharmacy #1
        mockMvc.perform(post("/api/organizations/1/dispense")
                        .header("Authorization", "Bearer " + pharmacy1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(fefoPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalDispensed").value(4))
                .andExpect(jsonPath("$.allocations").isNotEmpty());
    }

    @Test
    void recallQuarantinesEntireSplitBatchLineageAndEmitsRecallAlert() throws Exception {
        Long medId = catalogService.findByAtcCode("N02BE01").get(0).getId();
        var parentBatch = inventoryService.receiveBatch(new ReceiveBatchRequest(
                1L, medId, "RECALL-TEST-99", "LOT-REC-99", "Micro Labs",
                LocalDate.now().minusDays(30), LocalDate.now().plusDays(180),
                60, 10, 32.0, 5L, "TEST_RECEIVER"));

        var trf = transferService.createRequest(new CreateTransferRequest(
                1L, 3L, medId, parentBatch.getId(), 20,
                TransferPriority.ROUTINE, "Split for recall propagation test", "TEST"));
        transferService.approve(trf.getId(), "TEST_APPROVER");
        var completed = transferService.complete(trf.getId(), "TEST_RECEIVER");
        assertThat(completed.getResultingBatchId()).isNotNull();

        String adminToken = loginAndGetToken("admin@medtrack.local");
        String recallPayload = objectMapper.writeValueAsString(Map.of(
                "reason", "Stability deviation reported by manufacturer",
                "actor", "CDSCO_RECALL_DESK"
        ));

        mockMvc.perform(post("/api/batches/recall/RECALL-TEST-99")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recallPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.batchesQuarantined").value(2))
                .andExpect(jsonPath("$.totalUnitsQuarantined").value(60));

        assertThat(inventoryService.getBatch(parentBatch.getId()).getStatus()).isEqualTo(BatchStatus.QUARANTINED);
        assertThat(inventoryService.getBatch(completed.getResultingBatchId()).getStatus())
                .isEqualTo(BatchStatus.QUARANTINED);

        assertThat(notificationService.listAlerts(false))
                .anyMatch(a -> a.getAlertType() == AlertType.BATCH_RECALL);
    }

    @Test
    void bulkWhoAtcCdscoDatasetImportAddsNewMedicines() throws Exception {
        String adminToken = loginAndGetToken("admin@medtrack.local");
        mockMvc.perform(post("/api/medicines/import/sample-dataset")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.importedCount").value(5));
    }
}
