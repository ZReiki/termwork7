package ua.edu.nuos.termwork7.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Ліміт місць викладача в межах періоду (таблиця teacher_quotas).
 */
@Entity
@Table(name = "teacher_quotas",
        uniqueConstraints = @UniqueConstraint(name = "uq_quota_period_teacher", columnNames = {"period_id", "teacher_id"}))
@Getter
@Setter
@NoArgsConstructor
public class TeacherQuota {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "quota_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "period_id", nullable = false)
    private DistributionPeriod period;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    private Teacher teacher;

    /** Максимальна кількість студентів, не менше 1. */
    @Column(name = "max_students", nullable = false)
    private Integer maxStudents;
}
