package com.goldensales.auth.user;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserAdminService {

    private final UserRepository userRepository;

    public UserAdminService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public Page<AdminUserResponse> list(String search, Pageable pageable) {
        Page<User> users = (search == null || search.isBlank())
                ? userRepository.findAll(pageable)
                : userRepository.findByNameContainingIgnoreCaseOrEmailContainingIgnoreCase(
                        search.trim(), search.trim(), pageable);
        return users.map(AdminUserResponse::from);
    }

    @Transactional
    public AdminUserResponse update(Long id, UpdateUserRequest request, String actingEmail) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        boolean self = user.getEmail().equalsIgnoreCase(actingEmail);
        boolean demoting = request.role() != null && !Role.ADMIN.equals(request.role());
        boolean deactivating = Boolean.FALSE.equals(request.active());

        // Stops an admin from locking themselves (and possibly everyone) out.
        if (self && (demoting || deactivating)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "You cannot remove your own admin access");
        }

        if (request.role() != null) {
            user.changeRole(request.role());
        }
        if (request.active() != null) {
            user.setActive(request.active());
        }

        return AdminUserResponse.from(userRepository.save(user));
    }
}
