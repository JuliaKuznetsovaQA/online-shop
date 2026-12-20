package com.kuznetsova.online_shop.auth.internal;

import com.kuznetsova.online_shop.auth.api.UserApi;
import com.kuznetsova.online_shop.auth.api.UserInfoDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
@RequiredArgsConstructor
class UserApiImpl implements UserApi {

    private final UserRepository userRepository;

    @Override
    public Optional<UserInfoDto> findById(Long id) {
        return userRepository.findById(id)
                .map(u -> new UserInfoDto(u.getId(), u.getName(), u.getEmail()));
    }

    @Override
    public Optional<UserInfoDto> findByEmail(String email) {
        return userRepository.findByEmail(email)
                .map(u -> new UserInfoDto(u.getId(), u.getName(), u.getEmail()));
    }
}
