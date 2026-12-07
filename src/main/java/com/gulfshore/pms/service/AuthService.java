package com.gulfshore.pms.service;

import com.gulfshore.pms.dto.request.LoginRequest;
import com.gulfshore.pms.dto.request.RegisterRequest;
import com.gulfshore.pms.dto.response.LoginResponse;

public interface AuthService {

    LoginResponse login(LoginRequest request);

    /** A guest signs up on the booking site: a GUEST login plus their guest record, then signed in. */
    LoginResponse register(RegisterRequest request);
}
