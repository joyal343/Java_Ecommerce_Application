package com.joyal.catalog_service.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

import java.util.UUID;

@Entity
@Table(name = "users")
public class User {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    @Column(name = "customer_id")
    private UUID customerId;

    @Column(name = "customer_name", nullable = false)
    private String customerName;

    @Column(unique = true)
    private String email;

    @Column(name = "password_hash")
    private String passwordHash;

    protected User() {}

    public User(String customerName) {
        this.customerName = customerName;
    }

    public User(String customerName, String email, String passwordHash) {
        this.customerName = customerName;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    public UUID getCustomerId() { return customerId; }
    public String getCustomerName() { return customerName; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }

    public void setCustomerName(String customerName) { this.customerName = customerName; }
}
