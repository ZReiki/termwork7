package ua.edu.nuos.termwork7.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "`groups`")
public class AcademicGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "group_id")
    private Long id;

    @Column(name = "name", nullable = false, unique = true, length = 32)
    private String name;

    @Column(name = "admission_year", nullable = false)
    private Integer admissionYear;

    @Column(name = "specialty_code", length = 100)
    private String specialtyCode;

    @Column(name = "department_name", length = 150)
    private String departmentName;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "curator_teacher_id", nullable = false)
    private Teacher curator;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getAdmissionYear() { return admissionYear; }
    public void setAdmissionYear(Integer admissionYear) { this.admissionYear = admissionYear; }
    public String getSpecialtyCode() { return specialtyCode; }
    public void setSpecialtyCode(String specialtyCode) { this.specialtyCode = specialtyCode; }
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
    public Teacher getCurator() { return curator; }
    public void setCurator(Teacher curator) { this.curator = curator; }
}
