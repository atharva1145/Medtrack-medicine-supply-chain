package com.medtrack.seed;

import com.medtrack.catalog.domain.Medicine;
import com.medtrack.catalog.dto.CreateMedicineRequest;
import com.medtrack.catalog.service.MedicineCatalogService;
import com.medtrack.inventory.domain.MedicineBatch;
import com.medtrack.inventory.dto.DispenseRequest;
import com.medtrack.inventory.dto.ReceiveBatchRequest;
import com.medtrack.inventory.service.InventoryService;
import com.medtrack.notification.domain.DemandHistoryRecord;
import com.medtrack.notification.repository.DemandHistoryRepository;
import com.medtrack.notification.service.NotificationService;
import com.medtrack.transfer.domain.StockTransferRequest;
import com.medtrack.transfer.domain.TransferPriority;
import com.medtrack.transfer.dto.CreateTransferRequest;
import com.medtrack.transfer.service.StockTransferService;
import com.medtrack.userpharmacy.domain.Organization;
import com.medtrack.userpharmacy.domain.OrganizationType;
import com.medtrack.userpharmacy.domain.UserRole;
import com.medtrack.userpharmacy.dto.CreateOrganizationRequest;
import com.medtrack.userpharmacy.dto.CreateUserRequest;
import com.medtrack.userpharmacy.service.OrganizationService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Random;

@Component
public class SyntheticDataSeeder implements CommandLineRunner {

    private final OrganizationService organizationService;
    private final MedicineCatalogService catalogService;
    private final InventoryService inventoryService;
    private final StockTransferService transferService;
    private final DemandHistoryRepository demandHistoryRepository;
    private final NotificationService notificationService;

    public SyntheticDataSeeder(
            OrganizationService organizationService,
            MedicineCatalogService catalogService,
            InventoryService inventoryService,
            StockTransferService transferService,
            DemandHistoryRepository demandHistoryRepository,
            NotificationService notificationService) {
        this.organizationService = organizationService;
        this.catalogService = catalogService;
        this.inventoryService = inventoryService;
        this.transferService = transferService;
        this.demandHistoryRepository = demandHistoryRepository;
        this.notificationService = notificationService;
    }

    @Override
    public void run(String... args) {
        if (!organizationService.listOrganizations(null, null).isEmpty()) {
            return;
        }

        // 1. Register Pharmacies, Hospitals, and Distributors with OpenStreetMap coordinates
        Organization blrApollo = organizationService.registerOrganization(new CreateOrganizationRequest(
                "Indiranagar Care Pharmacy", "KA-BLR-PH-101", OrganizationType.PHARMACY,
                "100 Feet Road, Indiranagar", "Bengaluru", "Karnataka", "560038",
                12.9784, 77.6408, "+91-80-4112-1001", "indiranagar@medtrack.local", "07:00 - 23:00"));

        Organization blrHospital = organizationService.registerOrganization(new CreateOrganizationRequest(
                "St. Martha's Regional Hospital Pharmacy", "KA-BLR-HS-102", OrganizationType.HOSPITAL,
                "Nrupathunga Road, Sampangi Rama Nagar", "Bengaluru", "Karnataka", "560001",
                12.9698, 77.5886, "+91-80-2227-5081", "pharmacy@stmarthas.local", "24x7 Emergency"));

        Organization blrKoramangala = organizationService.registerOrganization(new CreateOrganizationRequest(
                "Koramangala Wellness Chemist", "KA-BLR-PH-103", OrganizationType.PHARMACY,
                "80 Feet Road, 4th Block Koramangala", "Bengaluru", "Karnataka", "560034",
                12.9352, 77.6245, "+91-80-4123-2090", "koramangala@medtrack.local", "08:00 - 22:30"));

        Organization blrWhitefield = organizationService.registerOrganization(new CreateOrganizationRequest(
                "Whitefield Community Meds", "KA-BLR-PH-104", OrganizationType.PHARMACY,
                "ITPL Main Road, Whitefield", "Bengaluru", "Karnataka", "560066",
                12.9698, 77.7499, "+91-80-4209-3311", "whitefield@medtrack.local", "08:00 - 22:00"));

        Organization blrDistributor = organizationService.registerOrganization(new CreateOrganizationRequest(
                "Deccan Pharma Logistics Hub", "KA-BLR-DS-105", OrganizationType.DISTRIBUTOR,
                "Peenya Industrial Area Phase II", "Bengaluru", "Karnataka", "560058",
                13.0285, 77.5197, "+91-80-2839-8800", "dispatch@deccanpharma.local", "06:00 - 20:00"));

        Organization mumChemist = organizationService.registerOrganization(new CreateOrganizationRequest(
                "Bandra Seaface Pharmacy", "MH-MUM-PH-201", OrganizationType.PHARMACY,
                "Hill Road, Bandra West", "Mumbai", "Maharashtra", "400050",
                19.0544, 72.8295, "+91-22-2640-1122", "bandra@medtrack.local", "08:00 - 23:00"));

        Organization mumHospital = organizationService.registerOrganization(new CreateOrganizationRequest(
                "Lilavati Central Dispensary", "MH-MUM-HS-202", OrganizationType.HOSPITAL,
                "A-791 Bandra Reclamation", "Mumbai", "Maharashtra", "400050",
                19.0510, 72.8286, "+91-22-2675-1000", "dispensary@lilavati.local", "24x7 Emergency"));

        Organization delChemist = organizationService.registerOrganization(new CreateOrganizationRequest(
                "Connaught Health Pharmacy", "DL-DEL-PH-301", OrganizationType.PHARMACY,
                "Block B, Connaught Place", "Delhi", "Delhi", "110001",
                28.6315, 77.2167, "+91-11-2334-4411", "cp@medtrack.local", "08:00 - 22:00"));

        Organization delHospital = organizationService.registerOrganization(new CreateOrganizationRequest(
                "AIIMS Coordinated Relief Store", "DL-DEL-HS-302", OrganizationType.HOSPITAL,
                "Sri Aurobindo Marg, Ansari Nagar", "Delhi", "Delhi", "110029",
                28.5672, 77.2100, "+91-11-2658-8500", "store@aiims-coord.local", "24x7 Emergency"));

        organizationService.registerUser(new CreateUserRequest(
                "Aarav Sharma", "aarav.patient@medtrack.local", UserRole.PATIENT, null, "Bengaluru"));
        organizationService.registerUser(new CreateUserRequest(
                "Dr. Meera Nair", "meera.nair@stmarthas.local", UserRole.HOSPITAL_ADMIN, blrHospital.getId(), "Bengaluru"));
        organizationService.registerUser(new CreateUserRequest(
                "Rohan Kulkarni", "rohan@indiranagar-care.local", UserRole.PHARMACY_ADMIN, blrApollo.getId(), "Bengaluru"));
        organizationService.registerUser(new CreateUserRequest(
                "Kavita Rao", "kavita@deccanpharma.local", UserRole.DISTRIBUTOR, blrDistributor.getId(), "Bengaluru"));
        organizationService.registerUser(new CreateUserRequest(
                "MedTrack Network Admin", "admin@medtrack.local", UserRole.SYSTEM_ADMIN, null, "Bengaluru"));

        // 2. Seed Standardized Medicine Catalog (WHO ATC + CDSCO + OpenFDA NDC ref)
        Medicine metformin = catalogService.create(new CreateMedicineRequest(
                "Metformin Hydrochloride", "Glycomet-500", "A10BA02", "Blood glucose lowering drugs (Biguanides)",
                "Tablet", "500 mg", "USV Pvt Ltd", "CDSCO-NLEM-A10-01", "Schedule H", true, "0093-1048", "Below 25C"));
        Medicine amoxicillin = catalogService.create(new CreateMedicineRequest(
                "Amoxicillin", "Mox-500", "J01CA04", "Beta-lactam antibacterials, penicillins",
                "Capsule", "500 mg", "Sun Pharma", "CDSCO-NLEM-J01-04", "Schedule H1", true, "0093-3109", "Below 25C"));
        Medicine azithromycin = catalogService.create(new CreateMedicineRequest(
                "Azithromycin", "Azithral-500", "J01FA10", "Macrolides",
                "Tablet", "500 mg", "Alembic Pharma", "CDSCO-NLEM-J01-12", "Schedule H1", true, "0069-3060", "Below 30C"));
        Medicine insulin = catalogService.create(new CreateMedicineRequest(
                "Insulin Glargine", "Basalog 100IU/mL", "A10AE04", "Insulins and analogues, long-acting",
                "Injection Pen", "100 IU/mL", "Biocon Biologics", "CDSCO-BIO-A10-09", "Schedule H", true, "0088-2220", "Cold Chain 2-8C"));
        Medicine losartan = catalogService.create(new CreateMedicineRequest(
                "Losartan Potassium", "Losar-50", "C09CA01", "Angiotensin II receptor blockers",
                "Tablet", "50 mg", "Unichem Labs", "CDSCO-NLEM-C09-02", "Schedule H", true, "0006-0952", "Below 25C"));
        Medicine salbutamol = catalogService.create(new CreateMedicineRequest(
                "Salbutamol Sulfate", "Asthalin Inhaler", "R03AC02", "Selective beta-2-adrenoreceptor agonists",
                "MDI Inhaler", "100 mcg/puff", "Cipla Ltd", "CDSCO-NLEM-R03-01", "Schedule H", true, "0173-0682", "Below 30C"));
        Medicine paracetamol = catalogService.create(new CreateMedicineRequest(
                "Paracetamol", "Dolo-650", "N02BE01", "Anilides (Analgesics & Antipyretics)",
                "Tablet", "650 mg", "Micro Labs", "CDSCO-OTC-N02-01", "OTC / Schedule K", true, "50580-449", "Below 30C"));
        Medicine atorvastatin = catalogService.create(new CreateMedicineRequest(
                "Atorvastatin", "Atorva-20", "C10AA05", "HMG CoA reductase inhibitors (Statins)",
                "Tablet", "20 mg", "Zydus Lifesciences", "CDSCO-NLEM-C10-03", "Schedule H", true, "0071-0156", "Below 25C"));
        Medicine ceftriaxone = catalogService.create(new CreateMedicineRequest(
                "Ceftriaxone Sodium", "Monocef-1g", "J01DD04", "Third-generation cephalosporins",
                "IV Vial", "1 g", "Aristo Pharma", "CDSCO-NLEM-J01-19", "Schedule H1", true, "0409-7332", "Below 25C"));
        Medicine oseltamivir = catalogService.create(new CreateMedicineRequest(
                "Oseltamivir Phosphate", "Fluvir-75", "J05AH02", "Neuraminidase inhibitors (Antivirals)",
                "Capsule", "75 mg", "Hetero Healthcare", "CDSCO-H1-J05-02", "Schedule H1", false, "0004-0800", "Below 25C"));

        LocalDate today = LocalDate.now();

        // 3. Seed Multi-Batch Inventory (healthy, expiring-soon surplus, and shortage scenarios)
        MedicineBatch metBlr1 = inventoryService.receiveBatch(new ReceiveBatchRequest(
                blrApollo.getId(), metformin.getId(), "MET-26A1", "LOT-BLR-01", "USV Pvt Ltd",
                today.minusMonths(9), today.plusDays(38), 180, 30, 42.0, blrDistributor.getId(), "ROHAN_K"));
        inventoryService.dispense(metBlr1.getId(), new DispenseRequest(25, "ROHAN_K", "Daily counter dispensing"));

        inventoryService.receiveBatch(new ReceiveBatchRequest(
                blrHospital.getId(), metformin.getId(), "MET-26B4", "LOT-BLR-02", "USV Pvt Ltd",
                today.minusMonths(4), today.plusMonths(10), 220, 40, 40.0, blrDistributor.getId(), "MEERA_N"));

        // Koramangala is low on Metformin -> great match for Indiranagar expiring surplus!
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                blrKoramangala.getId(), metformin.getId(), "MET-26K1", "LOT-BLR-03", "USV Pvt Ltd",
                today.minusMonths(5), today.plusMonths(8), 14, 30, 44.0, blrDistributor.getId(), "KOR_DESK"));

        // Amoxicillin: Whitefield has expiring surplus, Hospital & Koramangala are critically low
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                blrWhitefield.getId(), amoxicillin.getId(), "AMX-26W9", "LOT-WFD-09", "Sun Pharma",
                today.minusMonths(10), today.plusDays(32), 160, 25, 85.0, blrDistributor.getId(), "WFD_ADMIN"));
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                blrHospital.getId(), amoxicillin.getId(), "AMX-26H2", "LOT-HSP-02", "Sun Pharma",
                today.minusMonths(3), today.plusMonths(9), 18, 45, 82.0, blrDistributor.getId(), "MEERA_N"));

        // Insulin Cold-Chain: Regional shortage in Bengaluru (low across pharmacies), healthy in Distributor
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                blrApollo.getId(), insulin.getId(), "INS-26C1", "CC-901", "Biocon Biologics",
                today.minusMonths(2), today.plusDays(42), 85, 20, 620.0, blrDistributor.getId(), "ROHAN_K"));
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                blrHospital.getId(), insulin.getId(), "INS-26C2", "CC-902", "Biocon Biologics",
                today.minusMonths(2), today.plusMonths(7), 12, 30, 610.0, blrDistributor.getId(), "MEERA_N"));
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                blrKoramangala.getId(), insulin.getId(), "INS-26C3", "CC-903", "Biocon Biologics",
                today.minusMonths(2), today.plusMonths(6), 6, 20, 635.0, blrDistributor.getId(), "KOR_DESK"));
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                blrDistributor.getId(), insulin.getId(), "INS-26DIST", "CC-999", "Biocon Biologics",
                today.minusMonths(1), today.plusMonths(11), 350, 50, 580.0, null, "KAVITA_R"));

        // Azithromycin, Salbutamol, Paracetamol, Losartan, Atorvastatin, Ceftriaxone, Oseltamivir
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                blrApollo.getId(), azithromycin.getId(), "AZM-26A7", "LOT-AZ-7", "Alembic Pharma",
                today.minusMonths(4), today.plusMonths(11), 140, 25, 118.0, blrDistributor.getId(), "ROHAN_K"));
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                blrKoramangala.getId(), salbutamol.getId(), "SAL-26K4", "LOT-SB-4", "Cipla Ltd",
                today.minusMonths(8), today.plusDays(48), 115, 20, 155.0, blrDistributor.getId(), "KOR_DESK"));
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                blrWhitefield.getId(), salbutamol.getId(), "SAL-26W1", "LOT-SB-1", "Cipla Ltd",
                today.minusMonths(3), today.plusMonths(14), 10, 25, 158.0, blrDistributor.getId(), "WFD_ADMIN"));
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                blrHospital.getId(), ceftriaxone.getId(), "CEF-26H8", "LOT-CF-8", "Aristo Pharma",
                today.minusMonths(2), today.plusMonths(12), 95, 30, 68.0, blrDistributor.getId(), "MEERA_N"));
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                blrApollo.getId(), paracetamol.getId(), "PCM-26A1", "LOT-PC-1", "Micro Labs",
                today.minusMonths(2), today.plusMonths(18), 420, 60, 32.0, blrDistributor.getId(), "ROHAN_K"));
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                blrWhitefield.getId(), losartan.getId(), "LOS-26W3", "LOT-LS-3", "Unichem Labs",
                today.minusMonths(3), today.plusMonths(15), 110, 25, 74.0, blrDistributor.getId(), "WFD_ADMIN"));
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                blrHospital.getId(), atorvastatin.getId(), "ATV-26H5", "LOT-AT-5", "Zydus",
                today.minusMonths(3), today.plusMonths(14), 150, 30, 130.0, blrDistributor.getId(), "MEERA_N"));

        // Mumbai & Delhi batches
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                mumChemist.getId(), metformin.getId(), "MET-26M1", "LOT-MUM-1", "USV Pvt Ltd",
                today.minusMonths(6), today.plusDays(40), 140, 25, 43.0, null, "MUM_ADMIN"));
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                mumHospital.getId(), metformin.getId(), "MET-26M2", "LOT-MUM-2", "USV Pvt Ltd",
                today.minusMonths(3), today.plusMonths(10), 15, 35, 41.0, null, "LIL_ADMIN"));
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                mumHospital.getId(), oseltamivir.getId(), "OSL-26M4", "LOT-MUM-4", "Hetero",
                today.minusMonths(2), today.plusMonths(12), 18, 25, 480.0, null, "LIL_ADMIN"));
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                delChemist.getId(), azithromycin.getId(), "AZM-26D1", "LOT-DEL-1", "Alembic Pharma",
                today.minusMonths(9), today.plusDays(35), 130, 25, 119.0, null, "DEL_ADMIN"));
        inventoryService.receiveBatch(new ReceiveBatchRequest(
                delHospital.getId(), azithromycin.getId(), "AZM-26D2", "LOT-DEL-2", "Alembic Pharma",
                today.minusMonths(2), today.plusMonths(11), 12, 40, 116.0, null, "AIIMS_ADMIN"));

        // 4. Pre-completed split transfer for immediate Batch-Level Traceability demo on MET-26A1
        StockTransferRequest completedTrf = transferService.createRequest(new CreateTransferRequest(
                blrApollo.getId(), blrWhitefield.getId(), metformin.getId(), metBlr1.getId(),
                25, TransferPriority.EXPIRY_REDISTRIBUTION,
                "Expiry-aware redistribution from Indiranagar Care to Whitefield Community", "MEDTRACK_COORDINATOR"));
        transferService.approve(completedTrf.getId(), "ROHAN_K");
        transferService.dispatch(completedTrf.getId());
        transferService.complete(completedTrf.getId(), "WFD_ADMIN");

        // Pending transfer request ready for operator action
        transferService.createRequest(new CreateTransferRequest(
                blrDistributor.getId(), blrHospital.getId(), insulin.getId(), null,
                40, TransferPriority.SHORTAGE_EMERGENCY,
                "Emergency cold-chain insulin replenishment for hospital ICU", "DR_MEERA_NAIR"));

        // 5. Seed 21 days of synthetic dispensing history for forecasting & regional shortage analytics
        Random rng = new Random(42);
        List<Organization> facilities = List.of(blrApollo, blrHospital, blrKoramangala, blrWhitefield, mumChemist, mumHospital, delChemist, delHospital);
        List<Medicine> trackedMeds = List.of(metformin, amoxicillin, insulin, azithromycin, salbutamol, paracetamol);

        for (Organization org : facilities) {
            for (Medicine med : trackedMeds) {
                int base = org.getType() == OrganizationType.HOSPITAL ? 14 : 9;
                if (med.getId().equals(insulin.getId())) {
                    base = org.getType() == OrganizationType.HOSPITAL ? 10 : 6;
                }
                for (int d = 21; d >= 1; d--) {
                    DemandHistoryRecord rec = new DemandHistoryRecord();
                    rec.setOrganizationId(org.getId());
                    rec.setMedicineId(med.getId());
                    rec.setRecordDate(today.minusDays(d));
                    int trendBoost = d < 7 && med.getId().equals(insulin.getId()) ? 3 : 0;
                    int units = Math.max(2, base + trendBoost + rng.nextInt(5) - 2);
                    rec.setUnitsDispensed(units);
                    demandHistoryRepository.save(rec);
                }
            }
        }

        // 6. Trigger initial supply scan for expiry, low-stock & regional shortage alerts
        notificationService.runFullSupplyScan();
    }
}
