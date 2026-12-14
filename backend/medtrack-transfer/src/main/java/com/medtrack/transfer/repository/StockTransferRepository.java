package com.medtrack.transfer.repository;

import com.medtrack.transfer.domain.StockTransferRequest;
import com.medtrack.transfer.domain.TransferStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StockTransferRepository extends JpaRepository<StockTransferRequest, Long> {
    List<StockTransferRequest> findByStatusOrderByCreatedAtDesc(TransferStatus status);
    List<StockTransferRequest> findAllByOrderByCreatedAtDesc();
}
