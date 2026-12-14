package com.medtrack.catalog.domain;

import jakarta.persistence.*;

@Entity
@Table(name = "medicines")
public class Medicine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String genericName;

    @Column(nullable = false)
    private String brandName;

    @Column(nullable = false)
    private String atcCode;

    private String atcClass;

    @Column(nullable = false)
    private String dosageForm;

    @Column(nullable = false)
    private String strength;

    private String manufacturer;

    private String cdscoCode;
    private String cdscoSchedule;
    private boolean essentialMedicine;

    private String ndcCode;

    @Column(length = 1200)
    private String openFdaReferenceSummary;

    private String storageCondition;

    @Column(nullable = false)
    private String referenceSource = "WHO_ATC_CDSCO";

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getGenericName() { return genericName; }
    public void setGenericName(String genericName) { this.genericName = genericName; }
    public String getBrandName() { return brandName; }
    public void setBrandName(String brandName) { this.brandName = brandName; }
    public String getAtcCode() { return atcCode; }
    public void setAtcCode(String atcCode) { this.atcCode = atcCode; }
    public String getAtcClass() { return atcClass; }
    public void setAtcClass(String atcClass) { this.atcClass = atcClass; }
    public String getDosageForm() { return dosageForm; }
    public void setDosageForm(String dosageForm) { this.dosageForm = dosageForm; }
    public String getStrength() { return strength; }
    public void setStrength(String strength) { this.strength = strength; }
    public String getManufacturer() { return manufacturer; }
    public void setManufacturer(String manufacturer) { this.manufacturer = manufacturer; }
    public String getCdscoCode() { return cdscoCode; }
    public void setCdscoCode(String cdscoCode) { this.cdscoCode = cdscoCode; }
    public String getCdscoSchedule() { return cdscoSchedule; }
    public void setCdscoSchedule(String cdscoSchedule) { this.cdscoSchedule = cdscoSchedule; }
    public boolean isEssentialMedicine() { return essentialMedicine; }
    public void setEssentialMedicine(boolean essentialMedicine) { this.essentialMedicine = essentialMedicine; }
    public String getNdcCode() { return ndcCode; }
    public void setNdcCode(String ndcCode) { this.ndcCode = ndcCode; }
    public String getOpenFdaReferenceSummary() { return openFdaReferenceSummary; }
    public void setOpenFdaReferenceSummary(String openFdaReferenceSummary) { this.openFdaReferenceSummary = openFdaReferenceSummary; }
    public String getStorageCondition() { return storageCondition; }
    public void setStorageCondition(String storageCondition) { this.storageCondition = storageCondition; }
    public String getReferenceSource() { return referenceSource; }
    public void setReferenceSource(String referenceSource) { this.referenceSource = referenceSource; }
}
