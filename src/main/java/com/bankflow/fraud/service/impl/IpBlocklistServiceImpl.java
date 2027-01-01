package com.bankflow.fraud.service.impl;

import com.bankflow.fraud.dto.IpBlocklistRequest;
import com.bankflow.fraud.dto.IpBlocklistResponse;
import com.bankflow.fraud.exception.ResourceNotFoundException;
import com.bankflow.fraud.model.IpBlocklist;
import com.bankflow.fraud.repository.IpBlocklistRepository;
import com.bankflow.fraud.service.IpBlocklistService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class IpBlocklistServiceImpl implements IpBlocklistService {

    private final IpBlocklistRepository repository;

    public IpBlocklistServiceImpl(IpBlocklistRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<IpBlocklistResponse> listAll() {
        return repository.findAllByOrderByCreatedAtDesc().stream()
                .map(IpBlocklistResponse::from)
                .toList();
    }

    @Override
    @Transactional
    public IpBlocklistResponse add(IpBlocklistRequest request) {
        IpBlocklist entry = IpBlocklist.builder()
                .ipRange(request.ipRange().trim())
                .source(request.source().trim().toUpperCase())
                .referenceId(request.referenceId() != null ? request.referenceId().trim() : null)
                .reason(request.reason().trim())
                .active(true)
                .expiresAt(request.expiresAt())
                .build();
        return IpBlocklistResponse.from(repository.save(entry));
    }

    @Override
    @Transactional
    public IpBlocklistResponse deactivate(Long id) {
        IpBlocklist entry = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("IP blocklist entry not found"));
        entry.setActive(false);
        return IpBlocklistResponse.from(repository.save(entry));
    }
}
