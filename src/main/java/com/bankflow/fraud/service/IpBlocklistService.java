package com.bankflow.fraud.service;

import com.bankflow.fraud.dto.IpBlocklistRequest;
import com.bankflow.fraud.dto.IpBlocklistResponse;

import java.util.List;

public interface IpBlocklistService {

    List<IpBlocklistResponse> listAll();

    IpBlocklistResponse add(IpBlocklistRequest request);

    IpBlocklistResponse deactivate(Long id);
}
