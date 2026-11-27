package ua.edu.nuos.termwork7.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "students")
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "student_id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false)
    private AcademicGroup group;

    @Column(name = "student_card_no", unique = true, length = 32)
    private String studentCardNo;

    @Column(name = "is_headman", nullable = false)
    private Boolean isHeadman = false;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public AcademicGroup getGroup() { return group; }
    public void setGroup(AcademicGroup group) { this.group = group; }
    public String getStudentCardNo() { return studentCardNo; }
    public void setStudentCardNo(String studentCardNo) { this.studentCardNo = studentCardNo; }
    public Boolean getIsHeadman() { return isHeadman; }
    public void setIsHeadman(Boolean isHeadman) { this.isHeadman = isHeadman; }
}
