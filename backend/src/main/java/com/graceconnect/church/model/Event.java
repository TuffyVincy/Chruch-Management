package com.graceconnect.church.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

@Entity
@Table(
        name = "events",
        indexes = {
                @Index(name = "idx_events_date", columnList = "date"),
                @Index(name = "idx_events_category", columnList = "category")
        }
)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "date", nullable = false)
    private LocalDate date;

    @Column(name = "time")
    private String time;

    @Column(name = "location")
    private String location;
    
    @Column(name = "category")
    private String category; // Service, Fellowship, Charity, Youth
}
