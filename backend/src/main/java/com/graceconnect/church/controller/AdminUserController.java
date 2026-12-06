package com.graceconnect.church.controller;

import com.graceconnect.church.config.PermissionConstants;
import com.graceconnect.church.dto.*;
import com.graceconnect.church.service.AdminUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin User Management Module", description = "Admin-only endpoints for managing user accounts, role presets, granular permissions, activation status, and password resets.")
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping
    @Operation(summary = "List all user accounts", description = "Returns all user accounts with normalized roles, effective permissions, and active status (excludes password hashes).")
    public ResponseEntity<ApiResponse<List<AdminUserDto>>> listUsers() {
        return ResponseEntity.ok(ApiResponse.success("Users retrieved successfully", adminUserService.listAllUsers()));
    }

    @GetMapping("/meta")
    @Operation(summary = "Get RBAC roles, permissions, and presets", description = "Returns allowed roles, canonical permission keys, and default role presets.")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getMeta() {
        Map<String, Object> meta = Map.of(
                "roles", PermissionConstants.ALLOWED_ROLES,
                "permissions", PermissionConstants.ALL_PERMISSIONS,
                "presets", PermissionConstants.ROLE_PRESETS
        );
        return ResponseEntity.ok(ApiResponse.success("RBAC metadata retrieved successfully", meta));
    }

    @PostMapping
    @Operation(summary = "Create a new user account", description = "Creates a user with role, optional custom permissions, active state, and BCrypt password.")
    public ResponseEntity<ApiResponse<AdminUserDto>> createUser(@Valid @RequestBody AdminCreateUserRequest request) {
        AdminUserDto created = adminUserService.createUser(request);
        return ResponseEntity.ok(ApiResponse.success("User created successfully", created));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update user profile, role, permissions, and status", description = "Updates user details, role, and granular permissions and immediately evicts the auth cache.")
    public ResponseEntity<ApiResponse<AdminUserDto>> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody AdminUpdateUserRequest request) {
        AdminUserDto updated = adminUserService.updateUser(id, request);
        return ResponseEntity.ok(ApiResponse.success("User updated successfully", updated));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Activate or deactivate a user account", description = "Toggles user active state with self-protection and last-admin checks.")
    public ResponseEntity<ApiResponse<AdminUserDto>> updateUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody AdminStatusRequest request) {
        AdminUserDto updated = adminUserService.updateUserStatus(id, Boolean.TRUE.equals(request.getActive()));
        return ResponseEntity.ok(ApiResponse.success("User status updated successfully", updated));
    }

    @PatchMapping("/{id}/password")
    @Operation(summary = "Reset a user's password", description = "Encodes and saves a new password for the target user and evicts auth cache.")
    public ResponseEntity<ApiResponse<Void>> resetPassword(
            @PathVariable Long id,
            @Valid @RequestBody AdminResetPasswordRequest request) {
        adminUserService.resetPassword(id, request.getNewPassword());
        return ResponseEntity.ok(ApiResponse.success("Password reset successfully"));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a user account", description = "Deletes a user account with self-protection and last-admin checks.")
    public ResponseEntity<ApiResponse<Void>> deleteUser(@PathVariable Long id) {
        adminUserService.deleteUser(id);
        return ResponseEntity.ok(ApiResponse.success("User deleted successfully"));
    }
}
