package com.graceconnect.church.service;

import com.graceconnect.church.config.PermissionConstants;
import com.graceconnect.church.dto.UserAuthSnapshot;
import com.graceconnect.church.model.User;
import com.graceconnect.church.repository.UserRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class UserAuthCacheService {

    private final UserRepository userRepository;

    public UserAuthCacheService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Cacheable(
            value = "userAuth",
            key = "#email != null ? #email.toLowerCase(T(java.util.Locale).ROOT).trim() : ''"
    )
    public UserAuthSnapshot loadByEmail(String email) {
        if (email == null || email.isBlank()) {
            return UserAuthSnapshot.missing(email);
        }
        String trimmed = email.trim();
        Optional<User> optionalUser = userRepository.findByEmailIgnoreCase(trimmed);
        if (optionalUser.isEmpty()) {
            return UserAuthSnapshot.missing(trimmed);
        }

        User user = optionalUser.get();
        boolean active = !Boolean.FALSE.equals(user.getActive());
        String role = PermissionConstants.normalizeRole(user.getRole());
        List<String> permissions = PermissionConstants.resolveEffectivePermissions(role, user.getPermissions());

        return UserAuthSnapshot.builder()
                .email(user.getEmail().trim().toLowerCase(Locale.ROOT))
                .role(role)
                .permissions(permissions)
                .active(active)
                .exists(true)
                .build();
    }

    @CacheEvict(
            value = "userAuth",
            key = "#email != null ? #email.toLowerCase(T(java.util.Locale).ROOT).trim() : ''",
            condition = "#email != null && !#email.isBlank()"
    )
    public void evict(String email) {
        // Handled by Spring @CacheEvict
    }
}
