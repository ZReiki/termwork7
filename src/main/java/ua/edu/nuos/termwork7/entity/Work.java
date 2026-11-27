package ua.edu.nuos.termwork7.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Закріплена робота (таблиця works): студент + керівник + тема (тема може бути ще не визначена).
 */
@Entity
@Table(name = "works",
        uniqueConstraints = @UniqueConstraint(name = "uq_works_period_student", columnNames = {"period_id", "student_id"}))
@Getter
@Setter
@NoArgsConstructor
public class Work {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "work_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "period_id", nullable = false)
    private DistributionPeriod period;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    private Teacher teacher;

    /** Одна тема не може бути закріплена за двома студентами. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "topic_id", unique = true)
    private Topic topic;

    /** Прийнята заявка; null, якщо роботу закріплено вручну. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "selection_id", unique = true)
    private Selection selection;

    @Column(nullable = false, length = 32)
    @Enumerated(EnumType.STRING)
    private WorkStatus status = WorkStatus.ASSIGNED;

    @CreationTimestamp
    @Column(name = "assigned_at", nullable = false, updatable = false)
    private LocalDateTime assignedAt;
}
