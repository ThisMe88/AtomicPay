package com.atomicpay.auth.service;

import com.atomicpay.auth.dto.*;
import com.atomicpay.auth.entity.Merchant;
import com.atomicpay.auth.entity.User;
import com.atomicpay.auth.repository.MerchantRepository;
import com.atomicpay.auth.repository.UserRepository;
import com.atomicpay.auth.security.JwtUtil;
import com.atomicpay.common.exception.ApiException;
import com.atomicpay.common.exception.ConflictException;
import com.atomicpay.common.exception.ResourceNotFoundException;
import com.atomicpay.common.util.ApiKeyGenerator;
import com.atomicpay.common.util.UlidGenerator;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final MerchantRepository merchantRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new ConflictException("Email already registered: " + request.email());
        }

        User user = User.builder()
                .id(UlidGenerator.forUser())
                .email(request.email())
                .passwordHash(passwordEncoder.encode(request.password()))
                .role(User.Role.MERCHANT)
                .build();
        userRepository.save(user);

        ApiKeyGenerator.GeneratedApiKey generated = ApiKeyGenerator.generate();

        Merchant merchant = Merchant.builder()
                .id(UlidGenerator.forMerchant())
                .user(user)
                .businessName(request.businessName())
                .apiKeyHash(passwordEncoder.encode(generated.fullKey()))
                .apiKeyPrefix(generated.prefix())
                .build();
        merchantRepository.save(merchant);

        return RegisterResponse.of(user.getId(), merchant.getId(), generated.fullKey());
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED,
                        "INVALID_CREDENTIALS", "Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED,
                    "INVALID_CREDENTIALS", "Invalid email or password");
        }

        if (!user.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCOUNT_SUSPENDED",
                    "Your account has been suspended");
        }

        Merchant merchant = merchantRepository.findByUser_Id(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Merchant", user.getId()));

        String token = jwtUtil.generateToken(
                user.getId(), user.getEmail(),
                user.getRole().name(), merchant.getId());

        return LoginResponse.bearer(token, jwtUtil.getExpirationSeconds());
    }

    @Transactional(readOnly = true)
    public MeResponse me(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", userId));

        Merchant merchant = merchantRepository.findByUser_Id(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Merchant", userId));

        return new MeResponse(
                user.getId(),
                user.getEmail(),
                user.getRole().name(),
                merchant.getId(),
                merchant.getBusinessName(),
                merchant.getStatus().name(),
                merchant.getApiKeyPrefix(),
                user.getCreatedAt()
        );
    }

    @Transactional
    public String rotateApiKey(String userId) {
        Merchant merchant = merchantRepository.findByUser_Id(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Merchant", userId));

        ApiKeyGenerator.GeneratedApiKey generated = ApiKeyGenerator.generate();
        merchant.setApiKeyHash(passwordEncoder.encode(generated.fullKey()));
        merchant.setApiKeyPrefix(generated.prefix());
        merchantRepository.save(merchant);

        return generated.fullKey();
    }
}
