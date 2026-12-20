package com.kuznetsova.online_shop.auth.api;

import java.util.Optional;

public interface UserApi { Optional<UserInfoDto> findById(Long id); Optional<UserInfoDto> findByEmail(String email); }
