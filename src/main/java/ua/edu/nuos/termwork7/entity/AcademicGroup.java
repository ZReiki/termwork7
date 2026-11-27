package ua.edu.nuos.termwork7.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Академічна група (таблиця academic_groups).
 */
@Entity
@Table(name = "academic_groups")
@Getter
@Setter
@NoArgsConstructor
public class AcademicGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "group_id")
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String name;

    @Column(name = "admission_year", nullable = false)
    private Integer admissionYear;

    @Column(name = "specialty_code", length = 100)
    private String specialtyCode;

    @Column(name = "department_name", length = 150)
    private String departmentName;

    /** Куратор групи. Він відкриває періоди розподілу кваліфікаційних робіт. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "curator_teacher_id", nullable = false)
    private Teacher curator;
}
