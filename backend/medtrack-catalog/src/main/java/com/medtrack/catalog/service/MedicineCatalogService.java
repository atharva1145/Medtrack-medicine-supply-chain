package com.medtrack.catalog.service;

import com.medtrack.catalog.domain.Medicine;
import com.medtrack.catalog.dto.CreateMedicineRequest;
import com.medtrack.catalog.repository.MedicineRepository;
import com.medtrack.common.cache.CacheConfig;
import com.medtrack.common.exception.ResourceNotFoundException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MedicineCatalogService {

    private final MedicineRepository medicineRepository;
    private final OpenFdaClientService openFdaClientService;

    public MedicineCatalogService(MedicineRepository medicineRepository, OpenFdaClientService openFdaClientService) {
        this.medicineRepository = medicineRepository;
        this.openFdaClientService = openFdaClientService;
    }

    @Cacheable(value = CacheConfig.CATALOG_CACHE, key = "#query == null ? 'ALL' : #query.trim().toLowerCase()")
    public List<Medicine> search(String query) {
        if (query == null || query.isBlank()) {
            return medicineRepository.findAll();
        }
        return medicineRepository.search(query.trim());
    }

    public Medicine getById(Long id) {
        return medicineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Medicine not found: " + id));
    }

    public List<Medicine> findByAtcCode(String atcCode) {
        return medicineRepository.findByAtcCodeIgnoreCase(atcCode);
    }

    @Transactional
    @CacheEvict(value = CacheConfig.CATALOG_CACHE, allEntries = true)
    public Medicine create(CreateMedicineRequest request) {
        Medicine m = new Medicine();
        m.setGenericName(request.genericName());
        m.setBrandName(request.brandName());
        m.setAtcCode(request.atcCode().toUpperCase());
        m.setAtcClass(request.atcClass());
        m.setDosageForm(request.dosageForm());
        m.setStrength(request.strength());
        m.setManufacturer(request.manufacturer());
        m.setCdscoCode(request.cdscoCode());
        m.setCdscoSchedule(request.cdscoSchedule());
        m.setEssentialMedicine(request.essentialMedicine());
        m.setNdcCode(request.ndcCode());
        m.setStorageCondition(request.storageCondition() != null ? request.storageCondition() : "Below 25C, Dry Place");
        return medicineRepository.save(m);
    }

    @Transactional
    @CacheEvict(value = CacheConfig.CATALOG_CACHE, allEntries = true)
    public Medicine enrichFromOpenFda(Long medicineId) {
        Medicine medicine = getById(medicineId);
        OpenFdaClientService.OpenFdaReference ref = openFdaClientService.lookupByGenericName(medicine.getGenericName());
        if ((medicine.getNdcCode() == null || medicine.getNdcCode().isBlank()) && !"N/A".equals(ref.productNdc())) {
            medicine.setNdcCode(ref.productNdc());
        }
        medicine.setOpenFdaReferenceSummary("[" + ref.sourceStatus() + "] " + ref.indicationsSummary()
                + " (" + ref.disclaimer() + ")");
        return medicineRepository.save(medicine);
    }
}
