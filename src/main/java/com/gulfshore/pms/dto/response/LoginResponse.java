package com.gulfshore.pms.dto.response;

public record LoginResponse(String accessToken, String tokenType, long expiresInSeconds) {

}
