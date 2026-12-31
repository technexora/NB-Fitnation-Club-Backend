package com.fitnationclub.api.service;

import com.fitnationclub.api.dto.AuthDtos;
import com.fitnationclub.api.entity.Member;
import com.fitnationclub.api.entity.Role;
import com.fitnationclub.api.entity.User;
import com.fitnationclub.api.exception.ApiException;
import com.fitnationclub.api.exception.ResourceNotFoundException;
import com.fitnationclub.api.repository.MemberFaceRepository;
import com.fitnationclub.api.repository.MemberRepository;
import com.fitnationclub.api.repository.UserRepository;
import com.fitnationclub.api.security.JwtService;
import com.fitnationclub.api.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final MemberRepository memberRepository;
    private final MemberFaceRepository memberFaceRepository;
    private final PasswordEncoder passwordEncoder;
    private final GymSettingsService settingsService;

    /**
     * One-time initial Admin setup (works ONLY when zero ADMIN accounts exist in DB).
     * Avoids any hardcoded/static admin credentials in source code.
     */
    @Transactional
    public AuthDtos.UserSessionResponse bootstrapFirstAdmin(AuthDtos.BootstrapAdminRequest request) {
        if (userRepository.countByRole(Role.ADMIN) > 0) {
            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "ADMIN_ALREADY_EXISTS",
                "Initial admin account has already been created. Please use /api/auth/login."
            );
        }
        if (userRepository.existsByUsernameIgnoreCase(request.getUsername().trim())) {
            throw ApiException.conflict("USERNAME_EXISTS", "Username is already taken.");
        }

        User admin = userRepository.save(User.builder()
            .username(request.getUsername().trim())
            .passwordHash(passwordEncoder.encode(request.getPassword()))
            .role(Role.ADMIN)
            .displayName(request.getDisplayName().trim())
            .email(request.getEmail())
            .phone(request.getPhone())
            .enabled(true)
            .build());

        return toSessionResponse(admin, "ADMIN-001", false, null);
    }

    public AuthDtos.LoginResponse login(AuthDtos.LoginRequest request) {
        Authentication auth = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(request.getUsername().trim(), request.getPassword())
        );

        UserPrincipal principal = (UserPrincipal) auth.getPrincipal();
        User user = userRepository.findById(principal.getId())
            .orElseThrow(() -> new ResourceNotFoundException("User account not found."));

        Member member = user.getRole() == Role.USER
            ? memberRepository.findByUserId(user.getId()).orElse(null)
            : null;
        String memberCode = member != null ? member.getMemberCode() : "ADMIN-001";
        boolean faceRegistered = member != null && memberFaceRepository.existsByMemberId(member.getId());

        String token = jwtService.generateToken(principal, memberCode);

        return AuthDtos.LoginResponse.builder()
            .accessToken(token)
            .tokenType("Bearer")
            .expiresInMs(jwtService.getExpirationMs())
            .user(toSessionResponse(user, memberCode, faceRegistered, member))
            .build();
    }

    public AuthDtos.UserSessionResponse currentUser(UserPrincipal principal) {
        User user = userRepository.findById(principal.getId())
            .orElseThrow(() -> new ResourceNotFoundException("User account not found."));
        Member member = user.getRole() == Role.USER
            ? memberRepository.findByUserId(user.getId()).orElse(null)
            : null;
        String memberCode = member != null ? member.getMemberCode() : "ADMIN-001";
        boolean faceRegistered = member != null && memberFaceRepository.existsByMemberId(member.getId());
        return toSessionResponse(user, memberCode, faceRegistered, member);
    }

    private AuthDtos.UserSessionResponse toSessionResponse(
        User user,
        String memberCode,
        boolean faceRegistered,
        Member member
    ) {
        MemberService.ValidityInfo validity = member != null
            ? MemberService.computeValidity(
                member.getFullName(),
                member.getValidityDate(),
                settingsService.todayLocalDate()
            )
            : new MemberService.ValidityInfo(null, false, false, "");
        return AuthDtos.UserSessionResponse.builder()
            .id(user.getId())
            .username(user.getUsername())
            .displayName(user.getDisplayName())
            .role(user.getRole())
            .memberCode(memberCode)
            .email(user.getEmail())
            .phone(user.getPhone())
            .faceRegistered(faceRegistered)
            .validityDate(member != null ? member.getValidityDate() : null)
            .daysUntilExpiry(validity.daysUntilExpiry())
            .membershipExpired(validity.expired())
            .expiringSoon(validity.expiringSoon())
            .createdAt(user.getCreatedAt())
            .updatedAt(user.getUpdatedAt())
            .build();
    }
}
