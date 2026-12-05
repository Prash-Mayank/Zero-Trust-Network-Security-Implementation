package edu.galgotias.zerotrust.policy.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "policy_rule")
public class PolicyRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "role_name", nullable = false)
    private String role;

    @Column(name = "http_method", nullable = false)
    private String method;

    @Column(name = "path_pattern", nullable = false)
    private String pathPattern;

    @Column(name = "start_hour", nullable = false)
    private int startHour;

    @Column(name = "end_hour", nullable = false)
    private int endHour;

    @Column(name = "ip_prefix")
    private String ipPrefix;

    protected PolicyRule() {
    }

    public PolicyRule(String role, String method, String pathPattern, int startHour, int endHour, String ipPrefix) {
        this.role = role;
        this.method = method;
        this.pathPattern = pathPattern;
        this.startHour = startHour;
        this.endHour = endHour;
        this.ipPrefix = ipPrefix;
    }

    public Long getId() {
        return id;
    }

    public String getRole() {
        return role;
    }

    public String getMethod() {
        return method;
    }

    public String getPathPattern() {
        return pathPattern;
    }

    public int getStartHour() {
        return startHour;
    }

    public int getEndHour() {
        return endHour;
    }

    public String getIpPrefix() {
        return ipPrefix;
    }
}
