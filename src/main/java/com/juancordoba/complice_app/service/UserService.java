package com.juancordoba.complice_app.service;

import com.juancordoba.complice_app.dto.CurrentUserResponse;
import com.juancordoba.complice_app.entity.Couple;
import com.juancordoba.complice_app.entity.User;
import com.juancordoba.complice_app.exception.EmailAlreadyExistsException;
import com.juancordoba.complice_app.exception.InvalidCredentialsException;
import com.juancordoba.complice_app.repository.UserRepository;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final CoupleService coupleService;

    public UserService(UserRepository userRepository, BCryptPasswordEncoder passwordEncoder, CoupleService coupleService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.coupleService = coupleService;
    }

    public User registerUser(String name, String email, String rawPassword) {
        if (userRepository.findByEmail(email).isPresent()) {
            throw new EmailAlreadyExistsException("Ya existe un usuario con ese email: " + email);
        }

        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(rawPassword));

        return userRepository.save(user);
    }

    public User login(String email, String rawPassword) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new InvalidCredentialsException("Email o contraseña incorrectos"));

        if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
            throw new InvalidCredentialsException("Email o contraseña incorrectos");
        }

        return user;
    }

    // Datos del usuario logueado y estado de su pareja, para que el frontend decida qué pantalla mostrar
    public CurrentUserResponse getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new InvalidCredentialsException("El usuario del token no existe"));

        CurrentUserResponse response = new CurrentUserResponse();
        response.setId(user.getId());
        response.setName(user.getName());
        response.setEmail(user.getEmail());
        response.setPlan(user.getPlan());
        response.setCoupleStatus(CurrentUserResponse.CoupleStatus.NONE);

        Optional<Couple> activeCouple = coupleService.findActiveCouple(userId);
        if (activeCouple.isPresent()) {
            Couple couple = activeCouple.get();
            Long partnerId = couple.getUser1Id().equals(userId) ? couple.getUser2Id() : couple.getUser1Id();
            response.setCoupleStatus(CurrentUserResponse.CoupleStatus.ACTIVE);
            userRepository.findById(partnerId).ifPresent(partner -> response.setPartnerName(partner.getName()));
            return response;
        }

        coupleService.findPendingInvite(userId).ifPresent(invite -> {
            response.setCoupleStatus(CurrentUserResponse.CoupleStatus.PENDING);
            response.setInviteCode(invite.getInviteCode());
            response.setInviteExpiresAt(invite.getExpiresAt());
        });

        return response;
    }
}
