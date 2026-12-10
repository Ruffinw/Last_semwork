package com.finwise.api.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

import static com.finwise.api.domain.DomainEnums.TransactionType;

@Entity
@Table(name = "categories", uniqueConstraints = @UniqueConstraint(columnNames = {"space_id", "name", "type"}))
@Getter @Setter @NoArgsConstructor
public class Category {
    @Id
    private UUID id = UUID.randomUUID();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "space_id", nullable = false)
    private FinanceSpace space;

    @Column(nullable = false, length = 80)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransactionType type;

    @Column(nullable = false, length = 7)
    private String color;

    @Column(nullable = false, length = 40)
    private String icon;

    @Column(name = "is_system", nullable = false)
    private boolean system;
}

