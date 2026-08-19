package com.example.demo.site;

import lombok.*;
import javax.persistence.*;
import javax.validation.constraints.NotBlank;
import java.time.LocalDateTime;

@ToString
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "site")
public class Site {

    @Id
    @SequenceGenerator(name = "site_seq", sequenceName = "site_seq", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "site_seq")
    @EqualsAndHashCode.Include
    private Long id;

    @NotBlank(message = "Site name is required")
    @Column(nullable = false)
    private String name;

    @NotBlank(message = "Location is required")
    @Column(nullable = false)
    private String location;

    @NotBlank(message = "Supervisor name is required")
    @Column(nullable = false)
    private String supervisorName;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public Site(String name, String location, String supervisorName) {
        this.name = name;
        this.location = location;
        this.supervisorName = supervisorName;
    }
}
