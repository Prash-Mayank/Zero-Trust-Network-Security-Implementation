package edu.galgotias.zerotrust.policy.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "audit_event")
public class AuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "subject", length = 255)
    private String subject;

    @Column(name = "roles", length = 255)
    private String roles;

    @Column(name = "http_method", length = 16)
    private String method;

    @Column(name = "request_path", length = 500)
    private String path;

    @Column(name = "client_ip", length = 64)
    private String ip;

    @Column(name = "allowed", nullable = false)
    private boolean allowed;

    @Column(name = "reason", length = 255)
    private String reason;

    protected AuditEvent() {
    }

    public AuditEvent(Instant createdAt, String subject, String roles, String method, String path, String ip,
                      boolean allowed, String reason) {
        this.createdAt = createdAt;
        this.subject = subject;
        this.roles = roles;
        this.method = method;
        this.path = path;
        this.ip = ip;
        this.allowed = allowed;
        this.reason = reason;
    }

    public Long getId() {
        return id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getSubject() {
        return subject;
    }

    public String getRoles() {
        return roles;
    }

    public String getMethod() {
        return method;
    }

    public String getPath() {
        return path;
    }

    public String getIp() {
        return ip;
    }

    public boolean isAllowed() {
        return allowed;
    }

    public String getReason() {
        return reason;
    }
}
