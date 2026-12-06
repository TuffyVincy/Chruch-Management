package com.graceconnect.church.service;

import com.graceconnect.church.config.PermissionConstants;
import com.graceconnect.church.dto.AdminCreateUserRequest;
import com.graceconnect.church.dto.AdminUpdateUserRequest;
import com.graceconnect.church.dto.AdminUserDto;
import com.graceconnect.church.exception.ResourceNotFoundException;
import com.graceconnect.church.model.ActivityLog;
import com.graceconnect.church.model.User;
import com.graceconnect.church.repository.ActivityLogRepository;
import com.graceconnect.church.repository.UserRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class AdminUserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ActivityLogRepository activityLogRepository;
    private final UserAuthCacheService userAuthCacheService;

    public AdminUserService(UserRepository userRepository,
                            PasswordEncoder passwordEncoder,
                            ActivityLogRepository activityLogRepository,
                            UserAuthCacheService userAuthCacheService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.activityLogRepository = activityLogRepository;
        this.userAuthCacheService = userAuthCacheService;
    }

    @Transactional(readOnly = true)
    public List<AdminUserDto> listAllUsers() {
        return userRepository.findAllByOrderByIdAsc().stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    @CacheEvict(value = "dashboardSummary", allEntries = true)
    public AdminUserDto createUser(AdminCreateUserRequest req) {
        String email = req.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("Email is already registered!");
        }

        String role = PermissionConstants.normalizeRole(req.getRole());
        List<String> requestedPermissions = req.getPermissions() != null
                ? req.getPermissions()
                : PermissionConstants.getDefaultPermissionsForRole(role);
        String serializedPermissions = PermissionConstants.serializePermissions(role, requestedPermissions);
        boolean active = req.getActive() == null || req.getActive();

        User user = User.builder()
                .email(email)
                .password(passwordEncoder.encode(req.getPassword()))
                .fullName(req.getFullName().trim())
                .role(role)
                .permissions(serializedPermissions)
                .active(active)
                .build();

        User saved = userRepository.save(user);
        userAuthCacheService.evict(saved.getEmail());
        logSecurityActivity("Created user account: " + saved.getEmail() + " (" + saved.getRole() + ")");
        return toDto(saved);
    }

    @Transactional
    @CacheEvict(value = "dashboardSummary", allEntries = true)
    public AdminUserDto updateUser(Long id, AdminUpdateUserRequest req) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        String currentRole = PermissionConstants.normalizeRole(user.getRole());
        String newRole = PermissionConstants.normalizeRole(req.getRole());
        boolean currentActive = !Boolean.FALSE.equals(user.getActive());
        boolean newActive = req.getActive() != null ? req.getActive() : currentActive;

        String currentEmail = getCurrentAuthenticatedEmail();
        if (!currentEmail.isBlank() && user.getEmail().equalsIgnoreCase(currentEmail)) {
            if (!"ADMIN".equals(newRole)) {
                throw new IllegalArgumentException("You cannot remove your own ADMIN role.");
            }
            if (!newActive) {
                throw new IllegalArgumentException("You cannot deactivate your own logged-in administrator account.");
            }
        }

        if ("ADMIN".equals(currentRole) && (!"ADMIN".equals(newRole) || !newActive)) {
            ensureAnotherActiveAdminExists(user.getId());
        }

        if (req.getPermissions() != null) {
            user.setPermissions(PermissionConstants.serializePermissions(newRole, req.getPermissions()));
        } else if (!newRole.equals(currentRole)) {
            user.setPermissions(PermissionConstants.serializePermissions(
                    newRole,
                    PermissionConstants.getDefaultPermissionsForRole(newRole)
            ));
        } else if ("ADMIN".equals(newRole)) {
            user.setPermissions(PermissionConstants.serializePermissions(newRole, PermissionConstants.ALL_PERMISSIONS));
        }

        user.setFullName(req.getFullName().trim());
        user.setRole(newRole);
        user.setActive(newActive);

        User saved = userRepository.save(user);
        userAuthCacheService.evict(saved.getEmail());
        logSecurityActivity("Updated user: " + saved.getEmail() + " (" + saved.getRole() + ", active=" + saved.getActive() + ")");
        return toDto(saved);
    }

    @Transactional
    @CacheEvict(value = "dashboardSummary", allEntries = true)
    public AdminUserDto updateUserStatus(Long id, boolean active) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        String currentEmail = getCurrentAuthenticatedEmail();
        if (!active && !currentEmail.isBlank() && user.getEmail().equalsIgnoreCase(currentEmail)) {
            throw new IllegalArgumentException("You cannot deactivate your own logged-in administrator account.");
        }

        String role = PermissionConstants.normalizeRole(user.getRole());
        if (!active && "ADMIN".equals(role)) {
            ensureAnotherActiveAdminExists(user.getId());
        }

        user.setActive(active);
        User saved = userRepository.save(user);
        userAuthCacheService.evict(saved.getEmail());
        logSecurityActivity((active ? "Activated" : "Deactivated") + " user account: " + saved.getEmail());
        return toDto(saved);
    }

    @Transactional
    @CacheEvict(value = "dashboardSummary", allEntries = true)
    public void resetPassword(Long id, String newPassword) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        userAuthCacheService.evict(user.getEmail());
        logSecurityActivity("Reset password for user account: " + user.getEmail());
    }

    @Transactional
    @CacheEvict(value = "dashboardSummary", allEntries = true)
    public void deleteUser(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));

        String currentEmail = getCurrentAuthenticatedEmail();
        if (!currentEmail.isBlank() && user.getEmail().equalsIgnoreCase(currentEmail)) {
            throw new IllegalArgumentException("You cannot delete your own logged-in administrator account.");
        }

        String role = PermissionConstants.normalizeRole(user.getRole());
        if ("ADMIN".equals(role)) {
            ensureAnotherActiveAdminExists(user.getId());
        }

        String deletedEmail = user.getEmail();
        userRepository.delete(user);
        userAuthCacheService.evict(deletedEmail);
        logSecurityActivity("Deleted user account: " + deletedEmail);
    }

    private AdminUserDto toDto(User user) {
        String role = PermissionConstants.normalizeRole(user.getRole());
        List<String> permissions = PermissionConstants.resolveEffectivePermissions(role, user.getPermissions());
        boolean active = !Boolean.FALSE.equals(user.getActive());
        return AdminUserDto.builder()
                .id(user.getId())
                .email(user.getEmail())
                .fullName(user.getFullName())
                .role(role)
                .permissions(permissions)
                .active(active)
                .build();
    }

    private void ensureAnotherActiveAdminExists(Long excludedUserId) {
        boolean hasOtherActiveAdmin = userRepository.findAll().stream()
                .anyMatch(u -> !u.getId().equals(excludedUserId)
                        && "ADMIN".equalsIgnoreCase(u.getRole() != null ? u.getRole().trim() : "")
                        && !Boolean.FALSE.equals(u.getActive()));
        if (!hasOtherActiveAdmin) {
            throw new IllegalArgumentException("At least one active ADMIN account must remain.");
        }
    }

    private String getCurrentAuthenticatedEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth != null && auth.getName() != null) ? auth.getName().trim() : "";
    }

    private void logSecurityActivity(String action) {
        String performedBy = getCurrentAuthenticatedEmail();
        activityLogRepository.save(ActivityLog.builder()
                .action(action)
                .module("Security")
                .performedBy(performedBy.isBlank() ? "System Admin" : performedBy)
                .timestamp(LocalDateTime.now())
                .build());
    }
}
