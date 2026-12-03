package com.gulfshore.pms.integration;

import java.time.LocalDate;

public interface KeyCardService {
    String issueKey(String roomNumber, LocalDate validUntil);
}
