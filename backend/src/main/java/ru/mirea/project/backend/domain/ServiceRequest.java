package ru.mirea.project.backend.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.generator.EventType;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "requests")
public class ServiceRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    private UUID publicId;

    @Generated(event = EventType.INSERT)
    @Column(name = "request_number", nullable = false, unique = true,
            insertable = false, updatable = false)
    private Long requestNumber;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(columnDefinition = "text")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false, columnDefinition = "request_status")
    private RequestStatus status;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "priority", nullable = false, columnDefinition = "request_priority")
    private RequestPriority priority;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private UserAccount client;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "executor_id")
    private UserAccount executor;

    @Column(name = "taken_at")
    private LocalDateTime takenAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    private Integer rating;

    @Column(name = "numeric_indicator", precision = 12, scale = 2)
    private BigDecimal numericIndicator;

    @Column(name = "boolean_indicator")
    private Boolean booleanIndicator;

    @Column(name = "computed_indicator", precision = 12, scale = 2)
    private BigDecimal computedIndicator;

    @ElementCollection
    @CollectionTable(name = "request_tags",
            joinColumns = @JoinColumn(name = "request_id"),
            uniqueConstraints = @UniqueConstraint(
                    name = "uk_request_tags_request_tag",
                    columnNames = {"request_id", "tag"}))
    @Column(name = "tag", nullable = false, length = 100)
    private Set<String> tags = new LinkedHashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(nullable = false)
    private boolean archived;

    public ServiceRequest() {
        publicId = UUID.randomUUID();
    }

    @PrePersist
    private void beforeInsert() {
        if (publicId == null) {
            publicId = UUID.randomUUID();
        }
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        updatedAt = now;
        updateComputedIndicator();
    }

    @PreUpdate
    private void beforeUpdate() {
        updatedAt = LocalDateTime.now();
        updateComputedIndicator();
    }

    // Включает numericIndicator, только если booleanIndicator равен true.
    void updateComputedIndicator() {
        if (numericIndicator == null) {
            computedIndicator = null;
        } else if (Boolean.TRUE.equals(booleanIndicator)) {
            computedIndicator = numericIndicator;
        } else {
            computedIndicator = BigDecimal.ZERO;
        }
    }

    public Integer getId() {
        return id;
    }

    public UUID getPublicId() {
        return publicId;
    }

    @Generated(event = EventType.INSERT)
    @Column(name = "external_code", insertable = false, updatable = false)
    private String externalCode;

    public String getExternalCode() { return externalCode; }

    public Long getRequestNumber() {
        return requestNumber;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public void setStatus(RequestStatus status) {
        this.status = status;
    }

    public RequestPriority getPriority() {
        return priority;
    }

    public void setPriority(RequestPriority priority) {
        this.priority = priority;
    }

    public UserAccount getClient() {
        return client;
    }

    public void setClient(UserAccount client) {
        this.client = client;
    }

    public UserAccount getExecutor() {
        return executor;
    }

    public void setExecutor(UserAccount executor) {
        this.executor = executor;
    }

    public LocalDateTime getTakenAt() {
        return takenAt;
    }

    public void setTakenAt(LocalDateTime takenAt) {
        this.takenAt = takenAt;
    }

    public LocalDateTime getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(LocalDateTime closedAt) {
        this.closedAt = closedAt;
    }

    public Integer getRating() {
        return rating;
    }

    public void setRating(Integer rating) {
        this.rating = rating;
    }

    public BigDecimal getNumericIndicator() {
        return numericIndicator;
    }

    public void setNumericIndicator(BigDecimal numericIndicator) {
        this.numericIndicator = numericIndicator;
    }

    public Boolean getBooleanIndicator() {
        return booleanIndicator;
    }

    public void setBooleanIndicator(Boolean booleanIndicator) {
        this.booleanIndicator = booleanIndicator;
    }

    public BigDecimal getComputedIndicator() {
        return computedIndicator;
    }

    public Set<String> getTags() {
        return tags;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public Long getVersion() {
        return version;
    }

    public boolean isArchived() {
        return archived;
    }

    public void setArchived(boolean archived) {
        this.archived = archived;
    }
}
