package ua.edu.nuos.termwork7.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Період розподілу для групи (таблиця distribution_periods).
 * Курсовий період відкриває викладач дисципліни, кваліфікаційний — куратор групи.
 */
@Entity
@Table(name = "distribution_periods")
@Getter
@Setter
@NoArgsConstructor
public class DistributionPeriod {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "period_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private AcademicGroup group;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "work_type", nullable = false, length = 32)
    @Enumerated(EnumType.STRING)
    private WorkType workType;

    @Column(name = "academic_year", nullable = false, length = 32)
    private String academicYear;

    @Column(name = "start_date", nullable = false)
    private LocalDateTime startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDateTime endDate;

    @Column(nullable = false, length = 32)
    @Enumerated(EnumType.STRING)
    private PeriodStatus status = PeriodStatus.OPEN;
}
