package com.bankflow.fraud.controller;

import com.bankflow.fraud.dto.IpBlocklistRequest;
import com.bankflow.fraud.dto.IpBlocklistResponse;
import com.bankflow.fraud.service.IpBlocklistService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/fraud/blocklist")
public class IpBlocklistController {

    private final IpBlocklistService blocklistService;

    public IpBlocklistController(IpBlocklistService blocklistService) {
        this.blocklistService = blocklistService;
    }

    @GetMapping
    public ResponseEntity<List<IpBlocklistResponse>> listAll() {
        return ResponseEntity.ok(blocklistService.listAll());
    }

    @PostMapping
    public ResponseEntity<IpBlocklistResponse> add(@Valid @RequestBody IpBlocklistRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(blocklistService.add(request));
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<IpBlocklistResponse> deactivate(@PathVariable Long id) {
        return ResponseEntity.ok(blocklistService.deactivate(id));
    }
}
