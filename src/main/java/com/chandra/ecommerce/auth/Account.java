package com.chandra.ecommerce.auth;

import jakarta.persistence.*;

@Entity
@Table(name="shop_accounts")
public class Account {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    Long id;
    @Column(nullable=false, unique=true)
    String email;
    @Column(nullable=false)
    String passwordHash;
    @Column(nullable=false)
    boolean admin;

    protected Account() {}

    Account(String email, String hash) {
        this.email = email;
        this.passwordHash = hash;
    }
}
