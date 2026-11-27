package ua.edu.nuos.termwork7.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ua.edu.nuos.termwork7.entity.AcademicGroup;
import ua.edu.nuos.termwork7.service.GroupService;
import ua.edu.nuos.termwork7.service.UserService;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Кабінет адміністратора. Два розділи меню:
 * «Викладачі» (/admin/teachers) і «Групи та студенти» (/admin/groups).
 */
@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UserService userService;
    private final GroupService groupService;

    public AdminController(UserService userService, GroupService groupService) {
        this.userService = userService;
        this.groupService = groupService;
    }

    // ---------- викладачі ----------

    @GetMapping("/teachers")
    public String teachers(Model model) {
        model.addAttribute("teachers", userService.findAllTeachers());
        return "admin/teachers";
    }

    @PostMapping("/teachers")
    public String createTeacher(@RequestParam String email, @RequestParam String password,
                                @RequestParam String lastName, @RequestParam String firstName,
                                @RequestParam(required = false) String middleName,
                                @RequestParam(required = false) String academicTitle,
                                @RequestParam(required = false) String degree,
                                RedirectAttributes flash) {
        userService.createTeacher(email, password, lastName, firstName, middleName, academicTitle, degree);
        flash.addFlashAttribute("successMessage", "Викладача додано");
        return "redirect:/admin/teachers";
    }

    @GetMapping("/teachers/{id}")
    public String editTeacher(@PathVariable Long id, Model model) {
        model.addAttribute("teacher", userService.findTeacher(id));
        return "admin/teacher-edit";
    }

    @PostMapping("/teachers/{id}")
    public String updateTeacher(@PathVariable Long id, @RequestParam String email,
                                @RequestParam(required = false) String password,
                                @RequestParam String lastName, @RequestParam String firstName,
                                @RequestParam(required = false) String middleName,
                                @RequestParam(required = false) String academicTitle,
                                @RequestParam(required = false) String degree,
                                RedirectAttributes flash) {
        userService.updateTeacher(id, email, password, lastName, firstName, middleName, academicTitle, degree);
        flash.addFlashAttribute("successMessage", "Зміни збережено");
        return "redirect:/admin/teachers";
    }

    @PostMapping("/teachers/{id}/toggle-active")
    public String toggleTeacher(@PathVariable Long id, RedirectAttributes flash) {
        userService.toggleActive(id);
        flash.addFlashAttribute("successMessage", "Стан облікового запису змінено");
        return "redirect:/admin/teachers";
    }

    @PostMapping("/teachers/{id}/delete")
    public String deleteTeacher(@PathVariable Long id, RedirectAttributes flash) {
        userService.deleteTeacher(id);
        flash.addFlashAttribute("successMessage", "Викладача видалено");
        return "redirect:/admin/teachers";
    }

    // ---------- групи та студенти ----------

    @GetMapping("/groups")
    public String groups(Model model) {
        List<AcademicGroup> groups = groupService.findAllGroups();
        Map<Long, Integer> sizes = new HashMap<>();
        groups.forEach(g -> sizes.put(g.getId(), groupService.findStudents(g.getId()).size()));
        model.addAttribute("groups", groups);
        model.addAttribute("sizes", sizes);
        model.addAttribute("teachers", userService.findAllTeachers());
        return "admin/groups";
    }

    @PostMapping("/groups")
    public String createGroup(@RequestParam String name, @RequestParam Integer admissionYear,
                              @RequestParam(required = false) String specialtyCode,
                              @RequestParam(required = false) String departmentName,
                              @RequestParam Long curatorId, RedirectAttributes flash) {
        AcademicGroup group = groupService.createGroup(name, admissionYear, specialtyCode, departmentName, curatorId);
        flash.addFlashAttribute("successMessage", "Групу створено. Тепер додайте студентів");
        return "redirect:/admin/groups/" + group.getId();
    }

    /** Сторінка групи: куратор і список студентів з усіма діями над ними. */
    @GetMapping("/groups/{id}")
    public String group(@PathVariable Long id, Model model) {
        model.addAttribute("group", groupService.findGroup(id));
        model.addAttribute("students", groupService.findStudents(id));
        model.addAttribute("teachers", userService.findAllTeachers());
        return "admin/group";
    }

    @PostMapping("/groups/{id}/curator")
    public String changeCurator(@PathVariable Long id, @RequestParam Long curatorId, RedirectAttributes flash) {
        groupService.changeCurator(id, curatorId);
        flash.addFlashAttribute("successMessage", "Куратора змінено");
        return "redirect:/admin/groups/" + id;
    }

    @PostMapping("/groups/{id}/students")
    public String addStudent(@PathVariable Long id, @RequestParam String email, @RequestParam String password,
                             @RequestParam String lastName, @RequestParam String firstName,
                             @RequestParam(required = false) String middleName,
                             @RequestParam(required = false) String studentCardNo,
                             RedirectAttributes flash) {
        groupService.addStudent(id, email, password, lastName, firstName, middleName, studentCardNo);
        flash.addFlashAttribute("successMessage", "Студента додано");
        return "redirect:/admin/groups/" + id;
    }

    @PostMapping("/students/{studentId}/toggle-active")
    public String toggleStudent(@PathVariable Long studentId, RedirectAttributes flash) {
        groupService.toggleStudentActive(studentId);
        flash.addFlashAttribute("successMessage", "Стан облікового запису змінено");
        return "redirect:/admin/groups/" + groupService.findStudent(studentId).getGroup().getId();
    }

    @PostMapping("/students/{studentId}/headman")
    public String setHeadman(@PathVariable Long studentId, RedirectAttributes flash) {
        groupService.setHeadman(studentId);
        flash.addFlashAttribute("successMessage", "Старосту призначено");
        return "redirect:/admin/groups/" + groupService.findStudent(studentId).getGroup().getId();
    }

    @PostMapping("/students/{studentId}/delete")
    public String deleteStudent(@PathVariable Long studentId, RedirectAttributes flash) {
        Long groupId = groupService.findStudent(studentId).getGroup().getId();
        groupService.deleteStudent(studentId);
        flash.addFlashAttribute("successMessage", "Студента видалено");
        return "redirect:/admin/groups/" + groupId;
    }
}
