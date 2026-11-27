package ua.edu.nuos.termwork7.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Тема роботи (таблиця topics). Пропонує викладач або сам студент.
 */
@Entity
@Table(name = "topics")
@Getter
@Setter
@NoArgsConstructor
public class Topic {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "topic_id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "period_id", nullable = false)
    private DistributionPeriod period;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "teacher_id", nullable = false)
    private Teacher teacher;

    /** Заповнено, якщо тему запропонував студент. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "proposed_by_student_id")
    private Student proposedBy;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(columnDefinition = "text")
    private String description;

    @Column(nullable = false, length = 32)
    @Enumerated(EnumType.STRING)
    private TopicStatus status = TopicStatus.ACTIVE;
}
