package com.example.fintech.service;

import com.example.fintech.dto.AuthRequest;
import com.example.fintech.dto.AuthResponse;

/**
 * Service contract for user authentication and token issuance.
 */
public interface AuthService {
    AuthResponse login(AuthRequest request);
}
