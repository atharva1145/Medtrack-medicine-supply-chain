package com.medtrack.transfer.controller;

import com.medtrack.transfer.domain.StockTransferRequest;
import com.medtrack.transfer.domain.TransferStatus;
import com.medtrack.transfer.dto.CreateTransferRequest;
import com.medtrack.transfer.dto.RedistributionRecommendation;
import com.medtrack.transfer.service.StockTransferService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/transfers")
public class StockTransferController {

    private final StockTransferService transferService;

    public StockTransferController(StockTransferService transferService) {
        this.transferService = transferService;
    }

    @GetMapping
    public List<StockTransferRequest> list(@RequestParam(required = false) TransferStatus status) {
        return transferService.listTransfers(status);
    }

    @GetMapping("/recommendations")
    public List<RedistributionRecommendation> recommendations() {
        return transferService.computeRedistributionRecommendations();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StockTransferRequest create(@Valid @RequestBody CreateTransferRequest request) {
        return transferService.createRequest(request);
    }

    @PostMapping("/{id}/approve")
    public StockTransferRequest approve(@PathVariable Long id, @RequestParam(required = false) String actor) {
        return transferService.approve(id, actor);
    }

    @PostMapping("/{id}/dispatch")
    public StockTransferRequest dispatch(@PathVariable Long id) {
        return transferService.dispatch(id);
    }

    @PostMapping("/{id}/complete")
    public StockTransferRequest complete(@PathVariable Long id, @RequestParam(required = false) String actor) {
        return transferService.complete(id, actor);
    }

    @PostMapping("/{id}/reject")
    public StockTransferRequest reject(@PathVariable Long id, @RequestParam(required = false) String reason) {
        return transferService.rejectOrCancel(id, true, reason);
    }

    @PostMapping("/{id}/cancel")
    public StockTransferRequest cancel(@PathVariable Long id, @RequestParam(required = false) String reason) {
        return transferService.rejectOrCancel(id, false, reason);
    }
}
