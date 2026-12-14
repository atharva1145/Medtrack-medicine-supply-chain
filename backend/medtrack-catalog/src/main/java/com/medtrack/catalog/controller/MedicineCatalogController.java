package com.medtrack.catalog.controller;

import com.medtrack.catalog.domain.Medicine;
import com.medtrack.catalog.dto.CreateMedicineRequest;
import com.medtrack.catalog.service.CatalogBulkImportService;
import com.medtrack.catalog.service.MedicineCatalogService;
import com.medtrack.catalog.service.OpenFdaClientService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/medicines")
public class MedicineCatalogController {

    private final MedicineCatalogService catalogService;
    private final OpenFdaClientService openFdaClientService;
    private final CatalogBulkImportService bulkImportService;

    public MedicineCatalogController(
            MedicineCatalogService catalogService,
            OpenFdaClientService openFdaClientService,
            CatalogBulkImportService bulkImportService) {
        this.catalogService = catalogService;
        this.openFdaClientService = openFdaClientService;
        this.bulkImportService = bulkImportService;
    }

    @GetMapping
    public List<Medicine> listOrSearch(@RequestParam(required = false) String query) {
        return catalogService.search(query);
    }

    @GetMapping("/{id}")
    public Medicine getMedicine(@PathVariable Long id) {
        return catalogService.getById(id);
    }

    @GetMapping("/atc/{atcCode}")
    public List<Medicine> byAtc(@PathVariable String atcCode) {
        return catalogService.findByAtcCode(atcCode);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Medicine create(@Valid @RequestBody CreateMedicineRequest request) {
        return catalogService.create(request);
    }

    @PostMapping("/{id}/enrich-openfda")
    public Medicine enrichFromOpenFda(@PathVariable Long id) {
        return catalogService.enrichFromOpenFda(id);
    }

    @GetMapping("/openfda-reference")
    public OpenFdaClientService.OpenFdaReference lookupOpenFda(@RequestParam String genericName) {
        return openFdaClientService.lookupByGenericName(genericName);
    }

    @PostMapping("/import/csv")
    @ResponseStatus(HttpStatus.CREATED)
    public CatalogBulkImportService.BulkImportResult importCsv(@RequestBody Map<String, String> payload) {
        return bulkImportService.importCsv(payload.get("csv"));
    }

    @PostMapping("/import/sample-dataset")
    @ResponseStatus(HttpStatus.CREATED)
    public CatalogBulkImportService.BulkImportResult importSampleDataset() {
        return bulkImportService.importBundledWhoAtcCdscoDataset();
    }
}
