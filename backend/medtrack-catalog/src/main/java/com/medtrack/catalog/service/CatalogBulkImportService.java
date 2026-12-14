package com.medtrack.catalog.service;

import com.medtrack.catalog.domain.Medicine;
import com.medtrack.catalog.dto.CreateMedicineRequest;
import com.medtrack.catalog.repository.MedicineRepository;
import com.medtrack.common.cache.CacheConfig;
import com.medtrack.common.exception.BusinessRuleException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CatalogBulkImportService {

    private final MedicineRepository medicineRepository;
    private final MedicineCatalogService catalogService;

    public CatalogBulkImportService(MedicineRepository medicineRepository, MedicineCatalogService catalogService) {
        this.medicineRepository = medicineRepository;
        this.catalogService = catalogService;
    }

    @Transactional
    @CacheEvict(value = CacheConfig.CATALOG_CACHE, allEntries = true)
    public BulkImportResult importCsv(String csvContent) {
        if (csvContent == null || csvContent.isBlank()) {
            throw new BusinessRuleException("CSV content cannot be empty");
        }
        Set<String> existingKeys = medicineRepository.findAll().stream()
                .map(m -> key(m.getAtcCode(), m.getBrandName(), m.getStrength()))
                .collect(Collectors.toSet());

        List<Medicine> imported = new ArrayList<>();
        int skipped = 0;

        try (BufferedReader reader = new BufferedReader(new StringReader(csvContent))) {
            String line;
            boolean headerSeen = false;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                if (!headerSeen && trimmed.toLowerCase().startsWith("genericname,")) {
                    headerSeen = true;
                    continue;
                }
                headerSeen = true;

                List<String> cols = parseCsvLine(trimmed);
                if (cols.size() < 6) {
                    skipped++;
                    continue;
                }
                String generic = cols.get(0);
                String brand = cols.get(1);
                String atc = cols.get(2).toUpperCase();
                String atcClass = cols.get(3);
                String form = cols.get(4);
                String strength = cols.get(5);
                String manufacturer = cols.size() > 6 ? cols.get(6) : "";
                String cdscoCode = cols.size() > 7 ? cols.get(7) : "";
                String cdscoSchedule = cols.size() > 8 ? cols.get(8) : "Schedule H";
                boolean essential = cols.size() > 9 && Boolean.parseBoolean(cols.get(9));
                String ndc = cols.size() > 10 ? cols.get(10) : "";
                String storage = cols.size() > 11 && !cols.get(11).isBlank() ? cols.get(11) : "Below 25C";

                String k = key(atc, brand, strength);
                if (existingKeys.contains(k)) {
                    skipped++;
                    continue;
                }
                existingKeys.add(k);

                Medicine created = catalogService.create(new CreateMedicineRequest(
                        generic, brand, atc, atcClass, form, strength,
                        manufacturer, cdscoCode, cdscoSchedule, essential, ndc, storage));
                imported.add(created);
            }
        } catch (BusinessRuleException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessRuleException("Failed to parse WHO ATC / CDSCO CSV: " + ex.getMessage());
        }

        return new BulkImportResult(imported.size(), skipped, imported);
    }

    @Transactional
    @CacheEvict(value = CacheConfig.CATALOG_CACHE, allEntries = true)
    public BulkImportResult importBundledWhoAtcCdscoDataset() {
        try {
            ClassPathResource resource = new ClassPathResource("datasets/who_atc_cdsco_extended.csv");
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                String content = br.lines().collect(Collectors.joining("\n"));
                return importCsv(content);
            }
        } catch (Exception ex) {
            throw new BusinessRuleException("Could not load bundled WHO ATC / CDSCO dataset: " + ex.getMessage());
        }
    }

    private String key(String atc, String brand, String strength) {
        return (atc + "|" + brand + "|" + strength).trim().toLowerCase();
    }

    private List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                fields.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields.add(current.toString().trim());
        return fields;
    }

    public record BulkImportResult(int importedCount, int skippedCount, List<Medicine> importedMedicines) {
    }
}
