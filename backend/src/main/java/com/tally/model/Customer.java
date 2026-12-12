package com.tally.model;


import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class Customer {
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Long id;

    @Column(nullable = false)
    private String fullName;

    private String email;

    private String phone;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Store store;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

}
