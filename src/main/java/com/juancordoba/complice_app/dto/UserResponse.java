package com.juancordoba.complice_app.dto;

import com.juancordoba.complice_app.entity.User;

// Datos públicos del usuario, sin el password
public class UserResponse {

    private Long id;
    private String name;
    private String email;
    private User.Plan plan;

    public UserResponse(User user) {
        this.id = user.getId();
        this.name = user.getName();
        this.email = user.getEmail();
        this.plan = user.getPlan();
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public User.Plan getPlan() { return plan; }
}
