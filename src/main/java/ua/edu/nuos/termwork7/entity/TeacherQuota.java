package ua.edu.nuos.termwork7.entity;

import jakarta.persistence.*;

@Entity
@Table(
    name = "teacher_quotas",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_quota_period_teacher",
        columnNames = {"period_id", "teacher_id"}
    )
)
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

    @Column(name = "max_students")
    private Integer maxStudents;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public DistributionPeriod getPeriod() { return period; }
    public void setPeriod(DistributionPeriod period) { this.period = period; }
    public Teacher getTeacher() { return teacher; }
    public void setTeacher(Teacher teacher) { this.teacher = teacher; }
    public Integer getMaxStudents() { return maxStudents; }
    public void setMaxStudents(Integer maxStudents) { this.maxStudents = maxStudents; }
}
