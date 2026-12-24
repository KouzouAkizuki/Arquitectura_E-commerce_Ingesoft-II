package com.ingesoft.shop.service.support;

import org.springframework.stereotype.Component;

import com.ingesoft.shop.entity.User;
import com.ingesoft.shop.exception.BusinessException;
import com.ingesoft.shop.exception.ErrorCode;
import com.ingesoft.shop.repository.UserRepository;

/**
 * Resolución única del usuario a partir de su email.
 */
@Component
public class UserResolver {

    private final UserRepository userRepository;

    public UserResolver(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User getByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND,
                        "No existe un usuario con el email " + email));
    }
}
