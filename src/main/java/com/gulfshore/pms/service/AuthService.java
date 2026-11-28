package com.gulfshore.pms.service;

import com.gulfshore.pms.dto.request.LoginRequest;
import com.gulfshore.pms.dto.response.LoginResponse;

public interface AuthService {

    LoginResponse login(LoginRequest request);
}
